package com.example.core

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec

enum class VaultCategory(val label: String) {
    NOTE("Private Note"),
    FINANCE("Bank / Card"),
    IDENTITY("ID / Document"),
    SECRET("Key / Secret")
}

data class VaultEntry(
    val id: String,
    val title: String,
    val category: VaultCategory,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

data class VaultStatus(
    val entryCount: Int,
    val hardwareBacking: String,
    val algorithm: String = "AES-256-GCM",
    val cloudBackupDisabled: Boolean = true,
    val keyInitialized: Boolean = false
)

/**
 * Hardware-backed local encrypted Vault using Android Keystore (AES-256-GCM).
 *
 * Security design:
 * - Zero hardcoded keys; master key is generated inside Android Keystore
 *   (tries StrongBox Keymaster on API 28+, gracefully falls back to hardware TEE).
 * - Fresh 12-byte random IV on every write; 128-bit GCM auth tag detects tampering.
 * - Stored strictly in app-private `noBackupFilesDir` so Android Auto Backup never uploads it.
 * - Decrypted entries are held strictly in memory only while the user unlocks the vault.
 * - Zero-Trace Shred deletes the Keystore master key and overwrites/removes the ciphertext file.
 */
class ZeroTraceVaultManager(context: Context) {

    private val vaultFile = File(context.noBackupFilesDir, "aura_zero_trace_vault.enc")
    private val metaPrefs = context.getSharedPreferences("aura_vault_meta", Context.MODE_PRIVATE)
    private val keyAlias = "aura_zero_trace_aes256_master_v1"
    private val keystoreType = "AndroidKeyStore"
    private val cipherTransform = "AES/GCM/NoPadding"
    private val ivSizeBytes = 12
    private val gcmTagBits = 128

    fun getStatus(): VaultStatus {
        val ks = runCatching { KeyStore.getInstance(keystoreType).apply { load(null) } }.getOrNull()
        val hasKey = ks?.containsAlias(keyAlias) == true
        val backing = if (hasKey) inspectHardwareBacking(ks?.getKey(keyAlias, null) as? SecretKey) else "Ready to provision"
        return VaultStatus(
            entryCount = metaPrefs.getInt("entry_count", 0),
            hardwareBacking = backing,
            keyInitialized = hasKey
        )
    }

    fun loadEntries(): Result<List<VaultEntry>> = runCatching {
        if (!vaultFile.exists()) {
            metaPrefs.edit().putInt("entry_count", 0).apply()
            return@runCatching emptyList()
        }
        val raw = vaultFile.readText(Charsets.UTF_8).trim()
        if (raw.isBlank()) return@runCatching emptyList()
        val parts = raw.split(":", limit = 2)
        if (parts.size != 2) error("Vault file format invalid.")
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)

        val secretKey = getOrCreateMasterKey()
        val cipher = Cipher.getInstance(cipherTransform)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(gcmTagBits, iv))
        val plaintext = String(cipher.doFinal(ciphertext), Charsets.UTF_8)

        val arr = JSONArray(plaintext)
        val list = buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val catName = o.optString("category", VaultCategory.NOTE.name)
                val cat = VaultCategory.entries.firstOrNull { it.name == catName } ?: VaultCategory.NOTE
                add(
                    VaultEntry(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        title = o.optString("title"),
                        category = cat,
                        content = o.optString("content"),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        }
        metaPrefs.edit().putInt("entry_count", list.size).apply()
        list.sortedByDescending { it.updatedAt }
    }

    fun saveEntry(
        existing: List<VaultEntry>,
        title: String,
        category: VaultCategory,
        content: String
    ): Result<List<VaultEntry>> = runCatching {
        val cleanTitle = title.trim()
        val cleanContent = content.trim()
        require(cleanTitle.isNotBlank() && cleanContent.isNotBlank()) { "Title and secret content are required." }
        val updated = listOf(
            VaultEntry(
                id = UUID.randomUUID().toString(),
                title = cleanTitle,
                category = category,
                content = cleanContent,
                updatedAt = System.currentTimeMillis()
            )
        ) + existing
        persistEntries(updated).getOrThrow()
        updated
    }

    fun deleteEntry(existing: List<VaultEntry>, entryId: String): Result<List<VaultEntry>> = runCatching {
        val updated = existing.filterNot { it.id == entryId }
        persistEntries(updated).getOrThrow()
        updated
    }

    /**
     * Permanently deletes the Keystore master key and overwrites/removes the ciphertext file.
     * Old ciphertext becomes cryptographically unrecoverable.
     */
    fun cryptographicShred(): Result<Unit> = runCatching {
        if (vaultFile.exists()) {
            val size = vaultFile.length().coerceIn(64L, 1024L * 1024L).toInt()
            val noise = ByteArray(size)
            SecureRandom().nextBytes(noise)
            runCatching { vaultFile.writeBytes(noise) }
            vaultFile.delete()
        }
        val ks = KeyStore.getInstance(keystoreType).apply { load(null) }
        if (ks.containsAlias(keyAlias)) {
            ks.deleteEntry(keyAlias)
        }
        metaPrefs.edit().putInt("entry_count", 0).apply()
    }

    private fun persistEntries(entries: List<VaultEntry>): Result<Unit> = runCatching {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("title", e.title)
                    .put("category", e.category.name)
                    .put("content", e.content)
                    .put("updatedAt", e.updatedAt)
            )
        }
        val plainBytes = arr.toString().toByteArray(Charsets.UTF_8)
        val secretKey = getOrCreateMasterKey()
        val cipher = Cipher.getInstance(cipherTransform)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        require(iv.size == ivSizeBytes) { "Unexpected IV length." }
        val encrypted = cipher.doFinal(plainBytes)

        val encoded = "${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(encrypted, Base64.NO_WRAP)}"
        val tmp = File(vaultFile.parentFile, "${vaultFile.name}.tmp")
        tmp.writeText(encoded, Charsets.UTF_8)
        if (!tmp.renameTo(vaultFile)) {
            vaultFile.writeText(encoded, Charsets.UTF_8)
            tmp.delete()
        }
        metaPrefs.edit().putInt("entry_count", entries.size).apply()
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val ks = KeyStore.getInstance(keystoreType).apply { load(null) }
        (ks.getKey(keyAlias, null) as? SecretKey)?.let { return it }

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, keystoreType)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val strongBoxSpec = KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .setIsStrongBoxBacked(true)
                .build()
            val generated = runCatching {
                keyGen.init(strongBoxSpec)
                keyGen.generateKey()
            }.getOrNull()
            if (generated != null) return generated
        }

        val teeSpec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGen.init(teeSpec)
        return keyGen.generateKey()
    }

    private fun inspectHardwareBacking(secretKey: SecretKey?): String {
        if (secretKey == null) return "Keystore Ready"
        return runCatching {
            val factory = SecretKeyFactory.getInstance(secretKey.algorithm, keystoreType)
            val info = factory.getKeySpec(secretKey, KeyInfo::class.java) as KeyInfo
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                when (info.securityLevel) {
                    KeyProperties.SECURITY_LEVEL_STRONGBOX -> "StrongBox Hardware"
                    KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> "Hardware TEE"
                    else -> "Android Keystore"
                }
            } else {
                @Suppress("DEPRECATION")
                if (info.isInsideSecureHardware) "Hardware TEE" else "Android Keystore"
            }
        }.getOrDefault("Android Keystore")
    }
}
