package com.smartgloveapp.service.ml

import org.tensorflow.lite.Interpreter

/**
 * Engine inference real-time per frame (v4.4 — FIXED unused constants).
 *
 * ═══════════════════════════════════════════════════════════════════
 * PERBAIKAN v4.4 (dari analisa konstanta tidak terpakai):
 *
 * Bug #6 — ABSOLUTE_MIN_CONF_TO_EMIT tidak pernah dipakai
 *   Konstanta 0.35f didefinisikan tapi tidak ada kode yang mengeceknya
 *   di emitBestVote(). Akibatnya kata dengan confidence sangat rendah
 *   masih bisa lolos jika MIN_AVG_CONF_FOR_EMIT saja terpenuhi.
 *   FIX: Tambahkan pengecekan hasAbsoluteFloor di emitBestVote()
 *   sebagai filter pertama sebelum cek lainnya.
 *
 * Bug #7 — FREQ_DOMINANCE_THRESHOLD tidak pernah dipakai
 *   frequencyRatio dihitung tapi hanya dipakai untuk logging.
 *   Nilai 0.75f tidak pernah dibandingkan dengan apapun.
 *   Akibatnya kata yang menang vote dengan dominasi rendah
 *   (banyak saingan) tetap bisa di-emit tanpa pengecekan.
 *   FIX: Tambahkan pengecekan hasDominance di emitBestVote().
 *   Logika gabungan:
 *   - Jika conf < absolute floor (0.35f) → selalu reject
 *   - Jika conf < MIN_AVG_CONF (0.45f) DAN freq < 75% → reject
 *   - Jika conf >= MIN_AVG_CONF tapi freq < 75% → emit dengan warning
 *   - Jika freq >= 75% DAN conf >= absolute floor → emit normal
 *
 * ═══════════════════════════════════════════════════════════════════
 * PERBAIKAN v4.3 (dari analisa log "saya makan"):
 *
 * Bug #1 — RILIS_CONF terlalu tinggi (0.40f)
 *   Di real-world, model memprediksi "rilis" hanya 19–28% confidence
 *   karena data rilis sedikit (8 file raw). Akibatnya rilis tidak
 *   pernah terdeteksi → buffer tidak di-reset → kata berikutnya
 *   tercampur sisa frame kata sebelumnya.
 *   FIX: Turunkan RILIS_CONF dari 0.40f → 0.22f.
 *
 * Bug #2 — ringBuffer tidak di-flush setelah emit
 *   Setelah "pelan" di-emit, ringBuffer masih berisi 50+ frame
 *   gerakan "pelan". Saat tangan bergerak ke posisi "makan",
 *   window inference = campuran sisa "pelan" + awal "makan"
 *   → model salah prediksi (dalam log: "selamat_datang").
 *   FIX: Partial flush ringBuffer saat emitBestVote berhasil —
 *   sisakan hanya WINDOW_SIZE/2 frame terbaru.
 *
 * Bug #3 — Phrase priority terlalu agresif
 *   Frasa (label mengandung "_") diprioritaskan hanya dengan
 *   MIN_PHRASE_VOTES=3 tanpa syarat confidence minimum.
 *   Akibatnya "selamat_datang" menang meski confidence rata-rata
 *   rendah (~57% tapi votes hanya 4 dari 15+ total votes).
 *   FIX: Tambahkan syarat MIN_PHRASE_CONF (0.45f) agar frasa
 *   hanya diprioritaskan bila confidence rata-ratanya memadai.
 *
 * Bug #4 — Rilis tidak flush voteCounter
 *   Saat rilis terdeteksi via RILIS_CONF, emitBestVote() dipanggil
 *   tapi bila voteCounter kosong langsung return → voteCounter
 *   TIDAK di-reset. Frame berikutnya masih mewarisi vote lama.
 *   FIX: Selalu panggil resetVotes() saat rilis terdeteksi,
 *   terlepas apakah ada vote atau tidak.
 *
 * Bug #5 — streakCounter tidak di-reset saat cooldown
 *   Setelah emit + cooldown aktif, pushFrame masih berjalan tapi
 *   runInferenceTask() langsung return. streakCounter dari kata
 *   sebelumnya tidak di-reset → kata berikutnya langsung "inherit"
 *   streak lama dan bisa trigger terlalu cepat.
 *   FIX: Reset streakCounter saat cooldown aktif di runInferenceTask.
 * ═══════════════════════════════════════════════════════════════════
 */
class GloveRealtimeEngine(
    private val preprocessor: GloveSensorPreprocessor,
    private val interpreter: Interpreter,
    private val labelMap: Map<Int, String>,
    private val rilisIndex: Int,
    private val onWordEmit: (word: String, confidence: Float, voteCount: Int) -> Unit,
    private val onLiveUpdate: ((label: String, conf: Float) -> Unit)? = null,
    // Gesture Sensitivity: 0-100 (0=ketat, 50=normal, 100=santai)
    private val gestureSensitivity: Int = 50,
    private val gestureStreakSensitivity: Int = 50,
    private val gestureVoteSensitivity: Int = 50
) {
    companion object {
        // ── Window & Buffer ────────────────────────────────────────────────
        const val WINDOW_SIZE               = 50      // frame per window (~2.5 detik)
        const val RING_BUFFER_MAX           = 600     // maks frame di ring buffer

        // ── Vote & Streak ──────────────────────────────────────────────────
        const val MIN_VOTE_TO_EMIT          = 5       // minimal votes absolut untuk emit
        const val MIN_PHRASE_VOTES          = 3       // minimal votes frasa agar diprioritaskan
        const val MIN_STREAK_TO_EMIT        = 6       // streak minimal kata biasa
        const val PHRASE_STREAK_TO_EMIT     = 4       // streak minimal frasa/huruf/angka

        // ── Confidence Threshold ───────────────────────────────────────────
        /**
         * FIX Bug #1: RILIS_CONF diturunkan dari 0.40f → 0.22f.
         * Data training rilis hanya 8 file raw → confidence real-world
         * model untuk kelas rilis hanya 19–28% (terlihat di log).
         * Dengan 0.22f, rilis dengan conf ≥22% sudah terdeteksi.
         */
        const val RILIS_CONF                = 0.22f

        /**
         * FIX Bug #3: Tambahkan minimum confidence untuk phrase priority.
         * Frasa hanya diprioritaskan jika rata-rata confidence-nya ≥ 0.55.
         * Ini mencegah "selamat_datang" menang saat confidence rendah
         * akibat frame transisi tangan.
         */
        const val MIN_PHRASE_CONF           = 0.55f

        /**
         * FIX Bug #7: FREQ_DOMINANCE_THRESHOLD sekarang DIPAKAI di emitBestVote().
         * Jika frequencyRatio < 0.75f, artinya kata lain juga mendapat banyak
         * votes → prediksi tidak cukup dominan → perlu confidence yang lebih
         * tinggi (MIN_AVG_CONF_FOR_EMIT) untuk bisa di-emit.
         * Jika frequencyRatio >= 0.75f, kata ini mendominasi voting →
         * cukup lolos ABSOLUTE_MIN_CONF_TO_EMIT saja.
         */
        const val FREQ_DOMINANCE_THRESHOLD  = 0.75f   // 75% frame dominan

        /**
         * Minimum avg confidence untuk emit jika frekuensi TIDAK dominan.
         * Dipakai ketika frequencyRatio < FREQ_DOMINANCE_THRESHOLD.
         */
        const val MIN_AVG_CONF_FOR_EMIT     = 0.45f   // min avg conf (dipakai jika freq < 75%)

        /**
         * FIX Bug #6: ABSOLUTE_MIN_CONF_TO_EMIT sekarang DIPAKAI di emitBestVote().
         * Ini adalah floor mutlak — bahkan jika frekuensi 100% dominan,
         * kata tetap di-reject jika avg confidence-nya < 0.35f.
         * Ini mencegah noise yang sangat konsisten tapi tidak yakin
         * (misal "j" 34% terus-menerus) dari ter-emit.
         */
        const val ABSOLUTE_MIN_CONF_TO_EMIT = 0.35f   // absolute floor, selalu reject jika < 35%

        /**
         * FIX v4.3.1: Turunkan FRAME_CONFIDENCE_THRESHOLD dari 0.25f → 0.12f.
         * Alasan: user melakukan gestur berikutnya ~3+ detik setelah emit pertama.
         * Dengan threshold 0.25f, gesture yang masuk dengan 15% confidence di-reject
         * dan tidak terdeteksi sebagai "activity" → finalisasi terlalu cepat (2 detik).
         * Dengan 0.12f, bahkan gesture low-confidence akan termasuk dalam voteCounter,
         * sehingga scheduleAutoFinalize dapat mendeteksi sebagai "gesture activity"
         * dan extend delay agar user punya waktu lebih untuk melengkapi kalimat.
         */
        const val FRAME_CONFIDENCE_THRESHOLD = 0.12f  // reject frame < 12% conf

        // ── Cooldown & Flush ───────────────────────────────────────────────
        const val POST_EMIT_COOLDOWN        = 15      // frame cooldown setelah emit

        /**
         * FIX Bug #2: Setelah emit berhasil, flush ringBuffer sehingga
         * hanya menyisakan BUFFER_KEEP_AFTER_EMIT frame terbaru.
         * Nilai = WINDOW_SIZE / 2 = 25 frame (~1.25 detik).
         */
        const val BUFFER_KEEP_AFTER_EMIT    = WINDOW_SIZE / 2  // = 25 frame
    }

    // ── Dynamic Confidence Thresholds ──────────────────────────────────────
    // Dihitung dari gestureSensitivity (0-100)
    // 0 = paling ketat (confidence tinggi), 100 = paling santai (confidence rendah)
    private val dynamicFrameConfidenceThreshold: Float
    private val dynamicAbsoluteMinConf: Float
    private val dynamicMinAvgConf: Float
    private val dynamicRilisConf: Float
    
    // ── Dynamic Streak & Vote Thresholds ────────────────────────────────────
    // Dihitung dari gestureStreakSensitivity & gestureVoteSensitivity (0-100)
    private val dynamicMinStreakToEmit: Int
    private val dynamicMinVoteToEmit: Int
    private val dynamicPhraseStreakToEmit: Int  // Phrase/letter/digit = 2/3 dari word streak

    init {
        // Konversi confidence sensitivity (0-100) ke multiplier confidence
        // 0% sensitivity → 1.3x multiplier (threshold lebih tinggi)
        // 50% sensitivity → 1.0x multiplier (default)
        // 100% sensitivity → 0.7x multiplier (threshold lebih rendah)
        val confidenceSensitivityMultiplier = when {
            gestureSensitivity < 50 -> {
                // Ketat: 0% → 1.3x, 50% → 1.0x
                1.3f - (gestureSensitivity / 50f) * 0.3f
            }
            else -> {
                // Santai: 50% → 1.0x, 100% → 0.7x
                1.0f - ((gestureSensitivity - 50) / 50f) * 0.3f
            }
        }

        // Apply multiplier ke confidence thresholds
        dynamicFrameConfidenceThreshold = (FRAME_CONFIDENCE_THRESHOLD * confidenceSensitivityMultiplier).coerceIn(0.05f, 0.5f)
        dynamicAbsoluteMinConf = (ABSOLUTE_MIN_CONF_TO_EMIT * confidenceSensitivityMultiplier).coerceIn(0.2f, 0.6f)
        dynamicMinAvgConf = (MIN_AVG_CONF_FOR_EMIT * confidenceSensitivityMultiplier).coerceIn(0.25f, 0.7f)
        dynamicRilisConf = (RILIS_CONF * confidenceSensitivityMultiplier).coerceIn(0.15f, 0.4f)

        // Konversi streak sensitivity (0-100) ke dynamic streak threshold
        // 0% sensitivity → 10 (ketat, perlu 10x berturut-turut)
        // 50% sensitivity → 6 (default)
        // 100% sensitivity → 1 (santai, hanya 1x)
        dynamicMinStreakToEmit = when {
            gestureStreakSensitivity < 50 -> {
                // Ketat: 0% → 10, 50% → 6
                10 - (gestureStreakSensitivity / 50f) * 4f
            }
            else -> {
                // Santai: 50% → 6, 100% → 1
                6 - ((gestureStreakSensitivity - 50) / 50f) * 5f
            }
        }.toInt().coerceIn(1, 10)

        // Konversi vote sensitivity (0-100) ke dynamic vote threshold
        // 0% sensitivity → 8 (ketat, perlu 8 votes)
        // 50% sensitivity → 5 (default)
        // 100% sensitivity → 1 (santai, hanya 1 vote)
        dynamicMinVoteToEmit = when {
            gestureVoteSensitivity < 50 -> {
                // Ketat: 0% → 8, 50% → 5
                8 - (gestureVoteSensitivity / 50f) * 3f
            }
            else -> {
                // Santai: 50% → 5, 100% → 1
                5 - ((gestureVoteSensitivity - 50) / 50f) * 4f
            }
        }.toInt().coerceIn(1, 8)

        // Phrase streak = 2/3 dari word streak (min 1)
        dynamicPhraseStreakToEmit = (dynamicMinStreakToEmit * 2 / 3).coerceAtLeast(1)

        android.util.Log.i("GloveRealtimeEngine",
            "✓ Sensitivity | Confidence: $gestureSensitivity% | Streak: $gestureStreakSensitivity% | Vote: $gestureVoteSensitivity% | " +
                    "Frame: %.2f | Absolute: %.2f | AvgConf: %.2f | Rilis: %.2f | " +
                    "MinStreak: $dynamicMinStreakToEmit | PhraseStreak: $dynamicPhraseStreakToEmit | MinVote: $dynamicMinVoteToEmit"
                .format(dynamicFrameConfidenceThreshold,
                    dynamicAbsoluteMinConf, dynamicMinAvgConf, dynamicRilisConf))
    }

    private val ringBuffer         = ArrayDeque<FloatArray>(RING_BUFFER_MAX)
    private val voteCounter        = mutableMapOf<Int, Int>()
    private val confAccum          = mutableMapOf<Int, Float>()
    private var currentStreakLabel = ""
    private var streakCounter      = 0
    private var cooldown           = 0
    private var frameCount         = 0L
    private var lastEmittedWord    = ""

    // ── Public API ─────────────────────────────────────────────────────────

    fun pushFrame(frame: FloatArray) {
        synchronized(ringBuffer) {
            ringBuffer.addLast(frame)
            if (ringBuffer.size > RING_BUFFER_MAX) ringBuffer.removeFirst()
            frameCount++
            if (cooldown > 0) cooldown--
        }
    }

    fun isReadyForInference(): Boolean {
        synchronized(ringBuffer) {
            if (cooldown > 0) return false
            if (ringBuffer.size < WINDOW_SIZE) return false
            return true
        }
    }

    fun runInferenceTask() {
        val window: List<FloatArray>
        synchronized(ringBuffer) {
            // FIX Bug #5: Jika masih cooldown, reset streak agar tidak
            // diwariskan ke kata berikutnya, lalu return.
            if (cooldown > 0) {
                currentStreakLabel = ""
                streakCounter = 0
                return
            }
            if (ringBuffer.size < WINDOW_SIZE) return
            window = ringBuffer.takeLast(WINDOW_SIZE)
        }

        val input  = preprocessor.prepareInput(window)
        val output = runInference(input)

        val predIdx   = output.indices.maxByOrNull { output[it] } ?: return
        val predConf  = output[predIdx]
        val predLabel = labelMap[predIdx] ?: return

        android.util.Log.d("GloveRealtimeEngine",
            "Live: $predLabel (${(predConf * 100).toInt()}%) | Votes: ${voteCounter.values.sum()}")

        onLiveUpdate?.invoke(predLabel, predConf)

        val idleLabels = listOf("rilis", "z")
        val isIdle     = predLabel in idleLabels

        synchronized(this) {
            // ── Rilis / Idle: emit akumulasi + ALWAYS reset ────────────────
            if (isIdle && predConf >= dynamicRilisConf) {
                emitBestVote()
                // FIX Bug #4: Selalu reset votes saat rilis terdeteksi,
                // terlepas apakah emitBestVote melakukan emit atau tidak.
                currentStreakLabel = ""
                streakCounter = 0
                return
            }

            // ── Gesture aktif: filter per-frame confidence dulu ────────────
            if (!isIdle) {
                if (predConf < dynamicFrameConfidenceThreshold) {
                    android.util.Log.d("GloveRealtimeEngine",
                        "🔇 Noise rejected: '$predLabel' " +
                                "(${(predConf*100).toInt()}% < ${(dynamicFrameConfidenceThreshold*100).toInt()}% threshold))")
                    return
                }

                voteCounter[predIdx] = (voteCounter[predIdx] ?: 0) + 1
                confAccum[predIdx]   = (confAccum[predIdx]   ?: 0f) + predConf

                val isPhrase        = predLabel.contains("_")
                val isLetterOrDigit = predLabel.length == 1 || predLabel.all { it.isDigit() }
                val effectiveStreak = if (isPhrase || isLetterOrDigit) dynamicPhraseStreakToEmit
                else dynamicMinStreakToEmit

                if (predLabel == currentStreakLabel) {
                    streakCounter++
                    if (streakCounter >= effectiveStreak && predLabel != lastEmittedWord) {
                        android.util.Log.i("GloveRealtimeEngine",
                            "🔥 Streak Hit (Freq-Based): $predLabel! Auto-emitting...")
                        emitBestVote()
                        return
                    }
                } else {
                    currentStreakLabel = predLabel
                    streakCounter = 1
                }
            } else {
                currentStreakLabel = ""
                streakCounter = 0
            }
        }
    }

    fun reset() {
        synchronized(ringBuffer) { ringBuffer.clear() }
        synchronized(this) {
            resetVotes()
            cooldown           = 0
            frameCount         = 0L
            currentStreakLabel = ""
            streakCounter      = 0
            lastEmittedWord    = ""
        }
    }

    /** Snapshot vote saat ini — untuk debug/visualisasi */
    fun getVoteSnapshot(): List<Pair<String, Int>> {
        synchronized(this) {
            return voteCounter
                .entries
                .sortedByDescending { it.value }
                .take(5)
                .mapNotNull { (idx, count) ->
                    labelMap[idx]?.let { label -> Pair(label, count) }
                }
        }
    }

    // ── Private ─────────────────────────────────────────────────────────────

    private fun emitBestVote() {
        if (voteCounter.isEmpty()) {
            // FIX Bug #4: Pastikan streak juga bersih meski tidak ada vote
            currentStreakLabel = ""
            streakCounter = 0
            return
        }

        val totalVotes = voteCounter.values.sum()
        if (totalVotes < dynamicMinVoteToEmit) {
            resetVotes()
            return
        }

        // ── FIX Bug #3: Phrase Priority dengan syarat confidence minimum ───
        val phraseCandidate = voteCounter.entries
            .filter { (idx, votes) ->
                val label   = labelMap[idx] ?: ""
                val avgConf = (confAccum[idx] ?: 0f) / votes
                label.contains("_")
                        && votes >= MIN_PHRASE_VOTES
                        && avgConf >= MIN_PHRASE_CONF
            }
            .maxByOrNull { it.value }

        val selectedEntry = if (phraseCandidate != null) {
            android.util.Log.i("GloveRealtimeEngine",
                "⭐ Prioritas frasa: '${labelMap[phraseCandidate.key]}' " +
                        "(${phraseCandidate.value} votes)")
            phraseCandidate
        } else {
            voteCounter.maxByOrNull { it.value } ?: run {
                resetVotes()
                return
            }
        }

        val bestIdx   = selectedEntry.key
        val bestVote  = selectedEntry.value
        val bestConf  = (confAccum[bestIdx] ?: 0f) / bestVote
        val bestLabel = labelMap[bestIdx] ?: run {
            resetVotes()
            return
        }

        // Filter 1: Jangan emit idle
        if (bestLabel == "rilis" || bestLabel == "z") {
            resetVotes()
            return
        }

        // ── FIX Bug #6 & #7: Gunakan dynamic confidence thresholds ──────
        val frequencyRatio   = bestVote.toFloat() / (totalVotes + 0.1f)
        val hasAbsoluteFloor = bestConf >= dynamicAbsoluteMinConf
        val hasMinConfidence = bestConf >= dynamicMinAvgConf
        val hasDominance     = frequencyRatio >= FREQ_DOMINANCE_THRESHOLD

        // Filter 2: Absolute floor — reject tanpa pengecualian
        if (!hasAbsoluteFloor) {
            android.util.Log.d("GloveRealtimeEngine",
                "🚫 Rejected: '$bestLabel' " +
                        "(AvgConf: ${(bestConf*100).toInt()}%) " +
                        "— di bawah absolute floor ${(dynamicAbsoluteMinConf*100).toInt()}%")
            currentStreakLabel = ""
            streakCounter = 0
            resetVotes()
            return
        }

        // Filter 3: Jika frekuensi tidak dominan, perlu confidence yang lebih tinggi
        if (!hasDominance && !hasMinConfidence) {
            android.util.Log.d("GloveRealtimeEngine",
                "🚫 Rejected: '$bestLabel' " +
                        "(AvgConf: ${(bestConf*100).toInt()}%, " +
                        "Freq: ${(frequencyRatio*100).toInt()}%) " +
                        "— confidence rendah dan tidak dominan")
            currentStreakLabel = ""
            streakCounter = 0
            resetVotes()
            return
        }

        // Warning jika dominan tapi confidence pas-pasan (lolos tapi dicatat)
        if (hasDominance && !hasMinConfidence) {
            android.util.Log.w("GloveRealtimeEngine",
                "⚠ Emitting '$bestLabel' — dominan (${(frequencyRatio*100).toInt()}%) " +
                        "tapi confidence pas batas (${(bestConf*100).toInt()}%)")
        }

        android.util.Log.i("GloveRealtimeEngine",
            "✓ Kata Ter-Emit: '$bestLabel' " +
                    "(Freq: ${(frequencyRatio*100).toInt()}%, " +
                    "AvgConf: ${(bestConf*100).toInt()}%, " +
                    "Votes: $bestVote)")

        onWordEmit(bestLabel, bestConf, bestVote)

        lastEmittedWord    = bestLabel
        cooldown           = POST_EMIT_COOLDOWN
        currentStreakLabel = ""
        streakCounter      = 0

        resetVotes()

        // ── FIX Bug #2: Partial flush ringBuffer setelah emit ─────────────
        synchronized(ringBuffer) {
            while (ringBuffer.size > BUFFER_KEEP_AFTER_EMIT) {
                ringBuffer.removeFirst()
            }
        }
        android.util.Log.d("GloveRealtimeEngine",
            "🧹 Ring buffer flushed → ${BUFFER_KEEP_AFTER_EMIT} frame tersisa")
    }

    private fun resetVotes() {
        voteCounter.clear()
        confAccum.clear()
    }

    private fun runInference(input: Array<Array<FloatArray>>): FloatArray {
        val output = Array(1) { FloatArray(labelMap.size) }
        try {
            interpreter.run(input, output)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return output[0]
    }
}