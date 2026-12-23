package com.example.booknookv2

/**
 * SQL for each Room migration, kept apart from the Android Migration objects so a plain JVM
 * test can run it against SQLite (see SchemaMigrationsTest).
 */
object SchemaMigrations {

    /** Version 2 -> 3: foreign-key indexes, Book.dataSource, and the lookup cache table. */
    val MIGRATION_2_3_SQL = listOf(
        "CREATE INDEX IF NOT EXISTS `index_books_ownerId` ON `books` (`ownerId`)",
        "CREATE INDEX IF NOT EXISTS `index_books_bookcaseId` ON `books` (`bookcaseId`)",
        "CREATE INDEX IF NOT EXISTS `index_bookcases_ownerId` ON `bookcases` (`ownerId`)",
        "CREATE INDEX IF NOT EXISTS `index_Loans_bookId` ON `Loans` (`bookId`)",
        "ALTER TABLE `books` ADD COLUMN `dataSource` TEXT",
        "CREATE TABLE IF NOT EXISTS `lookup_cache` (`isbn` TEXT NOT NULL, `json` TEXT NOT NULL, `fetchedAt` INTEGER NOT NULL, PRIMARY KEY(`isbn`))"
    )
}
