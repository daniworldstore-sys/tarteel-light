package com.tarteel.light

import android.app.Application
import androidx.room.Room
import com.tarteel.light.data.QuranRepository
import com.tarteel.light.data.local.AppDatabase
import com.tarteel.light.data.local.SettingsStore

class TarteelApp : Application() {
    lateinit var repo: QuranRepository
        private set
    lateinit var db: AppDatabase
        private set
    lateinit var settings: SettingsStore
        private set

    override fun onCreate() {
        super.onCreate()
        repo = QuranRepository(this)
        db = Room.databaseBuilder(this, AppDatabase::class.java, "tarteel.db").build()
        settings = SettingsStore(this)
    }
}
