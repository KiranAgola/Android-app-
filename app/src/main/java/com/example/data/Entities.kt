package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chats")
data class SecretChat(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val peerAddress: String = "", // Bluetooth hardware address or "local"
    val isDecoy: Boolean = false, // True if this chat is under the decoy vault
    val selfDeleteDelaySec: Int = 0 // 0 means disabled, e.g., 5, 10, 30, 60, 300
)

@Entity(tableName = "messages")
data class SecretMessage(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val chatId: Int,
    val sender: String, // "Me" or peer name
    val encryptedText: String, // Encypted payload
    val rawTextHintForDebugging: String = "", // Used only if AES isn't fully set up, but we'll do real encryption!
    val timestamp: Long = System.currentTimeMillis(),
    val filePath: String? = null, // Local Uri/path for shared files
    val fileName: String? = null,
    val selfDeleteDelaySec: Int = 0,
    val expiryTimestamp: Long = 0L, // timestamp + (delay * 1000). 0L means never expires
    val hasExpired: Boolean = false
)

@Entity(tableName = "settings")
data class SystemSetting(
    @PrimaryKey val key: String,
    val value: String
)
