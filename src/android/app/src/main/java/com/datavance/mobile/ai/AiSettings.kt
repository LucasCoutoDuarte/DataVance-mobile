package com.datavance.mobile.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Address, model and API key of each provider, kept on this phone only.
 * The key is encrypted with a key of the Android Keystore, which never leaves the device.
 */
class AiSettings(context: Context) {
    private val prefs = context.getSharedPreferences("ai", Context.MODE_PRIVATE)

    var provider: Provider
        get() = Provider.all.firstOrNull { it.id == prefs.getString("provider", null) } ?: Provider.all.first()
        set(p) = prefs.edit().putString("provider", p.id).apply()

    val configured: Boolean get() = prefs.contains("provider") && model(provider).isNotBlank()

    fun url(p: Provider): String = prefs.getString("url_${p.id}", null) ?: p.url
    fun model(p: Provider): String = prefs.getString("model_${p.id}", null).orEmpty()

    /** The key belongs to the server it was typed for: with another address it is not used. */
    fun key(p: Provider, host: String): String? {
        if (prefs.getString("keyhost_${p.id}", null) != host) return null
        val stored = prefs.getString("key_${p.id}", null) ?: return null
        return try {
            val raw = Base64.decode(stored, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(CIPHER)
            cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, raw, 0, 12))
            String(cipher.doFinal(raw, 12, raw.size - 12), Charsets.UTF_8)
        } catch (e: GeneralSecurityException) {
            null           // for example, settings restored on another phone
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /** [newKey] null keeps the stored key; empty erases it. */
    fun save(p: Provider, server: Server, model: String, newKey: String?) {
        val e = prefs.edit().putString("provider", p.id).putString("url_${p.id}", server.url).putString("model_${p.id}", model.trim())
        when {
            newKey == null -> {}
            newKey.isBlank() -> e.remove("key_${p.id}").remove("keyhost_${p.id}")
            else -> {
                val cipher = Cipher.getInstance(CIPHER)
                cipher.init(Cipher.ENCRYPT_MODE, secret())
                e.putString("key_${p.id}", Base64.encodeToString(cipher.iv + cipher.doFinal(newKey.trim().toByteArray()), Base64.NO_WRAP)).putString("keyhost_${p.id}", server.host)
            }
        }
        e.apply()
    }

    /**
     * With https the permission is kept. Without it, it lasts until the app is closed: on another Wi-Fi
     * network the same address can be the computer of someone else.
     */
    fun allowed(s: Server) = s.onPhone || s.host in if (s.encrypted) prefs.getStringSet("allowed", emptySet()).orEmpty() else openHosts

    fun allow(s: Server) {
        if (s.encrypted) prefs.edit().putStringSet("allowed", prefs.getStringSet("allowed", emptySet()).orEmpty() + s.host).apply()
        else openHosts += s.host
    }

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build(),
        )
        return generator.generateKey()
    }

    private companion object {
        val openHosts = mutableSetOf<String>()
        const val ALIAS = "datavance_ai"
        const val CIPHER = "AES/GCM/NoPadding"
    }
}
