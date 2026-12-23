package com.example.booknookv2

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [User::class, Book::class, Bookcase::class, Loan::class, LookupCacheEntry::class],
    version = 3,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun bookDao(): BookDao
    abstract fun bookcaseDao(): BookcaseDao
    abstract fun loanDao(): LoanDao
    abstract fun lookupCacheDao(): LookupCacheDao

    companion object {
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                SchemaMigrations.MIGRATION_2_3_SQL.forEach { db.execSQL(it) }
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "book_nook_db"
                )
                    .addMigrations(MIGRATION_2_3)
                    // Real migrations from version 2 on. Version 1 predates the current schema and
                    // has no migration, so only a version-1 database is rebuilt from scratch.
                    .fallbackToDestructiveMigrationFrom(true, 1)
                    .fallbackToDestructiveMigrationOnDowngrade(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
