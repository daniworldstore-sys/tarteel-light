package com.tarteel.light.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tarteel.light.TarteelApp
import com.tarteel.light.data.local.Bookmark
import com.tarteel.light.data.local.DailyStat
import com.tarteel.light.data.local.SettingsStore
import com.tarteel.light.data.local.SurahProgress
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun todayString(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

class MainViewModel(private val app: TarteelApp) : ViewModel() {

    val settings: StateFlow<SettingsStore.Settings> =
        app.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, SettingsStore.Settings())

    val progress: StateFlow<List<SurahProgress>> =
        app.db.progressDao().allProgress()
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val bookmarks: StateFlow<List<Bookmark>> =
        app.db.progressDao().allBookmarks()
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val dailyStats: StateFlow<List<DailyStat>> =
        app.db.progressDao().recentDailyStats()
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Consecutive days with at least one reviewed/recited ayah, ending today/yesterday. */
    fun streakDays(): Int {
        val dates = dailyStats.value.filter { it.ayahsReviewed + it.ayahsRecited > 0 }
            .map { it.date }.toSet()
        if (dates.isEmpty()) return 0
        var streak = 0
        var cal = java.util.Calendar.getInstance()
        if (todayString() !in dates) cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        while (fmt.format(cal.time) in dates) {
            streak++
            cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }

    fun setFontSize(sp: Float) = viewModelScope.launch { app.settings.setFontSize(sp) }
    fun setDarkMode(mode: Int) = viewModelScope.launch { app.settings.setDarkMode(mode) }
    fun setDailyGoal(n: Int) = viewModelScope.launch { app.settings.setDailyGoal(n) }
    fun saveLastPosition(surah: Int, ayah: Int) =
        viewModelScope.launch { app.settings.saveLastPosition(surah, ayah) }

    fun toggleBookmark(surah: Int, ayah: Int, bookmarked: Boolean) = viewModelScope.launch {
        if (bookmarked) app.db.progressDao().removeBookmark(surah, ayah)
        else app.db.progressDao().addBookmark(Bookmark(surahNumber = surah, ayahNumber = ayah))
    }

    fun markSurahMemorized(surah: Int, memorized: Boolean) = viewModelScope.launch {
        val old = app.db.progressDao().progressFor(surah)
        app.db.progressDao().upsertProgress(
            (old ?: SurahProgress(surah)).copy(
                memorized = memorized, lastReviewedEpochMs = System.currentTimeMillis()
            )
        )
    }

    /** Called when the user finishes reviewing / reciting ayahs. */
    fun recordDay(ayahsReviewed: Int, ayahsRecited: Int = 0, errors: Int = 0) =
        viewModelScope.launch {
            val dao = app.db.progressDao()
            val old = dao.dailyFor(todayString()) ?: DailyStat(todayString())
            dao.upsertDaily(
                old.copy(
                    ayahsReviewed = old.ayahsReviewed + ayahsReviewed,
                    ayahsRecited = old.ayahsRecited + ayahsRecited,
                    errors = old.errors + errors
                )
            )
        }

    class Factory(private val app: TarteelApp) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(app) as T
    }
}
