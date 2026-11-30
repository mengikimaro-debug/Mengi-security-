package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ScanLogEntity::class,
        AppRuleEntity::class,
        BlockedDomainEntity::class,
        DownloadTaskEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class NgaoDatabase : RoomDatabase() {
    abstract fun scanLogDao(): ScanLogDao
    abstract fun appRuleDao(): AppRuleDao
    abstract fun blockedDomainDao(): BlockedDomainDao
    abstract fun downloadTaskDao(): DownloadTaskDao

    companion object {
        @Volatile
        private var INSTANCE: NgaoDatabase? = null

        fun getInstance(context: Context): NgaoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NgaoDatabase::class.java,
                    "ngaoguard_local.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
