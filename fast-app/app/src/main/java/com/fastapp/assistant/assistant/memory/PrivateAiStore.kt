package com.fastapp.assistant.assistant.memory

import android.content.Context
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AiConversation(
    val id: String,
    val title: String,
    val updatedAt: Long
)

data class AiMessage(
    val id: String,
    val conversationId: String,
    val role: String,
    val text: String,
    val createdAt: Long
)

data class AiMemory(
    val id: String,
    val content: String,
    val source: String,
    val updatedAt: Long
)

class PrivateAiStore(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE conversations (
                id TEXT PRIMARY KEY NOT NULL,
                encrypted_title TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE messages (
                id TEXT PRIMARY KEY NOT NULL,
                conversation_id TEXT NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
                role TEXT NOT NULL CHECK(role IN ('user', 'assistant')),
                encrypted_text TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX messages_by_conversation ON messages(conversation_id, created_at)")
        db.execSQL(
            """
            CREATE TABLE memories (
                id TEXT PRIMARY KEY NOT NULL,
                encrypted_content TEXT NOT NULL,
                source TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            db.setSecureDelete(true)
        } else {
            db.execSQL("PRAGMA secure_delete=ON")
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 1) onCreate(db)
    }

    suspend fun createConversation(title: String = "New conversation"): String = withContext(Dispatchers.IO) {
        require(title.isNotBlank()) { "Conversation title cannot be blank." }
        val id = UUID.randomUUID().toString()
        writableDatabase.execSQL(
            "INSERT INTO conversations (id, encrypted_title, updated_at) VALUES (?, ?, ?)",
            arrayOf(id, encrypt(title.trim()), System.currentTimeMillis())
        )
        id
    }

    suspend fun conversations(): List<AiConversation> = withContext(Dispatchers.IO) {
        val result = mutableListOf<AiConversation>()
        readableDatabase.rawQuery(
            "SELECT id, encrypted_title, updated_at FROM conversations ORDER BY updated_at DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += AiConversation(
                    id = cursor.getString(0),
                    title = decrypt(cursor.getString(1)),
                    updatedAt = cursor.getLong(2)
                )
            }
        }
        result
    }

    suspend fun messages(conversationId: String): List<AiMessage> = withContext(Dispatchers.IO) {
        val result = mutableListOf<AiMessage>()
        readableDatabase.rawQuery(
            "SELECT id, conversation_id, role, encrypted_text, created_at FROM messages WHERE conversation_id = ? ORDER BY created_at",
            arrayOf(conversationId)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += AiMessage(
                    id = cursor.getString(0),
                    conversationId = cursor.getString(1),
                    role = cursor.getString(2),
                    text = decrypt(cursor.getString(3)),
                    createdAt = cursor.getLong(4)
                )
            }
        }
        result
    }

    suspend fun appendMessage(conversationId: String, role: String, text: String) = withContext(Dispatchers.IO) {
        require(role == "user" || role == "assistant") { "Unsupported conversation role." }
        require(text.isNotBlank()) { "Message cannot be blank." }
        val now = System.currentTimeMillis()
        writableDatabase.beginTransaction()
        try {
            writableDatabase.execSQL(
                "INSERT INTO messages (id, conversation_id, role, encrypted_text, created_at) VALUES (?, ?, ?, ?, ?)",
                arrayOf(UUID.randomUUID().toString(), conversationId, role, encrypt(text), now)
            )
            val titleCursor = writableDatabase.rawQuery(
                "SELECT encrypted_title FROM conversations WHERE id = ?",
                arrayOf(conversationId)
            )
            val encryptedTitle = titleCursor.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
            val values = ContentValues().apply {
                put("updated_at", now)
                if (encryptedTitle != null && decrypt(encryptedTitle) == "New conversation" && role == "user") {
                    put("encrypted_title", encrypt(text.trim().take(MAX_TITLE_LENGTH)))
                }
            }
            val updated = writableDatabase.update(
                "conversations",
                values,
                "id = ?",
                arrayOf(conversationId)
            )
            check(updated == 1) { "Conversation no longer exists." }
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    suspend fun saveMemory(content: String, source: String = "user"): String = withContext(Dispatchers.IO) {
        require(content.isNotBlank()) { "Memory cannot be blank." }
        require(source == "user" || source == "user_approved_suggestion") { "Memory source is not allowed." }
        val id = UUID.randomUUID().toString()
        writableDatabase.execSQL(
            "INSERT INTO memories (id, encrypted_content, source, updated_at) VALUES (?, ?, ?, ?)",
            arrayOf(id, encrypt(content.trim()), source, System.currentTimeMillis())
        )
        id
    }

    suspend fun memories(): List<AiMemory> = withContext(Dispatchers.IO) {
        val result = mutableListOf<AiMemory>()
        readableDatabase.rawQuery(
            "SELECT id, encrypted_content, source, updated_at FROM memories ORDER BY updated_at DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += AiMemory(
                    id = cursor.getString(0),
                    content = decrypt(cursor.getString(1)),
                    source = cursor.getString(2),
                    updatedAt = cursor.getLong(3)
                )
            }
        }
        result
    }

    suspend fun updateMemory(id: String, content: String) = withContext(Dispatchers.IO) {
        require(content.isNotBlank()) { "Memory cannot be blank." }
        val updated = writableDatabase.update(
            "memories",
            ContentValues().apply {
                put("encrypted_content", encrypt(content.trim()))
                put("updated_at", System.currentTimeMillis())
            },
            "id = ?",
            arrayOf(id)
        )
        check(updated == 1) { "Memory item no longer exists." }
    }

    suspend fun deleteMemory(id: String) = withContext(Dispatchers.IO) {
        writableDatabase.execSQL("DELETE FROM memories WHERE id = ?", arrayOf(id))
    }

    suspend fun deleteConversation(id: String) = withContext(Dispatchers.IO) {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.execSQL("DELETE FROM messages WHERE conversation_id = ?", arrayOf(id))
            writableDatabase.execSQL("DELETE FROM conversations WHERE id = ?", arrayOf(id))
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.delete("messages", null, null)
            writableDatabase.delete("conversations", null, null)
            writableDatabase.delete("memories", null, null)
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val packed = cipher.iv + ciphertext
        return Base64.encodeToString(packed, Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String {
        val packed = Base64.decode(value, Base64.NO_WRAP)
        require(packed.size > GCM_IV_BYTES) { "Encrypted AI data is invalid." }
        val iv = packed.copyOfRange(0, GCM_IV_BYTES)
        val ciphertext = packed.copyOfRange(GCM_IV_BYTES, packed.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private const val DATABASE_NAME = "fast_ai_private.db"
        private const val DATABASE_VERSION = 1
        private const val ANDROID_KEY_STORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "fast_ai_memory_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val MAX_TITLE_LENGTH = 60
    }
}
