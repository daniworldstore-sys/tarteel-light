package com.tarteel.light.data.model

/** Metadata for one surah — from `assets/surahs.json` (tiny, loaded at startup). */
data class SurahInfo(
    val number: Int,
    val name: String,          // Arabic name without tashkeel, e.g. "الفاتحة"
    val englishName: String,
    val revelationType: String, // "Meccan" | "Medinan"
    val ayahCount: Int,
    val startPage: Int
) {
    val typeArabic: String get() = if (revelationType == "Meccan") "مكية" else "مدنية"
}

data class Ayah(val surah: Int, val number: Int, val text: String)

/** One word of the expected ayah text, after comparing with what was heard. */
enum class WordStatus { CORRECT, WRONG, MISSING, EXTRA }

data class WordResult(val word: String, val status: WordStatus)

data class RecitationResult(
    val surah: Int,
    val ayah: Int,
    val heardText: String,
    val words: List<WordResult>,
    val correctCount: Int,
    val wrongCount: Int,
    val missingCount: Int
) {
    val total: Int get() = words.size
    val accuracy: Int get() = if (total == 0) 0 else (correctCount * 100 / total)
    val needsRetry: Boolean get() = wrongCount + missingCount > 0
}

/**
 * Single source of truth for what the recitation screen is doing.
 * Listening and playback are mutually exclusive by construction:
 * the ViewModel never enters LISTENING while PLAYING and vice versa.
 */
enum class AudioState {
    IDLE,       // لا يستمع ولا يشغّل
    LISTENING,  // يستمع لصوت المستخدم
    PLAYING,    // يشغّل التلاوة الصحيحة (streaming)
    CHECKING    // يقارن ما سُمع بنص الآية
}

data class Reciter(val id: String, val name: String, val edition: String)

val RECITERS = listOf(
    Reciter("alafasy", "مشاري راشد العفاسي", "ar.alafasy"),
    Reciter("husary", "محمود خليل الحصري", "ar.husary"),
    Reciter("minshawi", "محمد صديق المنشاوي", "ar.minshawi"),
    Reciter("abdulbasit", "عبد الباسط عبد الصمد", "ar.abdulbasitmurattal"),
    Reciter("maher", "ماهر المعيقلي", "ar.mahermuaiqly")
)
