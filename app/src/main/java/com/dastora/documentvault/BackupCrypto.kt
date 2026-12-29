package com.dastora.documentvault

import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object BackupCrypto {

    private val magic = "DASTORA1".toByteArray(Charsets.US_ASCII)

    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val KEY_SIZE = 256
    private const val ITERATIONS = 210_000

    private val secureRandom = SecureRandom()

    // Encrypt ZIP backup bytes using a user-supplied password.
    fun encrypt(zipBytes: ByteArray, password: CharArray): ByteArray {
        require(password.size >= 8) {
            "Password must contain at least 8 characters"
        }

        val salt = ByteArray(SALT_SIZE)
        val iv = ByteArray(IV_SIZE)

        secureRandom.nextBytes(salt)
        secureRandom.nextBytes(iv)

        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            key,
            GCMParameterSpec(128, iv)
        )

        // Authenticate the file format header as well.
        cipher.updateAAD(magic)

        val encryptedBytes = cipher.doFinal(zipBytes)

        return ByteArrayOutputStream().use { output ->
            output.write(magic)
            output.write(salt)
            output.write(iv)
            output.write(encryptedBytes)
            output.toByteArray()
        }
    }

    fun isEncrypted(backupBytes: ByteArray): Boolean {
        return backupBytes.size >= magic.size &&
                backupBytes.copyOfRange(0, magic.size).contentEquals(magic)
    }


    // Decrypt a Dastora encrypted backup.
    // A wrong password or modified backup causes decryption to fail.
    fun decrypt(backupBytes: ByteArray, password: CharArray): ByteArray {
        require(password.size >= 8) {
            "Password must contain at least 8 characters"
        }

        val headerSize = magic.size + SALT_SIZE + IV_SIZE

        require(backupBytes.size > headerSize + 16) {
            "Backup file is invalid or incomplete"
        }

        val input = java.io.ByteArrayInputStream(backupBytes)

        val fileMagic = ByteArray(magic.size)
        require(input.read(fileMagic) == magic.size && fileMagic.contentEquals(magic)) {
            "This is not an encrypted Dastora backup"
        }

        val salt = ByteArray(SALT_SIZE)
        val iv = ByteArray(IV_SIZE)

        require(input.read(salt) == SALT_SIZE) {
            "Backup file is incomplete"
        }

        require(input.read(iv) == IV_SIZE) {
            "Backup file is incomplete"
        }

        val encryptedBytes = input.readBytes()
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            key,
            GCMParameterSpec(128, iv)
        )

        cipher.updateAAD(magic)

        // Throws an exception if the password is wrong or data was changed.
        return cipher.doFinal(encryptedBytes)
    }

    private fun deriveKey(
        password: CharArray,
        salt: ByteArray
    ): SecretKeySpec {
        val spec = PBEKeySpec(
            password,
            salt,
            ITERATIONS,
            KEY_SIZE
        )

        return try {
            val factory =
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")

            val keyBytes = factory.generateSecret(spec).encoded

            try {
                SecretKeySpec(keyBytes, "AES")
            } finally {
                keyBytes.fill(0)
            }
        } finally {
            spec.clearPassword()
        }
    }
}