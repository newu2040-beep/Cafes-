package com.example

import android.app.Application
import androidx.room.Room
import com.example.data.CafeDatabase

class CafeApplication : Application() {
    lateinit var database: CafeDatabase

    override fun onCreate() {
        super.onCreate()
        database = Room.databaseBuilder(
            applicationContext,
            CafeDatabase::class.java, "cafe_database"
        ).fallbackToDestructiveMigration()
        .build()
    }
}
