package com.rafaelpaula.beamdocs.core.file

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import android.os.Build
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton

interface DocumentEncryptionKeyProvider {
    fun getOrCreateKey(): SecretKey
}

@Singleton
class AndroidKeystoreDocumentEncryptionKeyProvider @Inject constructor() : DocumentEncryptionKeyProvider {
    override fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        existing?.secretKey?.let { return it }

        return generateKey(strongBoxBacked = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
    }

    private fun generateKey(strongBoxBacked: Boolean): SecretKey {
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        return try {
            keyGenerator.init(keySpec(strongBoxBacked))
            keyGenerator.generateKey()
        } catch (exception: StrongBoxUnavailableException) {
            if (!strongBoxBacked) throw exception
            keyGenerator.init(keySpec(strongBoxBacked = false))
            keyGenerator.generateKey()
        }
    }

    private fun keySpec(strongBoxBacked: Boolean): KeyGenParameterSpec {
        val builder = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_SIZE_BITS)
            .setRandomizedEncryptionRequired(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setIsStrongBoxBacked(strongBoxBacked)
        }
        return builder.build()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "beamdocs_local_document_aes_v1"
        const val KEY_SIZE_BITS = 256
    }
}
