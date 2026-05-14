# 📱 SmartGlove Android — Panduan Implementasi Lengkap (v4.1)

> **Strategi baru: Real-time per-frame inference** — mirip Google Translate suara, setiap frame diproses terus-menerus, prediksi terakumulasi, yang paling dominan menang sebelum jeda `rilis`.

---

## Daftar Isi

1. [Arsitektur Sistem](#1-arsitektur-sistem)
2. [Strategi Inference: Per-Frame Accumulation](#2-strategi-inference-per-frame-accumulation)
3. [Perbandingan: Sliding Window Lama vs Real-time Baru](#3-perbandingan-sliding-window-lama-vs-real-time-baru)
4. [Preprocessing Wajib](#4-preprocessing-wajib)
5. [Implementasi Kotlin Lengkap](#5-implementasi-kotlin-lengkap)
6. [Alur Data End-to-End](#6-alur-data-end-to-end)
7. [scaler_params.json](#7-scaler_paramsjson)
8. [Parameter Tuning](#8-parameter-tuning)
9. [Performa Model](#9-performa-model)
10. [Catatan Penting & Troubleshooting](#10-catatan-penting--troubleshooting)

---

## 1. Arsitektur Sistem

```
ESP32 (SmartGlove)
    │  ~19 Hz, JSON per frame
    │  {"flex1_L":512, "flex2_L":480, ..., "accX_L":0.12, "gyroZ_R":0.03}
    ▼
Android App
    ├── BLEFrameReceiver       → terima frame via BLE/WiFi
    ├── GloveSensorPreprocessor → normalisasi flex + gyro trim
    ├── RingBuffer (500 frame)  → simpan sliding history
    ├── GloveRealtimeEngine     → inference per-frame + akumulasi
    └── UI / TTS                → tampilkan kata + suara
```

---

## 2. Strategi Inference: Per-Frame Accumulation

### Konsep (mirip Google Translate suara)

Alih-alih menunggu window penuh lalu predict sekali, **setiap frame baru langsung memicu inference**. Hasilnya diakumulasi dalam "vote counter". Ketika `rilis` terdeteksi → kata dengan vote terbanyak di-emit.

```
Frame ESP32 masuk terus-menerus (~19 Hz):

f1   → [window: f1..f30]   → pred "mau" 72%   → vote["mau"]++ 
f2   → [window: f2..f31]   → pred "mau" 74%   → vote["mau"]++
f3   → [window: f3..f32]   → pred "rilis" 91% → ABAIKAN (masih akumulasi)
f4   → [window: f4..f33]   → pred "mau" 81%   → vote["mau"]++
f5   → [window: f5..f34]   → pred "mau" 85%   → vote["mau"]++
...
f18  → [window: f18..f47]  → pred "mau" 89%   → vote["mau"]++  
f19  → [window: f19..f48]  → pred "rilis" 96% → 🔔 EMIT "mau" (vote tertinggi)
                                                   reset semua vote
f20  → [window: f20..f49]  → pred "rilis" 94% → (masih jeda rilis)
f21  → [window: f21..f50]  → pred "makan" 68% → vote["makan"]++
...
```

### Mengapa ini lebih akurat dari sliding window biasa

| Aspek | Sliding Window (lama) | Per-Frame Accumulation (baru) |
|-------|----------------------|-------------------------------|
| **Frekuensi inference** | Setiap 6 frame (~0.3 detik sekali) | Setiap 1 frame (~0.05 detik sekali) |
| **Jumlah vote per kata** | 3 kali konfirmasi saja | 10–20 kali vote per kata |
| **Tahan noise** | Rendah (1 prediksi buruk = reset) | Tinggi (mayoritas vote menang) |
| **Akurasi efektif** | Bergantung timing | Bergantung dominasi statistik |
| **CPU Android** | Ringan | **Berat** (tapi lebih akurat) |
| **Latency deteksi** | ~1 detik | ~0.5 detik (deteksi lebih cepat) |

> ⚠️ **Trade-off**: Baterai dan CPU lebih boros. Tapi untuk AAC (Augmentative & Alternative Communication), **akurasi jauh lebih penting** dari efisiensi daya.

---

## 3. Perbandingan: Sliding Window Lama vs Real-time Baru

```
LAMA (step=6, confirm=3):
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━►
  [──────────30f──────────]          inference
        [──────────30f──────────]    inference (6f kemudian)
              [──────────30f──────────] inference (6f lagi)
  
  Predict sama 3× → EMIT
  Total waktu: ~1.0 detik minimum

BARU (step=1, vote-based):
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━►
[──────────30f──────────]           inference f1
 [──────────30f──────────]          inference f2
  [──────────30f──────────]         inference f3
   [──────────30f──────────]        ...setiap frame
    ...
              [rilis terdeteksi]    → EMIT kata dengan vote terbanyak

  Hasilnya: kata yang paling konsisten diprediksi selama gesture berlangsung
  Total waktu: tergantung durasi gesture (lebih natural)
```

---

## 4. Preprocessing Wajib

> ⚠️ **KRITIS**: Urutan preprocessing di Android **harus identik** dengan saat training. Jika berbeda, distribusi data meleset → akurasi turun drastis.

### 4.1 Urutan Feature (22 kolom)

```
Index  Nama         Keterangan
─────────────────────────────────────────
0      flex1_L      Flex sensor jari 1 kiri
1      flex2_L      Flex sensor jari 2 kiri
2      flex3_L      Flex sensor jari 3 kiri
3      flex4_L      Flex sensor jari 4 kiri
4      flex5_L      Flex sensor jari 5 kiri
5      accX_L       Accelerometer X kiri
6      accY_L       Accelerometer Y kiri
7      accZ_L       Accelerometer Z kiri
8      gyroX_L      Gyroscope X kiri  ← trim threshold 1.2
9      gyroY_L      Gyroscope Y kiri  ← trim threshold 1.2
10     gyroZ_L      Gyroscope Z kiri  ← trim threshold 1.2
11     flex1_R      Flex sensor jari 1 kanan
12     flex2_R      Flex sensor jari 2 kanan
13     flex3_R      Flex sensor jari 3 kanan
14     flex4_R      Flex sensor jari 4 kanan
15     flex5_R      Flex sensor jari 5 kanan
16     accX_R       Accelerometer X kanan
17     accY_R       Accelerometer Y kanan
18     accZ_R       Accelerometer Z kanan
19     gyroX_R      Gyroscope X kanan ← trim threshold 1.2
20     gyroY_R      Gyroscope Y kanan ← trim threshold 1.2
21     gyroZ_R      Gyroscope Z kanan ← trim threshold 1.2
```

### 4.2 Normalisasi Flex

```kotlin
// Flex sensor: raw 0–1023 → normalized 0.0–1.0
val flexNorm = rawFlexValue / 1023.0f
```

### 4.3 Gyro Trim (WAJIB — threshold 1.2 deg/s)

```kotlin
// MPU6050 punya noise ±1–2 deg/s saat diam
// Training dilakukan dengan magnitude < 1.2 → di-set 0.0 eksplisit
// Android WAJIB melakukan hal yang sama

fun gyroTrim(value: Float, threshold: Float = 1.2f): Float {
    return if (kotlin.math.abs(value) < threshold) 0.0f else value
}
```

### 4.4 Resample ke 300 timestep

Model dilatih dengan input shape `[1, 300, 22]`. Window 30 frame perlu diresample ke 300 timestep sebelum masuk TFLite.

```kotlin
fun resample(frames: List<FloatArray>, targetLen: Int = 300): Array<FloatArray> {
    val srcLen = frames.size
    return Array(targetLen) { t ->
        val srcIdx = (t.toFloat() / targetLen * srcLen)
            .toInt()
            .coerceIn(0, srcLen - 1)
        frames[srcIdx].copyOf()
    }
}
```

### 4.5 StandardScaler

```kotlin
fun applyScaler(
    frames: Array<FloatArray>,
    mean: FloatArray,
    std: FloatArray
): Array<FloatArray> {
    return Array(frames.size) { t ->
        FloatArray(frames[t].size) { f ->
            val s = if (std[f] > 1e-8f) std[f] else 1.0f
            (frames[t][f] - mean[f]) / s
        }
    }
}
```

---

## 5. Implementasi Kotlin Lengkap

### 5.1 GloveSensorPreprocessor.kt

```kotlin
class GloveSensorPreprocessor(
    private val mean: FloatArray,       // dari scaler_params.json
    private val std: FloatArray,        // dari scaler_params.json
    private val gyroThreshold: Float = 1.2f,
    private val targetTimesteps: Int = 300
) {
    companion object {
        val GYRO_INDICES = intArrayOf(8, 9, 10, 19, 20, 21)  // index gyro dalam 22 feature
    }

    fun parseFrame(json: JSONObject): FloatArray {
        val frame = FloatArray(22)

        // Flex — normalisasi 0–1
        frame[0]  = json.getDouble("flex1_L").toFloat() / 1023f
        frame[1]  = json.getDouble("flex2_L").toFloat() / 1023f
        frame[2]  = json.getDouble("flex3_L").toFloat() / 1023f
        frame[3]  = json.getDouble("flex4_L").toFloat() / 1023f
        frame[4]  = json.getDouble("flex5_L").toFloat() / 1023f

        // Acc kiri (tidak di-trim)
        frame[5]  = json.getDouble("accX_L").toFloat()
        frame[6]  = json.getDouble("accY_L").toFloat()
        frame[7]  = json.getDouble("accZ_L").toFloat()

        // Gyro kiri — TRIM
        frame[8]  = gyroTrim(json.getDouble("gyroX_L").toFloat())
        frame[9]  = gyroTrim(json.getDouble("gyroY_L").toFloat())
        frame[10] = gyroTrim(json.getDouble("gyroZ_L").toFloat())

        // Flex kanan
        frame[11] = json.getDouble("flex1_R").toFloat() / 1023f
        frame[12] = json.getDouble("flex2_R").toFloat() / 1023f
        frame[13] = json.getDouble("flex3_R").toFloat() / 1023f
        frame[14] = json.getDouble("flex4_R").toFloat() / 1023f
        frame[15] = json.getDouble("flex5_R").toFloat() / 1023f

        // Acc kanan
        frame[16] = json.getDouble("accX_R").toFloat()
        frame[17] = json.getDouble("accY_R").toFloat()
        frame[18] = json.getDouble("accZ_R").toFloat()

        // Gyro kanan — TRIM
        frame[19] = gyroTrim(json.getDouble("gyroX_R").toFloat())
        frame[20] = gyroTrim(json.getDouble("gyroY_R").toFloat())
        frame[21] = gyroTrim(json.getDouble("gyroZ_R").toFloat())

        return frame
    }

    private fun gyroTrim(value: Float): Float =
        if (kotlin.math.abs(value) < gyroThreshold) 0.0f else value

    fun resample(frames: List<FloatArray>): Array<FloatArray> {
        val srcLen = frames.size
        if (srcLen == 0) return Array(targetTimesteps) { FloatArray(22) }
        return Array(targetTimesteps) { t ->
            val srcIdx = (t.toFloat() / targetTimesteps * srcLen)
                .toInt().coerceIn(0, srcLen - 1)
            frames[srcIdx].copyOf()
        }
    }

    fun applyScaler(frames: Array<FloatArray>): Array<FloatArray> {
        return Array(frames.size) { t ->
            FloatArray(22) { f ->
                val s = if (std[f] > 1e-8f) std[f] else 1.0f
                (frames[t][f] - mean[f]) / s
            }
        }
    }

    /** Pipeline lengkap: List<frame> → [1, 300, 22] siap masuk TFLite */
    fun prepareInput(frames: List<FloatArray>): Array<Array<FloatArray>> {
        val resampled = resample(frames)
        val scaled    = applyScaler(resampled)
        return arrayOf(scaled)   // shape [1, 300, 22]
    }
}
```

### 5.2 GloveRealtimeEngine.kt (inti — per-frame accumulation)

```kotlin
/**
 * Engine inference real-time per frame.
 *
 * Strategi: mirip Google Translate suara.
 * - Setiap frame baru → langsung inference (window 30 frame terakhir).
 * - Hasil prediksi diakumulasi sebagai "vote" per label.
 * - Saat rilis terdeteksi dengan confidence tinggi → emit label vote terbanyak.
 *
 * Trade-off: CPU berat, tapi akurasi maksimal.
 */
class GloveRealtimeEngine(
    private val preprocessor: GloveSensorPreprocessor,
    private val interpreter: Interpreter,
    private val labelMap: Map<Int, String>,
    private val rilisIndex: Int,
    private val onWordEmit: (word: String, confidence: Float, voteCount: Int) -> Unit,
    private val onLiveUpdate: ((label: String, conf: Float) -> Unit)? = null
) {
    companion object {
        const val WINDOW_SIZE       = 30      // frame per window (≈1.6 detik data)
        const val CONF_THRESHOLD    = 0.65f   // minimum confidence gesture dihitung
        const val RILIS_CONF        = 0.55f   // minimum confidence rilis untuk trigger emit
        const val RILIS_STREAK      = 4       // berapa inference rilis berturut-turut → emit
        const val MIN_VOTE_TO_EMIT  = 5       // minimal vote terkumpul sebelum bisa emit
        const val POST_EMIT_COOLDOWN = 20     // frame jeda setelah emit (≈1 detik)
    }

    private val ringBuffer   = ArrayDeque<FloatArray>(600)
    private val voteCounter  = mutableMapOf<Int, Int>()      // label → jumlah vote
    private val confAccum    = mutableMapOf<Int, Float>()    // label → total confidence
    private var rilisStreak  = 0
    private var cooldown     = 0
    private var frameCount   = 0L

    fun pushFrame(frame: FloatArray) {
        ringBuffer.addLast(frame)
        if (ringBuffer.size > 600) ringBuffer.removeFirst()
        frameCount++

        if (cooldown > 0) { cooldown--; return }
        if (ringBuffer.size < WINDOW_SIZE) return   // belum cukup data

        // ── Inference ──────────────────────────────────────────────────────
        val window  = ringBuffer.takeLast(WINDOW_SIZE)
        val input   = preprocessor.prepareInput(window)
        val output  = runInference(input)

        val predIdx  = output.indices.maxByOrNull { output[it] }!!
        val predConf = output[predIdx]
        val predLabel = labelMap[predIdx] ?: return

        // Kirim update live ke UI (opsional — untuk debug/visualisasi)
        onLiveUpdate?.invoke(predLabel, predConf)

        // ── Rilis terdeteksi ───────────────────────────────────────────────
        if (predIdx == rilisIndex && predConf >= RILIS_CONF) {
            rilisStreak++

            if (rilisStreak >= RILIS_STREAK) {
                // Emit kata terbaik dari vote yang terkumpul
                emitBestVote()
                rilisStreak = 0
            }
            return
        }

        // ── Gesture terdeteksi ─────────────────────────────────────────────
        rilisStreak = 0  // reset streak rilis

        if (predIdx != rilisIndex && predConf >= CONF_THRESHOLD) {
            // Akumulasi vote
            voteCounter[predIdx] = (voteCounter[predIdx] ?: 0) + 1
            confAccum[predIdx]   = (confAccum[predIdx]   ?: 0f) + predConf
        }
    }

    private fun emitBestVote() {
        if (voteCounter.isEmpty()) return

        val totalVotes = voteCounter.values.sum()
        if (totalVotes < MIN_VOTE_TO_EMIT) {
            // Terlalu sedikit data — abaikan (mungkin gerakan tidak sengaja)
            resetVotes()
            return
        }

        // Cari label dengan vote terbanyak
        val bestIdx   = voteCounter.maxByOrNull { it.value }!!.key
        val bestVote  = voteCounter[bestIdx]!!
        val bestConf  = (confAccum[bestIdx] ?: 0f) / bestVote  // rata-rata confidence
        val bestLabel = labelMap[bestIdx] ?: return

        onWordEmit(bestLabel, bestConf, bestVote)
        cooldown = POST_EMIT_COOLDOWN
        resetVotes()
    }

    private fun resetVotes() {
        voteCounter.clear()
        confAccum.clear()
    }

    private fun runInference(input: Array<Array<FloatArray>>): FloatArray {
        val output = Array(1) { FloatArray(labelMap.size) }
        interpreter.run(input, output)
        return output[0]
    }

    fun reset() {
        ringBuffer.clear()
        resetVotes()
        rilisStreak = 0
        cooldown    = 0
        frameCount  = 0L
    }

    /** Snapshot vote saat ini — untuk debug/visualisasi real-time */
    fun getVoteSnapshot(): List<Pair<String, Int>> {
        return voteCounter
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .mapNotNull { (idx, count) ->
                labelMap[idx]?.let { label -> Pair(label, count) }
            }
    }
}
```

### 5.3 Integrasi di Activity/Fragment

```kotlin
class GestureActivity : AppCompatActivity() {

    private lateinit var engine: GloveRealtimeEngine
    private lateinit var preprocessor: GloveSensorPreprocessor
    private lateinit var tflite: Interpreter
    private var kalimat = StringBuilder()
    private lateinit var tts: TextToSpeech

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1. Load scaler params
        val params     = loadScalerParams()           // baca scaler_params.json
        val mean       = params.mean
        val std        = params.std
        val rilisIdx   = params.rilisLabelIndex       // e.g. 87
        val labelMap   = loadLabelMap()               // index → string

        // 2. Inisialisasi preprocessor
        preprocessor = GloveSensorPreprocessor(
            mean           = mean,
            std            = std,
            gyroThreshold  = params.gyroTrimThreshold,  // 1.2f
            targetTimesteps = params.nTimesteps          // 300
        )

        // 3. Inisialisasi TFLite
        tflite = Interpreter(
            loadModelFile("smartglove_model_f32.tflite"),
            Interpreter.Options().apply {
                numThreads = 4   // gunakan 4 thread untuk inference cepat
                useXNNPack = true
            }
        )

        // 4. Inisialisasi engine
        engine = GloveRealtimeEngine(
            preprocessor = preprocessor,
            interpreter  = tflite,
            labelMap     = labelMap,
            rilisIndex   = rilisIdx,
            onWordEmit   = { word, conf, votes ->
                runOnUiThread {
                    kalimat.append(" $word")
                    tvOutput.text = kalimat.toString().trim()
                    tvDebug.text  = "✅ $word (conf: ${"%.0f".format(conf*100)}%, votes: $votes)"
                    tts.speak(word, TextToSpeech.QUEUE_ADD, null, null)
                }
            },
            onLiveUpdate = { label, conf ->
                // Live update tiap frame — untuk visualisasi bar/debug
                runOnUiThread {
                    tvLive.text = "🔴 LIVE: $label (${"%.0f".format(conf*100)}%)"
                    updateVoteBar(engine.getVoteSnapshot())
                }
            }
        )
    }

    // Dipanggil setiap frame dari BLE/WiFi
    fun onFrameReceived(json: JSONObject) {
        val frame = preprocessor.parseFrame(json)
        engine.pushFrame(frame)
    }

    private fun updateVoteBar(votes: List<Pair<String, Int>>) {
        // Tampilkan bar kandidat kata saat ini (opsional, untuk UX transparan)
        val top = votes.joinToString("  |  ") { (label, count) -> "$label:$count" }
        tvVotes.text = top
    }

    fun onClearClicked() {
        kalimat.clear()
        engine.reset()
        tvOutput.text = ""
    }
}
```

---

## 6. Alur Data End-to-End

```
ESP32 JSON frame
        │
        ▼
parseFrame()
  ├─ flex / 1023       → [0.0–1.0]
  ├─ acc (as-is)       → nilai mentah
  └─ gyro trim < 1.2   → 0.0f
        │
        ▼
RingBuffer.addLast(frame)   ← setiap frame langsung disimpan
        │
        ▼ (setiap frame, bukan setiap N frame)
takeLast(30 frame)
        │
        ▼
resample(30 → 300 timestep)
        │
        ▼
applyScaler(StandardScaler: mean, std)
        │
        ▼
TFLite Interpreter.run([1, 300, 22])
        │
        ▼
output[88 kelas] → argmax → predIdx, predConf
        │
        ├─ predIdx == rilisIndex && conf ≥ 0.55
        │       └─ rilisStreak++
        │           └─ rilisStreak ≥ 4 → emitBestVote()
        │                                   → onWordEmit(label, avgConf, totalVotes)
        │
        └─ predIdx != rilisIndex && conf ≥ 0.65
                └─ voteCounter[predIdx]++
                   confAccum[predIdx] += conf
```

---

## 7. scaler_params.json

File ini **wajib disimpan di `assets/`** dan dibaca saat init.

```json
{
  "mean": [0.412, 0.388, 0.401, 0.375, 0.390,
           0.023, -0.981, 0.156, 0.0, 0.0, 0.0,
           0.405, 0.391, 0.378, 0.403, 0.387,
           0.021, -0.978, 0.149, 0.0, 0.0, 0.0],
  "std":  [0.183, 0.174, 0.180, 0.167, 0.172,
           0.311, 0.298, 0.267, 1.821, 1.744, 1.688,
           0.179, 0.168, 0.175, 0.182, 0.165,
           0.308, 0.291, 0.261, 1.799, 1.712, 1.655],

  "gyro_trim_threshold": 1.2,
  "rilis_class": "rilis",
  "rilis_label_index": 87,

  "feature_order": [
    "flex1_L","flex2_L","flex3_L","flex4_L","flex5_L",
    "accX_L","accY_L","accZ_L",
    "gyroX_L","gyroY_L","gyroZ_L",
    "flex1_R","flex2_R","flex3_R","flex4_R","flex5_R",
    "accX_R","accY_R","accZ_R",
    "gyroX_R","gyroY_R","gyroZ_R"
  ],

  "n_timesteps": 300,
  "n_features": 22,
  "n_classes": 88,
  "model_version": "v4.1-finetune"
}
```

> ⚠️ Nilai `mean` dan `std` di atas adalah **contoh placeholder**. Gunakan nilai **output dari Cell 10 (`scaler_params.json`)** hasil training Anda.

---

## 8. Parameter Tuning

### Parameter Engine

| Parameter | Default | Penjelasan | Efek jika dinaikkan |
|-----------|---------|------------|---------------------|
| `WINDOW_SIZE` | 30 | Frame per window inference | Lebih akurat, lebih lambat startup |
| `CONF_THRESHOLD` | 0.65 | Min confidence agar masuk vote | Lebih sedikit vote → lebih selektif |
| `RILIS_CONF` | 0.55 | Min confidence rilis dianggap valid | Lebih tinggi → rilis lebih susah trigger |
| `RILIS_STREAK` | 4 | Berapa inference rilis berturut → emit | Lebih besar → butuh "diam" lebih lama |
| `MIN_VOTE_TO_EMIT` | 5 | Minimal vote sebelum emit | Lebih besar → gesture singkat diabaikan |
| `POST_EMIT_COOLDOWN` | 20 | Frame jeda setelah emit | Lebih besar → jeda antar kata lebih lama |

### Tips Tuning Berdasarkan Kondisi

| Kondisi | Solusi |
|---------|--------|
| Banyak kata ganda (double emit) | Naikkan `POST_EMIT_COOLDOWN` → 30 |
| Gesture singkat tidak terdeteksi | Turunkan `MIN_VOTE_TO_EMIT` → 3 |
| Terlalu banyak false positive | Naikkan `CONF_THRESHOLD` → 0.70 |
| Rilis tidak terdeteksi (kata menyatu) | Turunkan `RILIS_CONF` → 0.45, turunkan `RILIS_STREAK` → 3 |
| Prediksi salah tapi vote banyak | Cek preprocessing — kemungkinan gyro trim tidak dipakai |

### Optimasi CPU

```kotlin
// Gunakan thread terpisah agar tidak block UI
private val inferenceThread = Executors.newSingleThreadExecutor()

fun onFrameReceived(json: JSONObject) {
    val frame = preprocessor.parseFrame(json)
    inferenceThread.submit {
        engine.pushFrame(frame)
    }
}
```

---

## 9. Performa Model

### Hasil Fine-tune (v4.1)

| Metrik | Nilai |
|--------|-------|
| **Test Accuracy** | **97.22%** ✅ |
| **Rilis Accuracy** | **100%** ✅ |
| Angka (0–9) | 91.7% |
| Huruf (A–Z) | 100% |
| Kata (vocab) | 96.2% |
| Frasa | 100% |

### Perubahan dari v4.0

| Parameter | v4.0 | v4.1 (fine-tuned) |
|-----------|------|-------------------|
| Test Accuracy | 96.53% | **97.22%** |
| Gyro Threshold | 3.0 deg/s | **1.2 deg/s** |
| Trim Buffer | 5 frame | **8 frame** |
| RILIS_CONF | 0.60 | **0.55** |
| COOLDOWN | 15 frame | **12 frame** |
| Strategi | Sliding window step=6 | **Per-frame accumulation** |

### Estimasi Performa Realtime di Android

| Device | Inferensi per detik | Status |
|--------|--------------------:|--------|
| Midrange (Snapdragon 680) | ~15 fps | ✅ Cukup (frame ESP32 ~19 Hz) |
| Flagship (Snapdragon 8 Gen) | ~25 fps | ✅ Lebih dari cukup |
| Low-end (Helio G85) | ~8 fps | ⚠️ Gunakan step=2 sebagai fallback |

---

## 10. Catatan Penting & Troubleshooting

### ✅ Checklist Sebelum Deploy

- [ ] `gyro_trim_threshold = 1.2` — sama persis dengan training
- [ ] Urutan 22 feature sesuai `feature_order` di `scaler_params.json`
- [ ] Flex dinormalisasi: `raw / 1023.0f`
- [ ] Scaler mean/std dari file training (bukan hardcode)
- [ ] TFLite yang dipakai adalah hasil **fine-tune** (`smartglove_model_f32.tflite`)
- [ ] Inference berjalan di thread terpisah (bukan UI thread)
- [ ] `rilis_label_index` sesuai dengan nilai di `scaler_params.json`

### ❓ Troubleshooting

**Semua prediksi "rilis" terus**
→ Gyro trim terlalu agresif, atau scaler mean/std salah. Cek nilai mean dan std dari `scaler_params.json` hasil training.

**Kata tidak pernah di-emit**
→ `RILIS_STREAK` terlalu tinggi, atau `MIN_VOTE_TO_EMIT` terlalu besar. Turunkan keduanya untuk pengujian awal.

**Akurasi jauh di bawah 97%**
→ Preprocessing tidak identik dengan training. Paling sering penyebabnya: lupa gyro trim, atau urutan feature terbalik.

**Inference lambat, UI lag**
→ Pindahkan `engine.pushFrame()` ke thread terpisah (`Executors.newSingleThreadExecutor()`).

**Kata terpotong (hanya separuh gesture)**
→ `RILIS_CONF` terlalu rendah. Naikkan ke 0.65 agar rilis tidak mudah ter-trigger di tengah gesture.

---

*Panduan ini berlaku untuk model SmartGlove TCN v4.1 (fine-tuned). Update terakhir menyertakan strategi per-frame accumulation sebagai pengganti sliding window step-based.*
