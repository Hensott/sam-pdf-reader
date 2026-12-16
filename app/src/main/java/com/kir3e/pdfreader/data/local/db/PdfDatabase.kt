package com.kir3e.pdfreader.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [PdfBookEntity::class, FolderEntity::class],
    version = 2,
    exportSchema = true
)
abstract class PdfDatabase : RoomDatabase() {

    abstract fun pdfBookDao(): PdfBookDao
    abstract fun folderDao(): FolderDao

    companion object {
        private const val DATABASE_NAME = "pdf_reader.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `folders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pdf_books_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `file_path` TEXT NOT NULL,
                        `thumbnail_path` TEXT,
                        `total_pages` INTEGER NOT NULL,
                        `current_page_index` INTEGER NOT NULL,
                        `scroll_offset` INTEGER NOT NULL,
                        `reading_mode` TEXT NOT NULL,
                        `last_opened_at` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `folder_id` INTEGER,
                        FOREIGN KEY(`folder_id`) REFERENCES `folders`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `pdf_books_new` (
                        `id`, `title`, `file_path`, `thumbnail_path`, `total_pages`,
                        `current_page_index`, `scroll_offset`, `reading_mode`,
                        `last_opened_at`, `created_at`, `folder_id`
                    )
                    SELECT
                        `id`, `title`, `file_path`, `thumbnail_path`, `total_pages`,
                        `current_page_index`, `scroll_offset`, `reading_mode`,
                        `last_opened_at`, `created_at`, NULL
                    FROM `pdf_books`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `pdf_books`")
                db.execSQL("ALTER TABLE `pdf_books_new` RENAME TO `pdf_books`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pdf_books_folder_id` ON `pdf_books` (`folder_id`)")
            }
        }

        @Volatile
        private var instance: PdfDatabase? = null

        fun getInstance(context: Context): PdfDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PdfDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
