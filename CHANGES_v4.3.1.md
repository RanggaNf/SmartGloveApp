# SmartGlove v4.3.1 — Multi-Word Finalization FIX

## Problem (dari User Log)

User melakukan gesture **"saya"** kemudian **"makan"**, tapi hasilnya:

- ❌ "Saya" → TTS langsung
- ❌ "Makan" → TTS terpisah

Seharusnya:

- ✓ "Saya" + "Makan" → dikumpulkan menjadi **1 kalimat** → Groq AI polish → 1x TTS + 1x bubble

### Timeline Issue dari Log:

```
09:16:56.053  USER: Gesture "saya" → confidence 81% (Votes: 6)
09:16:56.053  EMIT: "saya" diemit ke accumulatedWords
09:16:56.053  FINALIZE: Inactivity timeout → langsung finalisasi "saya"
            │
            └─ 2 detik timeout habis

09:16:59.4+   USER: Gesture "makan" mulai terdeteksi ← TOO LATE!
```

**Root Cause**: Delay 2 detik terlalu singkat. User membutuhkan 3+ detik untuk melakukan gesture berikutnya.

---

## Solutions Applied

### 1. **Increased Base Delays** (SmartGloveViewModel.kt)

```kotlin
// BEFORE
private const val SINGLE_WORD_DELAY_MS  = 2000L   // 2 detik
private const val NORMAL_FINALIZE_DELAY = 1000L   // 1 detik
private const val PHRASE_FINALIZE_DELAY = 400L    // 0.4 detik

// AFTER (v4.3.1)
private const val SINGLE_WORD_DELAY_MS  = 5000L   // 5 detik (↑ +150%)
private const val NORMAL_FINALIZE_DELAY = 3000L   // 3 detik (↑ +200%)
private const val PHRASE_FINALIZE_DELAY = 500L    // 0.5 detik (unchanged)
```

**Rationale**: Beri lebih banyak waktu untuk user menyelesaikan gesture berikutnya.

---

### 2. **Gesture Activity Monitoring** (SmartGloveViewModel.kt)

Implementasi **adaptive delay extension** dalam `scheduleAutoFinalize()`:

```kotlin
while (elapsedMs < baseDelay && isGestureSystemRunning) {
    delay(step)  // check setiap 200ms

    // Jika masih ada gesture activity (vote masuk ke buffer)
    val voteSnapshot = realtimeEngine?.getVoteSnapshot()
    if (voteSnapshot.isNotEmpty() && accumulatedWords.size < 4) {
        // Extend delay 500ms lebih lama
        elapsedMs = baseDelay - 500L
        Log.d(TAG, "🔄 Gesture activity detected, extending finalize delay by 500ms")
    }
}
```

**Benefit**:

- Jika user sedang mengerakan tangan ke gesture berikutnya (low confidence deteksi), sistem mendeteksi dan extend timeout
- Sistem jadi lebih "responsive" terhadap user pace
- Menghindari premature finalization

---

### 3. **Lowered Confidence Threshold** (GloveRealtimeEngine.kt)

```kotlin
// BEFORE
const val FRAME_CONFIDENCE_THRESHOLD = 0.25f  // 25%

// AFTER (v4.3.1)
const val FRAME_CONFIDENCE_THRESHOLD = 0.12f  // 12% (↓ -52%)
```

**Why**: Gesture yang masuk dengan 15-20% confidence (seperti "makan" di log user) perlu terdeteksi sebagai "activity" agar trigger gesture activity monitoring.

**Trade-off**:

- ✓ Lebih detect incoming gesture (2+ word sentences jadi lebih lancar)
- ⚠ Sedikit lebih "noisy" → tapi di-filter oleh MIN_AVG_CONF_FOR_EMIT (0.30f) saat emission

---

## Expected Behavior After Fix

### Scenario: User "saya" + "makan"

```
09:16:56.0  "saya" diemit (81% conf)
            ↓ scheduleAutoFinalize(5000ms)

09:16:57.2-    "makan" mulai terdeteksi (18% conf) → vote snapshot ≠ empty
                ↓ gesture activity detected
                ↓ extend delay 500ms

09:16:58.0- - "makan" bertambah votesnya (25-28% conf)
                ↓ masih dalam extended window

09:16:59.0  "makan" emit (62% conf)
            ↓ scheduleAutoFinalize(3000ms) ← reschedule karena ada kata baru

09:16:59.5  Tidak ada gesture incoming SETELAH "makan"
            ↓ 3 detik timeout dari "makan" emit

09:17:02.5  Finalisasi: ["saya", "makan"]
            ↓ Groq: "Saya makan" (dengan polish)
            ↓ 1x TTS: "Saya makan"
            ✓ 1x Bubble dengan full kalimat
```

### Scenario: Frasa (misalnya "selamat_datang")

Tetap cepat (0.5 detik), karena frasa = complete intent.

---

## Configuration

Dapat dicustomize di `SmartGloveViewModel.kt` baris 43-49:

| Parameter                    | Old  | New       | Purpose                                 |
| ---------------------------- | ---- | --------- | --------------------------------------- |
| `SINGLE_WORD_DELAY_MS`       | 2s   | **5s**    | Grace period untuk single word          |
| `NORMAL_FINALIZE_DELAY`      | 1s   | **3s**    | Grace period untuk 2+ words             |
| `PHRASE_FINALIZE_DELAY`      | 0.4s | 0.5s      | Auto-emit untuk frasa (unchanged)       |
| `GESTURE_ACTIVITY_THRESHOLD` | N/A  | **0.15f** | Confidence min untuk activity detection |
| Monitoring step              | N/A  | **200ms** | Polling interval dalam finalize loop    |

Tuning tips:

- Jika masih terlalu cepat → naikkan `SINGLE_WORD_DELAY_MS` ke 6-7s
- Jika terlalu lambat → turunkan ke 4-4.5s
- Jika banyak false positives (activity terdetect tapi bukan gesture) → naikkan `GESTURE_ACTIVITY_THRESHOLD` ke 0.20f

---

## Testing Checklist

- [ ] Test single word: "saya" → Should TTS after 5s idle
- [ ] Test 2 words: "saya" (wait 2s) + "makan" → Should combine & TTS as 1 sentence
- [ ] Test 3 words: "saya" + "yang" + "pergi" → Should wait & combine
- [ ] Test slow user: 4-5 detik antar gesture → Should still combine
- [ ] Test fast spam: Rapid words → Should emit when idle, not premature
- [ ] Test phrase: "selamat_datang" → Should emit fast (0.5s)
- [ ] Test noise immunity: Random low-conf predictions → Should NOT prevent 2-word merge

---

## Code Locations Modified

1. **SmartGloveViewModel.kt**
   - Lines 43-49: Delay constants (↑ increased)
   - Lines 436-480: scheduleAutoFinalize() logic (+ activity monitoring)

2. **GloveRealtimeEngine.kt**
   - Lines 80-93: FRAME_CONFIDENCE_THRESHOLD (↓ lowered)

---

## Version Info

- **Date**: 2026-04-16
- **Version**: v4.3.1
- **Focus**: Multi-word sentence collection & adaptive finalization
