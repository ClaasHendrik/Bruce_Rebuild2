package de.hanseat.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * §2.5: the human-readable "key facts" copy that ships alongside every backup, encrypted or not,
 * so a person can sanity-check a backup without ever needing the password. Also doubles as the
 * data a restore screen compares against what's currently on the device.
 */
@Serializable
data class BackupManifest(
    val formatVersion: Int,
    val createdAtEpochSeconds: Long,
    val businessName: String,
    val customerCount: Int,
    val finalizedInvoiceCount: Int,
    val draftInvoiceCount: Int,
    val lastInvoiceNumber: String?,
) {
    companion object {
        /** Bumped only when the backup container's own structure changes, not for ordinary feature work. */
        const val CURRENT_FORMAT_VERSION = 1

        private val json = Json { prettyPrint = true }

        fun fromJson(text: String): BackupManifest = json.decodeFromString(text)
    }

    fun toJson(): String = json.encodeToString(this)
}
