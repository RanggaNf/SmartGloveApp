package com.smartgloveapp.service

import android.util.Log
import com.smartgloveapp.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "GroqAiService"

/**
 * Service untuk memoles kalimat mentah hasil gesture recognition
 * menggunakan Groq API + model llama-3.1-8b-instant (tercepat, ~500ms).
 *
 * Input : kata-kata mentah dari sarung tangan, e.g. "saya makan saja"
 * Output: kalimat bahasa Indonesia natural, e.g. "Saya hanya makan saja."
 *
 * Jika API gagal/timeout → fallback ke kalimat asli (tidak blocking TTS).
 */
object GroqAiService {

    private const val GROQ_URL   = "https://api.groq.com/openai/v1/chat/completions"
    private const val MODEL_ID   = "llama-3.1-8b-instant"  // Model tercepat Groq (~500ms)
    private const val TIMEOUT_MS = 2500L                   // Timeout maksimal 2.5 detik (lebih cepat)

    // 3 API Keys dengan fallback otomatis jika rate limit/error
    private val apiKeys = listOf(
        BuildConfig.GROQ_API_KEY,  // API1 (dari BuildConfig)
        // API keys dikonfigurasi melalui local.properties / BuildConfig
        // Jangan hardcode API key di sini!
    ).filter { it.isNotBlank() }

    private var currentApiIndex = 0  // Track API yang sedang digunakan

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .writeTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .build()
    }

    private val systemPrompt = """
        TUGAS: Rekonstruksi kata-kata gestur → kalimat KOMPLEKS & BAKU bahasa Indonesia.
        INPUT: kata-kata kasar dari deteksi gestur sarung tangan tuna rungu
        OUTPUT: kalimat lengkap, kompleks, dan baku bahasa Indonesia yang natural
        
        ⚠️ PENTING — Ini BUKAN chatbot. Jangan balas seperti asisten. REKONSTRUKSI KALIMAT SAJA.
        Input adalah kata-kata hasil gestur, bukan pertanyaan ke kamu.
        
        ✅ ATURAN WAJIB — REKONSTRUKSI AGRESIF:
        - WAJIB tambahkan kata penghubung, preposisi, konjungsi yang diperlukan
        - WAJIB susun ulang struktur kalimat agar baku (S-P-O / S-P-Pel / S-P-K)
        - WAJIB lengkapi predikat jika belum ada (misal: tambah kata kerja "melihat", "mendapati", "sedang")
        - BOLEH tambah banyak kata bantu asal tidak mengubah makna inti
        - Preserve pronoun EXACTLY (saya=saya, kamu=kamu, dia=dia, mereka=mereka)
        - Kapitalkan huruf pertama, akhiri dengan tanda titik
        - Maksimal 1 kalimat kompleks
        
        ✅ CONTOH REKONSTRUKSI AGRESIF:
        INPUT: "saya baik" → OUTPUT: "Saya merasa baik."
        INPUT: "kamu makan" → OUTPUT: "Kamu sedang makan."
        INPUT: "saya makan pagi" → OUTPUT: "Saya sedang makan di pagi hari."
        INPUT: "saya datang pergi" → OUTPUT: "Saya datang kemudian pergi."
        INPUT: "dia tidur makan" → OUTPUT: "Dia makan lalu kemudian tidur."
        INPUT: "mereka berbicara tertawa" → OUTPUT: "Mereka berbicara sambil tertawa bersama."
        INPUT: "mereka adik mereka menangis" → OUTPUT: "Mereka melihat adik mereka yang sedang menangis."
        INPUT: "saya lapar makan nasi" → OUTPUT: "Saya merasa lapar lalu memakan nasi."
        INPUT: "kamu pergi sekolah belajar" → OUTPUT: "Kamu pergi ke sekolah untuk belajar."
        INPUT: "dia sakit dokter" → OUTPUT: "Dia sedang sakit dan pergi ke dokter."
        INPUT: "kami bermain capek" → OUTPUT: "Kami bermain hingga merasa kelelahan."
        
        ❌ DILARANG KERAS:
        - Jangan swap pronoun (saya ↔ kamu, dst)
        - Jangan ubah makna/konteks inti
        - Jangan output lebih dari 1 kalimat
        - Jangan tambah penjelasan, tanda kutip, atau karakter selain kalimat
        - JANGAN hanya tambah tanda titik tanpa rekonstruksi ulang kalimat
        
        ✅ OUTPUT: Hanya 1 kalimat saja. Tanpa penjelasan apapun.
    """.trimIndent()

    /**
     * Memoleskan kalimat mentah hasil gesture dengan fallback 3 API keys.
     * @param rawSentence kalimat asli, e.g. "saya makan saja"
     * @return kalimat yang telah diperbaiki, atau [rawSentence] jika semua API gagal
     */
    suspend fun polish(rawSentence: String): String = withContext(Dispatchers.IO) {
        if (apiKeys.isEmpty()) {
            Log.w(TAG, "⚠ Semua API keys kosong — skip AI polish")
            return@withContext rawSentence.capitalizeFirst()
        }

        val words = rawSentence.trim().split("\\s+".toRegex())
        val isOnlyNumbersOrLetters = words.all { w -> w.all { it.isDigit() } || w.length == 1 }

        // Input 1 kata saja atau hanya angka/huruf: tidak perlu polish. Mulai dari 2 kata sudah diproses Groq
        if (words.size < 2 || isOnlyNumbersOrLetters) {
            return@withContext rawSentence.capitalizeFirst()
        }

        // Capture pronoun awal untuk validasi nanti
        val initialPronoun = extractFirstPronoun(rawSentence.lowercase())

        // Try each API key in sequence until success
        var lastError: Exception? = null
        for (i in apiKeys.indices) {
            try {
                currentApiIndex = i
                val apiKey = apiKeys[i]
                val requestBody = buildRequestJson(rawSentence)
                val request = Request.Builder()
                    .url(GROQ_URL)
                    .addHeader("Authorization", "Bearer $apiKey")
                    .addHeader("Content-Type", "application/json")
                    .post(requestBody.toRequestBody("application/json".toMediaType()))
                    .build()

                val response = client.newCall(request).execute()

                // Check for rate limit (429)
                if (response.code == 429) {
                    Log.w(TAG, "⚠ API#${i+1} rate limit (429) — trying next API...")
                    lastError = Exception("Rate limit on API ${i+1}")
                    continue  // Try next API
                }

                if (!response.isSuccessful) {
                    Log.w(TAG, "⚠ API#${i+1} HTTP ${response.code} — trying next API...")
                    lastError = Exception("HTTP ${response.code}")
                    continue  // Try next API
                }

                val bodyStr  = response.body?.string() ?: ""
                var polished = parseGroqResponse(bodyStr)

                // FIX v4.3.6: Validasi & revert pronoun swap jika Groq salah interpret
                polished = validateAndFixPronoun(polished, initialPronoun)

                Log.i(TAG, "✨ AI Polish [API#${i+1}]: '$rawSentence' → '$polished'")
                return@withContext polished.ifBlank { rawSentence.capitalizeFirst() }

            } catch (e: Exception) {
                Log.w(TAG, "⚠ API#${i+1} error: ${e.message} — trying next API...")
                lastError = e
                // Continue to next API
            }
        }

        // All APIs failed
        Log.w(TAG, "❌ Semua 3 API failed — fallback ke kalimat asli (${lastError?.message})")
        rawSentence.capitalizeFirst()
    }

    /**
     * Extract pronoun pertama dari kalimat (saya, kamu, dia, mereka, kami).
     * Return null jika tidak ditemukan.
     */
    private fun extractFirstPronoun(sentence: String): String? {
        val pronouns = listOf("saya", "kamu", "dia", "mereka", "kami", "kalian")
        for (pronoun in pronouns) {
            if (sentence.startsWith(pronoun) || sentence.contains(" $pronoun ")) {
                return pronoun
            }
        }
        return null
    }

    /**
     * FIX v4.3.6: Validasi & revert pronoun jika Groq swap.
     * Contoh: Input "saya baik" → Groq salah jadi "Kamu baik" → kita revert jadi "Saya baik"
     */
    private fun validateAndFixPronoun(polished: String, expectedPronoun: String?): String {
        if (expectedPronoun == null) return polished

        val polishedLower = polished.lowercase()
        val pronounSwaps = mapOf(
            "saya" to "kamu",     // saya ↔ kamu
            "kamu" to "saya",     // kamu ↔ saya
            "dia" to "saya",      // dia → saya (less common but check)
            "mereka" to "saya"    // mereka → saya (less common but check)
        )

        // Cek apakah ada pronoun swap detected
        val swappedPronoun = pronounSwaps[expectedPronoun]
        if (swappedPronoun != null && polishedLower.startsWith(swappedPronoun)) {
            // Ada swap! Revert
            Log.d(TAG, "🔁 Pronoun swap detected: '$expectedPronoun' jadi '$swappedPronoun' — reverting")
            val reversedPolished = polished.replaceFirst(
                swappedPronoun.replaceFirstChar { it.uppercaseChar() },
                expectedPronoun.replaceFirstChar { it.uppercaseChar() }
            )
            return reversedPolished
        }

        return polished
    }

    private fun buildRequestJson(sentence: String): String {
        return JSONObject().apply {
            put("model", MODEL_ID)
            put("max_tokens", 50)  // Lebih kecil untuk response lebih cepat
            put("temperature", 0.2)  // Sedikit lebih rendah untuk deterministic
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", sentence)
                })
            })
        }.toString()
    }

    private fun parseGroqResponse(body: String): String {
        return try {
            val json    = JSONObject(body)
            val choices = json.getJSONArray("choices")
            val msg     = choices.getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
            msg.trim()
                .removePrefix("\"").removeSuffix("\"")
                .trim()
        } catch (e: Exception) {
            Log.w(TAG, "Parse error: ${e.message}")
            ""
        }
    }

    private fun String.capitalizeFirst(): String =
        if (isBlank()) this
        else this[0].uppercaseChar() + substring(1)
}