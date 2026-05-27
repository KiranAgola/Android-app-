package com.example.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM chats WHERE isDecoy = :isDecoy ORDER BY id DESC")
    fun getChats(isDecoy: Boolean): Flow<List<SecretChat>>

    @Query("SELECT * FROM chats WHERE id = :id LIMIT 1")
    suspend fun getChatById(id: Int): SecretChat?

    @Query("SELECT * FROM chats WHERE peerAddress = :address LIMIT 1")
    suspend fun getChatByAddress(address: String): SecretChat?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChat(chat: SecretChat): Long

    @Delete
    suspend fun deleteChat(chat: SecretChat)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY timestamp ASC")
    fun getMessagesForChat(chatId: Int): Flow<List<SecretMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: SecretMessage): Long

    @Delete
    suspend fun deleteMessage(message: SecretMessage)

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteMessageById(id: Int)

    @Query("DELETE FROM messages WHERE expiryTimestamp > 0 AND expiryTimestamp <= :currentTime")
    suspend fun deleteExpiredMessages(currentTime: Long): Int

    @Query("SELECT * FROM messages WHERE expiryTimestamp > 0 AND expiryTimestamp <= :currentTime")
    suspend fun getExpiredMessages(currentTime: Long): List<SecretMessage>
}

@Dao
interface SettingDao {
    @Query("SELECT * FROM settings WHERE `key` = :key LIMIT 1")
    suspend fun getSetting(key: String): SystemSetting?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSetting(setting: SystemSetting)
}

@Database(entities = [SecretChat::class, SecretMessage::class, SystemSetting::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun messageDao(): MessageDao
    abstract fun settingDao(): SettingDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "secret_vault_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
