package com.example.booknookv2

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.sql.Connection
import java.sql.DriverManager

/**
 * Runs MIGRATION_2_3's SQL on a version-2 database built with the same CREATE statements Room
 * generates for the version-2 entities, then checks the result matches a fresh version-3 schema
 * and that existing users, books and loans survive.
 *
 * Plain JDBC SQLite, so it runs without an emulator. Room's own MigrationTestHelper check
 * (androidTest) can be added once app/schemas/ holds the exported 3.json.
 */
class SchemaMigrationsTest {
    private lateinit var db: Connection

    @Before fun open() {
        db = DriverManager.getConnection("jdbc:sqlite::memory:")
        db.createStatement().execute("PRAGMA foreign_keys = ON")
    }

    @After fun close() = db.close()

    private fun exec(sql: String) { db.createStatement().use { it.execute(sql) } }

    private fun strings(sql: String, column: String): List<String> = db.createStatement().use { st ->
        st.executeQuery(sql).use { rs -> buildList { while (rs.next()) add(rs.getString(column)) } }
    }

    private fun schema(): Map<String, List<String>> {
        val tables = strings("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name", "name")
        return tables.associateWith { t ->
            strings("PRAGMA table_info(`$t`)", "name").sorted() +
                strings("PRAGMA index_list(`$t`)", "name").filterNot { it.startsWith("sqlite_autoindex") }.sorted().map { "index:$it" }
        }
    }

    @Test fun migration2to3KeepsDataAndMatchesFreshSchema() {
        V2_SCHEMA.forEach(::exec)
        exec("INSERT INTO users (id, username, email, passwordHash) VALUES (1, 'reader', 'r@example.com', '12345')")
        exec("INSERT INTO bookcases (id, ownerId, shelfName) VALUES (1, 1, 'Office')")
        exec("INSERT INTO books (id, ownerId, bookcaseId, title, author, isLoaned, status) VALUES (1, 1, 1, 'Dune', 'Frank Herbert', 1, 'Owned')")
        exec("INSERT INTO Loans (loanId, bookId, borrowerName, loanDate, isReturned) VALUES (1, 1, 'Sam', 0, 0)")

        SchemaMigrations.MIGRATION_2_3_SQL.forEach(::exec)
        val migrated = schema()

        db.close(); open()
        V3_SCHEMA.forEach(::exec)
        assertEquals(schema(), migrated)

        // Data survived on the migrated database.
        db.close(); open()
        V2_SCHEMA.forEach(::exec)
        exec("INSERT INTO users (id, username, email, passwordHash) VALUES (1, 'reader', 'r@example.com', '12345')")
        exec("INSERT INTO books (id, ownerId, bookcaseId, title, author, isLoaned, status) VALUES (1, 1, NULL, 'Dune', 'Frank Herbert', 0, 'Owned')")
        exec("INSERT INTO Loans (loanId, bookId, borrowerName, loanDate, isReturned) VALUES (1, 1, 'Sam', 0, 0)")
        SchemaMigrations.MIGRATION_2_3_SQL.forEach(::exec)
        assertEquals(listOf("Dune"), strings("SELECT title FROM books", "title"))
        assertEquals(listOf("Sam"), strings("SELECT borrowerName FROM Loans", "borrowerName"))
        assertEquals(listOf("1"), strings("SELECT COUNT(*) AS n FROM books WHERE dataSource IS NULL", "n"))
    }

    @Test fun updateInPlaceKeepsLoansButReplaceDeletesThem() {
        V3_SCHEMA.forEach(::exec)
        exec("INSERT INTO users (id, username, email, passwordHash) VALUES (1, 'reader', 'r@example.com', 'x')")
        exec("INSERT INTO books (id, ownerId, title, author, isLoaned) VALUES (1, 1, 'Dune', 'Frank Herbert', 1)")
        exec("INSERT INTO Loans (bookId, borrowerName, loanDate, isReturned) VALUES (1, 'Sam', 0, 0)")

        // What @Upsert does for an existing row: an UPDATE. The loan stays.
        exec("UPDATE books SET title = 'Dune (Deluxe)' WHERE id = 1")
        assertEquals(listOf("Sam"), strings("SELECT borrowerName FROM Loans", "borrowerName"))

        // What the old OnConflictStrategy.REPLACE did: delete then insert, which cascaded to Loans.
        exec("INSERT OR REPLACE INTO books (id, ownerId, title, author, isLoaned) VALUES (1, 1, 'Dune', 'Frank Herbert', 1)")
        assertEquals(emptyList<String>(), strings("SELECT borrowerName FROM Loans", "borrowerName"))
    }

    companion object {
        // Room's CREATE statements for the version-2 entities (as in commit 0ce18c6).
        val V2_SCHEMA = listOf(
            "CREATE TABLE IF NOT EXISTS `users` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `username` TEXT NOT NULL, `email` TEXT NOT NULL, `passwordHash` TEXT NOT NULL, `displayName` TEXT, `profileImagePath` TEXT)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_users_username` ON `users` (`username`)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_users_email` ON `users` (`email`)",
            "CREATE TABLE IF NOT EXISTS `books` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerId` INTEGER NOT NULL, `bookcaseId` INTEGER, `title` TEXT NOT NULL, `author` TEXT NOT NULL, `publisher` TEXT, `publishedYear` INTEGER, `pageCount` INTEGER, `tagsGenre` TEXT, `isbn` TEXT, `summary` TEXT, `isLoaned` INTEGER NOT NULL, `status` TEXT, `coverImagePath` TEXT, `imageUrl` TEXT, `myNotes` TEXT, FOREIGN KEY(`ownerId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`bookcaseId`) REFERENCES `bookcases`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            "CREATE TABLE IF NOT EXISTS `bookcases` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerId` INTEGER NOT NULL, `shelfName` TEXT NOT NULL, `shelfDescription` TEXT, FOREIGN KEY(`ownerId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE TABLE IF NOT EXISTS `Loans` (`loanId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `bookId` INTEGER NOT NULL, `borrowerName` TEXT NOT NULL, `loanDate` INTEGER NOT NULL, `dueDate` INTEGER, `isReturned` INTEGER NOT NULL, FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )

        // Room's CREATE statements for the version-3 entities in this branch.
        val V3_SCHEMA = listOf(
            "CREATE TABLE IF NOT EXISTS `users` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `username` TEXT NOT NULL, `email` TEXT NOT NULL, `passwordHash` TEXT NOT NULL, `displayName` TEXT, `profileImagePath` TEXT)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_users_username` ON `users` (`username`)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_users_email` ON `users` (`email`)",
            "CREATE TABLE IF NOT EXISTS `books` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerId` INTEGER NOT NULL, `bookcaseId` INTEGER, `title` TEXT NOT NULL, `author` TEXT NOT NULL, `publisher` TEXT, `publishedYear` INTEGER, `pageCount` INTEGER, `tagsGenre` TEXT, `isbn` TEXT, `summary` TEXT, `isLoaned` INTEGER NOT NULL, `status` TEXT, `coverImagePath` TEXT, `imageUrl` TEXT, `myNotes` TEXT, `dataSource` TEXT, FOREIGN KEY(`ownerId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`bookcaseId`) REFERENCES `bookcases`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            "CREATE INDEX IF NOT EXISTS `index_books_ownerId` ON `books` (`ownerId`)",
            "CREATE INDEX IF NOT EXISTS `index_books_bookcaseId` ON `books` (`bookcaseId`)",
            "CREATE TABLE IF NOT EXISTS `bookcases` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerId` INTEGER NOT NULL, `shelfName` TEXT NOT NULL, `shelfDescription` TEXT, FOREIGN KEY(`ownerId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_bookcases_ownerId` ON `bookcases` (`ownerId`)",
            "CREATE TABLE IF NOT EXISTS `Loans` (`loanId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `bookId` INTEGER NOT NULL, `borrowerName` TEXT NOT NULL, `loanDate` INTEGER NOT NULL, `dueDate` INTEGER, `isReturned` INTEGER NOT NULL, FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_Loans_bookId` ON `Loans` (`bookId`)",
            "CREATE TABLE IF NOT EXISTS `lookup_cache` (`isbn` TEXT NOT NULL, `json` TEXT NOT NULL, `fetchedAt` INTEGER NOT NULL, PRIMARY KEY(`isbn`))"
        )
    }
}
