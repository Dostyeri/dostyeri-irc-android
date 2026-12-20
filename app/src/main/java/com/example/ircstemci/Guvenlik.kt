package com.example.ircstemci

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object Guvenlik {
    // Anahtar bir kez alinip onbellekte tutulur: her sifrele/coz
    // cagrisinda KeyStore yuklemek (ayarlarda her tusta 4 kez)
    // ana is parcacigini yoruyordu. Anahtar adi sabit, degismez.
    @Volatile private var onbellekAnahtar: SecretKey? = null

    private fun anahtar(): SecretKey {
        onbellekAnahtar?.let { return it }
        return synchronized(this) {
            onbellekAnahtar?.let { return@synchronized it }
            anahtariYukle().also { onbellekAnahtar = it }
        }
    }

    private fun anahtariYukle(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry("dostyeri_anahtar", null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder("dostyeri_anahtar",
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build())
        return gen.generateKey()
    }

    // Sifreleme basarisiz olursa null doner; cagiran taraf sifreyi
    // DUZ METIN olarak kaydetmemeli, kullaniciya bildirmelidir.
    fun sifrele(metin: String): String? {
        if (metin.isBlank()) return ""
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, anahtar())
            val veri = cipher.doFinal(metin.toByteArray(Charsets.UTF_8))
            "enc:" + Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
                Base64.encodeToString(veri, Base64.NO_WRAP)
        } catch (_: Exception) { null }
    }

    fun coz(metin: String): String {
        if (!metin.startsWith("enc:")) return metin
        return try {
            val parcalar = metin.split(":")
            val iv = Base64.decode(parcalar[1], Base64.NO_WRAP)
            val veri = Base64.decode(parcalar[2], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, anahtar(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(veri), Charsets.UTF_8)
        } catch (_: Exception) { "" }
    }
}
