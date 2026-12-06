package uz.itcode.ogoh.core.network

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import timber.log.Timber

/**
 * Device identity in SharedPreferences; the secret is AES-256-GCM encrypted with a key that
 * never leaves the Android Keystore (04 §2.1). If a head unit's Keystore is broken, the secret
 * stays in memory only and the app registers again after a restart.
 */
class KeystoreCredentialStore(context: Context) : CredentialStore {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Volatile private var memoryOnly: Credentials? = null

    @Synchronized
    override fun installId(): String = prefs.getString(KEY_INSTALL, null)
        ?: UUID.randomUUID().toString().also { prefs.edit().putString(KEY_INSTALL, it).apply() }

    override fun load(): Credentials? = memoryOnly ?: readStored()

    private fun readStored(): Credentials? {
        val id = prefs.getString(KEY_DEVICE, null)
        val sealed = prefs.getString(KEY_SECRET, null)
        if (id == null || sealed == null) return null
        return try {
            Credentials(id, decrypt(Base64.decode(sealed, Base64.NO_WRAP)))
        } catch (e: GeneralSecurityException) {
            Timber.w(e, "Device secret unreadable; registering again")
            null
        } catch (e: IllegalArgumentException) {
            Timber.w(e, "Device secret corrupt; registering again")
            null
        }
    }

    override fun save(credentials: Credentials) {
        try {
            prefs.edit()
                .putString(KEY_DEVICE, credentials.deviceId)
                .putString(KEY_SECRET, Base64.encodeToString(encrypt(credentials.secret), Base64.NO_WRAP))
                .apply()
            memoryOnly = null
        } catch (e: GeneralSecurityException) {
            Timber.w(e, "Keystore unavailable; device secret kept in memory only")
            memoryOnly = credentials
        }
    }

    override fun clear() {
        memoryOnly = null
        prefs.edit().remove(KEY_DEVICE).remove(KEY_SECRET).apply()
    }

    private fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return cipher.iv + cipher.doFinal(plain)
    }

    private fun decrypt(sealed: ByteArray): ByteArray {
        require(sealed.size > IV_BYTES) { "too short" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
        return cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES)
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFS = "device_identity"
        const val KEY_INSTALL = "install_id"
        const val KEY_DEVICE = "device_id"
        const val KEY_SECRET = "secret"
        const val KEY_ALIAS = "ogoh_device_secret"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        const val KEY_BITS = 256
    }
}
