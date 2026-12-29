package com.dastora.documentvault
import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom

class AppLockManager(context: Context) {

    private val prefs = context.getSharedPreferences(
        "dastora_lock",
        Context.MODE_PRIVATE
    )

    fun isPinSet(): Boolean {
        return prefs.contains("pin_hash") &&
                prefs.contains("pin_salt")
    }

    fun savePin(pin: String) {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)

        val hash = hashPin(pin, salt)

        prefs.edit()
            .putString("pin_salt", salt.toHex())
            .putString("pin_hash", hash)
            .apply()
    }

    fun verifyPin(pin: String): Boolean {
        val saltHex = prefs.getString("pin_salt", null)
            ?: return false

        val savedHash = prefs.getString("pin_hash", null)
            ?: return false

        val salt = saltHex.hexToBytes()
        val enteredHash = hashPin(pin, salt)

        return MessageDigest.isEqual(
            savedHash.hexToBytes(),
            enteredHash.hexToBytes()
        )
    }

    private fun hashPin(pin: String, salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        return digest.digest(pin.toByteArray(Charsets.UTF_8)).toHex()
    }

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02x".format(it) }

    private fun String.hexToBytes(): ByteArray =
        chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
