package com.example.data

import kotlinx.coroutines.flow.Flow
import java.io.File

class SecretChatRepository(private val database: AppDatabase) {

    private val chatDao = database.chatDao()
    private val messageDao = database.messageDao()
    private val settingDao = database.settingDao()

    fun getChats(isDecoy: Boolean): Flow<List<SecretChat>> {
        return chatDao.getChats(isDecoy)
    }

    suspend fun getChatById(id: Int): SecretChat? {
        return chatDao.getChatById(id)
    }

    suspend fun getChatByAddress(address: String): SecretChat? {
        return chatDao.getChatByAddress(address)
    }

    suspend fun createChat(name: String, address: String = "", isDecoy: Boolean = false, delaySec: Int = 0): Int {
        val existing = if (address.isNotEmpty()) chatDao.getChatByAddress(address) else null
        if (existing != null) {
            // Update isDecoy state if needed
            if (existing.isDecoy != isDecoy) {
                val updated = existing.copy(isDecoy = isDecoy, selfDeleteDelaySec = delaySec)
                chatDao.insertChat(updated)
            }
            return existing.id
        }
        val chat = SecretChat(name = name, peerAddress = address, isDecoy = isDecoy, selfDeleteDelaySec = delaySec)
        return chatDao.insertChat(chat).toInt()
    }

    suspend fun insertChat(chat: SecretChat): Long {
        return chatDao.insertChat(chat)
    }

    suspend fun deleteChat(chat: SecretChat) {
        chatDao.deleteChat(chat)
    }

    fun getMessagesForChat(chatId: Int): Flow<List<SecretMessage>> {
        return messageDao.getMessagesForChat(chatId)
    }

    suspend fun insertMessage(
        chatId: Int,
        sender: String,
        plainText: String,
        selfDeleteDelaySec: Int = 0,
        filePath: String? = null,
        fileName: String? = null
    ): Int {
        val encryptedText = CryptoHelper.encrypt(plainText)
        val timestamp = System.currentTimeMillis()
        
        // Expiry timestamp logic
        val expiryTimestamp = if (selfDeleteDelaySec > 0) {
            timestamp + (selfDeleteDelaySec * 1000L)
        } else {
            0L
        }

        val msg = SecretMessage(
            chatId = chatId,
            sender = sender,
            encryptedText = encryptedText,
            rawTextHintForDebugging = if (plainText.length > 20) plainText.take(20) + "..." else plainText,
            timestamp = timestamp,
            filePath = filePath,
            fileName = fileName,
            selfDeleteDelaySec = selfDeleteDelaySec,
            expiryTimestamp = expiryTimestamp
        )
        return messageDao.insertMessage(msg).toInt()
    }

    suspend fun deleteMessage(message: SecretMessage) {
        // If file exists, delete it first to save storage
        message.filePath?.let { path ->
            try {
                val file = File(path)
                if (file.exists()) {
                    file.delete()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        messageDao.deleteMessage(message)
    }

    suspend fun deleteMessageById(id: Int) {
        messageDao.deleteMessageById(id)
    }

    // Deletes expired self-destruction messages
    suspend fun pruneExpiredMessages(): List<SecretMessage> {
        val now = System.currentTimeMillis()
        val expired = messageDao.getExpiredMessages(now)
        
        // Remove linked local decrypted files
        expired.forEach { msg ->
            msg.filePath?.let { path ->
                try {
                    val file = File(path)
                    if (file.exists()) file.delete()
                } catch (e: Exception) {}
            }
            messageDao.deleteMessage(msg)
        }
        return expired
    }

    suspend fun getSetting(key: String, defaultValue: String): String {
        return settingDao.getSetting(key)?.value ?: defaultValue
    }

    suspend fun saveSetting(key: String, value: String) {
        settingDao.insertSetting(SystemSetting(key, value))
    }
}
