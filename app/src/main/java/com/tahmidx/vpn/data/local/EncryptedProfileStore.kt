package com.tahmidx.vpn.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** App-private, Keystore-encrypted profile storage. No profile text enters preferences or logs. */
class EncryptedProfileStore(context: Context) {
    private val directory = File(context.applicationContext.filesDir, "local-vpn-profiles")

    data class Profile(val id: String, val name: String, val content: String)

    @Synchronized
    fun save(name: String, content: String): String {
        require(name.isNotBlank() && name.length <= 120)
        require(content.isNotBlank() && content.toByteArray(Charsets.UTF_8).size <= MAX_BYTES)
        val id = UUID.randomUUID().toString()
        val plaintext = JSONObject().put("name", name.trim()).put("content", content)
            .toString().toByteArray(Charsets.UTF_8)
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val encrypted = cipher.doFinal(plaintext)
            check(directory.isDirectory || directory.mkdirs())
            val atomic = AtomicFile(file(id))
            val output = atomic.startWrite()
            try {
                output.write(cipher.iv.size)
                output.write(cipher.iv)
                output.write(encrypted)
                atomic.finishWrite(output)
            } catch (error: Exception) {
                atomic.failWrite(output)
                throw error
            }
            return id
        } finally {
            plaintext.fill(0)
        }
    }

    @Synchronized
    fun read(id: String): Profile? {
        val source = file(id)
        if (!source.isFile || source.length() > MAX_BYTES + 4096L) return null
        return try {
            val bytes = AtomicFile(source).readFully()
            val ivLength = bytes.first().toInt() and 0xff
            require(ivLength == 12 && bytes.size > 1 + ivLength + 16)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 1, ivLength))
            val plaintext = cipher.doFinal(bytes, 1 + ivLength, bytes.size - 1 - ivLength)
            try {
                val data = JSONObject(plaintext.toString(Charsets.UTF_8))
                Profile(id, data.getString("name"), data.getString("content"))
            } finally {
                plaintext.fill(0)
            }
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    fun ids(): List<String> = directory.listFiles().orEmpty()
        .mapNotNull { it.name.removeSuffix(".profile").takeIf { id -> it.name == "$id.profile" && isValidId(id) } }
        .sorted()

    @Synchronized
    fun delete(id: String): Boolean = file(id).delete()

    private fun file(id: String): File {
        require(isValidId(id))
        return File(directory, "$id.profile")
    }

    private fun isValidId(id: String): Boolean = runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build())
            generateKey()
        }
    }

    private companion object {
        const val KEY_ALIAS = "rewire_local_profiles_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val MAX_BYTES = 512 * 1024
    }
}
