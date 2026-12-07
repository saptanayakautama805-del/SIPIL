package com.example.data.local

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProjectEntity::class,
        CalculationEntity::class,
        MaterialEntity::class,
        TransactionEntity::class,
        FloorDesignEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao

    companion object {
        private const val TAG = "AppDatabase"
        private const val DB_NAME = "sipilnusa_offline.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): AppDatabase =
            Room.databaseBuilder(
                appContext,
                AppDatabase::class.java,
                DB_NAME
            )
                .fallbackToDestructiveMigration(true)
                .fallbackToDestructiveMigrationOnDowngrade(true)
                .build()

        fun verifyOrResetIfCorrupt(context: Context): Boolean {
            val appContext = context.applicationContext
            return try {
                val db = getInstance(appContext)
                db.openHelper.writableDatabase.use { sqlDb ->
                    sqlDb.isOpen
                }
                true
            } catch (t: Throwable) {
                Log.w(TAG, "Resetting incompatible or corrupt local DB after update", t)
                synchronized(this) {
                    runCatching { INSTANCE?.close() }
                    INSTANCE = null
                    runCatching { appContext.deleteDatabase(DB_NAME) }
                    val dbFile = appContext.getDatabasePath(DB_NAME)
                    runCatching { dbFile.delete() }
                    runCatching { java.io.File("${dbFile.absolutePath}-wal").delete() }
                    runCatching { java.io.File("${dbFile.absolutePath}-shm").delete() }
                    INSTANCE = buildDatabase(appContext)
                }
                false
            }
        }
    }
}
