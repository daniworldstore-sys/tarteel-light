package com.tarteel.light.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "surah_progress")
data class SurahProgress(
    @PrimaryKey val surahNumber: Int,
    val memorized: Boolean = false,
    val reviewedAyahs: Int = 0,
    val lastReviewedEpochMs: Long = 0L
)

@Entity(tableName = "bookmarks")
data class Bookmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val surahNumber: Int,
    val ayahNumber: Int,
    val createdEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_stats")
data class DailyStat(
    @PrimaryKey val date: String, // yyyy-MM-dd
    val ayahsReviewed: Int = 0,
    val ayahsRecited: Int = 0,
    val errors: Int = 0
)

@Dao
interface ProgressDao {
    @Query("SELECT * FROM surah_progress")
    fun allProgress(): Flow<List<SurahProgress>>

    @Query("SELECT * FROM surah_progress WHERE surahNumber = :surah")
    suspend fun progressFor(surah: Int): SurahProgress?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(p: SurahProgress)

    @Query("SELECT * FROM bookmarks ORDER BY createdEpochMs DESC")
    fun allBookmarks(): Flow<List<Bookmark>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addBookmark(b: Bookmark): Long

    @Query("DELETE FROM bookmarks WHERE surahNumber = :surah AND ayahNumber = :ayah")
    suspend fun removeBookmark(surah: Int, ayah: Int)

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE surahNumber = :surah AND ayahNumber = :ayah)")
    fun isBookmarked(surah: Int, ayah: Int): Flow<Boolean>

    @Query("SELECT * FROM daily_stats ORDER BY date DESC LIMIT 60")
    fun recentDailyStats(): Flow<List<DailyStat>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDaily(d: DailyStat)

    @Query("SELECT * FROM daily_stats WHERE date = :date")
    suspend fun dailyFor(date: String): DailyStat?
}

@Database(
    entities = [SurahProgress::class, Bookmark::class, DailyStat::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun progressDao(): ProgressDao
}
