package com.tarteel.light.data

import android.content.Context
import com.tarteel.light.data.model.Ayah
import com.tarteel.light.data.model.SurahInfo
import org.json.JSONArray
import org.json.JSONObject

/**
 * Quran text source (verified at build time — see assets/SOURCE.md):
 *  - Text (Uthmani, Hafs): fawazahmed0/quran-api, edition `ara-quranuthmanihaf`
 *  - Metadata (names / Meccan-Medinan / start page): AlQuran Cloud `quran-uthmani`
 *  Both sources were checked: 114 surahs, 6236 ayahs in total.
 *  No Quranic text is invented anywhere in this app.
 *
 * Loading is lazy: `surahs.json` (metadata only, ~14 KB) is loaded once.
 * Ayah text lives in one small file per surah (`assets/quran/surah_001.json` …)
 * and is read only when that surah is opened, then cached in memory.
 */
class QuranRepository(private val context: Context) {

    private val surahs: List<SurahInfo> by lazy { loadSurahList() }
    private val ayahCache = LinkedHashMap<Int, List<Ayah>>(8, 0.75f, true)

    fun allSurahs(): List<SurahInfo> = surahs

    fun surah(number: Int): SurahInfo? = surahs.firstOrNull { it.number == number }

    /** Global ayah number (1..6236) — used to build streaming-audio URLs. */
    fun globalAyahNumber(surah: Int, ayah: Int): Int {
        var total = 0
        for (s in surahs) {
            if (s.number < surah) total += s.ayahCount else break
        }
        return total + ayah
    }

    /** Reads one surah's file on demand; subsequent opens use the in-memory cache. */
    fun ayahs(surahNumber: Int): List<Ayah> {
        synchronized(ayahCache) {
            ayahCache[surahNumber]?.let { return it }
            if (ayahCache.size > 8) ayahCache.remove(ayahCache.keys.first())
        }
        // NOTE: do NOT use "%03d".format(...) here — on an Arabic-locale phone it
        // formats digits as Arabic-Indic (٠٠١) and the asset file is not found,
        // which crashed the app on every surah tap. padStart is locale-safe.
        val fileName = "quran/surah_" + surahNumber.toString().padStart(3, '0') + ".json"
        val json = context.assets.open(fileName)
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val arr = JSONObject(json).getJSONArray("ayahs")
        val list = List(arr.length()) { i -> Ayah(surahNumber, i + 1, arr.getString(i)) }
        synchronized(ayahCache) { ayahCache[surahNumber] = list }
        return list
    }

    fun ayah(surahNumber: Int, ayahNumber: Int): Ayah? =
        ayahs(surahNumber).firstOrNull { it.number == ayahNumber }

    private fun loadSurahList(): List<SurahInfo> {
        val json = context.assets.open("surahs.json")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val arr = JSONObject(json).getJSONArray("surahs")
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            SurahInfo(
                number = o.getInt("number"),
                name = o.getString("name"),
                englishName = o.getString("englishName"),
                revelationType = o.getString("revelationType"),
                ayahCount = o.getInt("ayahCount"),
                startPage = o.getInt("startPage")
            )
        }
    }

    /** Simple search over surah names and ayah text (loads a surah only if searched). */
    fun search(query: String): List<Ayah> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val out = ArrayList<Ayah>()
        // Surah-name match: return that surah's first ayahs as entry points.
        for (s in surahs) {
            if (s.name.contains(q) || s.englishName.contains(q, ignoreCase = true)) {
                out += ayahs(s.number).take(3)
            }
        }
        // Text match in short surahs first (cheap); long surahs are scanned lazily too.
        for (s in surahs) {
            if (out.size >= 50) break
            out += ayahs(s.number).filter { it.text.contains(q) }.take(5)
        }
        return out.distinctBy { it.surah to it.number }.take(50)
    }
}
