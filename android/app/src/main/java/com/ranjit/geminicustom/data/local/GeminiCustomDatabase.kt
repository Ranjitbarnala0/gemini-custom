package com.ranjit.geminicustom.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ConversationEntity::class,
        ChatNodeEntity::class,
        ChatNodeFts::class,
        DraftEntity::class,
        OutboxEntity::class,
        VaultFileEntity::class,
        VaultFileFts::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class GeminiCustomDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun chatNodeDao(): ChatNodeDao
    abstract fun draftDao(): DraftDao
    abstract fun outboxDao(): OutboxDao
    abstract fun vaultMirrorDao(): VaultMirrorDao

    companion object {
        @Volatile
        private var INSTANCE: GeminiCustomDatabase? = null

        fun get(context: Context): GeminiCustomDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GeminiCustomDatabase::class.java,
                    "gemini_custom.db",
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
