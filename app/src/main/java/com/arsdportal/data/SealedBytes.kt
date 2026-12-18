package com.arsdportal.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Bytes kept on the phone that are sealed with a key living in the Android keystore.
 *
 * The key is generated inside the keystore and cannot be read out of it, so a copy of the file
 * on its own is useless: opening it needs the key, and the key needs this app on this phone.
 * A sealed blob is the 12-byte nonce followed by the AES-256-GCM ciphertext and its tag.
 */
object SealedBytes {

    private const val KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val NONCE_BYTES = 12
    private const val TAG_BITS = 128

    /** The smallest blob that can hold a nonce and a tag, so anything shorter is not ours. */
    const val MIN_SEALED_BYTES = NONCE_BYTES + 1

    fun seal(alias: String, plain: ByteArray): ByteArray? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key(alias))
        cipher.iv + cipher.doFinal(plain)
    }.getOrNull()

    fun open(alias: String, sealed: ByteArray): ByteArray? = runCatching {
        if (sealed.size < MIN_SEALED_BYTES) return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            key(alias),
            GCMParameterSpec(TAG_BITS, sealed, 0, NONCE_BYTES)
        )
        cipher.doFinal(sealed, NONCE_BYTES, sealed.size - NONCE_BYTES)
    }.getOrNull()

    @Synchronized
    private fun key(alias: String): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }
}
