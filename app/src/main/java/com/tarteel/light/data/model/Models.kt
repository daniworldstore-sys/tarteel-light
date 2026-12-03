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
