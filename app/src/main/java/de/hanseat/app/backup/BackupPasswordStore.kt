package de.hanseat.app.backup

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * §2.5: "protect the backup password itself at rest ... encrypt it using a key held in the
 * platform's own secure key storage facility, never as plain text in ordinary app preferences."
 * `EncryptedSharedPreferences` does exactly that (AES-256-GCM, key held in the Android Keystore)
 * and is needed only so the automatic daily background backup can run unattended.
 */
class BackupPasswordStore(context: Context) {
    private val masterKey = MasterKey.Builder(context.applicationContext)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context.applicationContext,
        "backup_password_store",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun save(password: String?) {
        if (password == null) {
            prefs.edit().remove(KEY).apply()
        } else {
            prefs.edit().putString(KEY, password).apply()
        }
    }

    fun get(): String? = prefs.getString(KEY, null)

    companion object {
        private const val KEY = "password"
    }
}
