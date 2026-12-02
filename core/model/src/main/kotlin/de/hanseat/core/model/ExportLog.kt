package de.hanseat.core.model

import java.security.MessageDigest

/**
 * §2.15: the Export log's line format and tamper-evident chain hash — the one part of that
 * "emergency and forensic tool" worth testing without Android, since the exact hashing scheme is
 * what makes a verification result trustworthy. The file itself (append-only, in app storage) is
 * written at the app layer, where [android.content.Context] already lives for every other
 * file-handed-out case in this app (PDFs, received e-invoices).
 *
 * Line format, tab-separated: `timestamp  action  detail  fileHashOrDash  chainValue`. The chain
 * value is the first 16 hex digits of SHA-256(previous line's chain value + this line's first
 * four fields) — the very first line chains from [GENESIS_CHAIN_VALUE], an empty string, since
 * there is no previous line to chain from.
 */
object ExportLog {
    const val MISSING_FILE_HASH = "–"
    private const val FIELD_SEPARATOR = "\t"
    private const val GENESIS_CHAIN_VALUE = ""
    private const val CHAIN_VALUE_LENGTH = 16

    data class Entry(
        val timestamp: String,
        val action: String,
        val detail: String,
        val fileHash: String?,
        val chainValue: String,
    )

    sealed class VerificationResult {
        data class Valid(val entryCount: Int) : VerificationResult()

        /** [atLineNumber] is 1-based, matching how a person would count lines in the file. */
        data class Broken(val atLineNumber: Int) : VerificationResult()
    }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun genesisChainValue(): String = GENESIS_CHAIN_VALUE

    /** Builds one complete stored line, given the chain value the line before it ended with. */
    fun buildLine(timestamp: String, action: String, detail: String, fileHash: String?, previousChainValue: String): String {
        val sanitize = { text: String -> text.replace('\t', ' ').replace('\n', ' ') }
        val body = listOf(sanitize(timestamp), sanitize(action), sanitize(detail), fileHash ?: MISSING_FILE_HASH)
            .joinToString(FIELD_SEPARATOR)
        val chainValue = chainValueFor(previousChainValue, body)
        return body + FIELD_SEPARATOR + chainValue
    }

    private fun chainValueFor(previousChainValue: String, body: String): String =
        sha256Hex((previousChainValue + body).toByteArray(Charsets.UTF_8)).take(CHAIN_VALUE_LENGTH)

    fun chainValueOf(line: String): String? {
        val parts = line.split(FIELD_SEPARATOR)
        val last = parts.lastOrNull() ?: return null
        return last.takeIf { it.length == CHAIN_VALUE_LENGTH }
    }

    fun parse(line: String): Entry? {
        val parts = line.split(FIELD_SEPARATOR)
        if (parts.size != 5) return null
        val (timestamp, action, detail, fileHash, chainValue) = parts
        return Entry(timestamp, action, detail, fileHash.takeIf { it != MISSING_FILE_HASH }, chainValue)
    }

    /** Re-derives every line's chain value from scratch and compares it to what's stored. */
    fun verify(lines: List<String>): VerificationResult {
        var previousChainValue = GENESIS_CHAIN_VALUE
        lines.forEachIndexed { index, line ->
            val parts = line.split(FIELD_SEPARATOR)
            if (parts.size != 5) return VerificationResult.Broken(index + 1)
            val storedChainValue = parts.last()
            val body = parts.dropLast(1).joinToString(FIELD_SEPARATOR)
            if (chainValueFor(previousChainValue, body) != storedChainValue) return VerificationResult.Broken(index + 1)
            previousChainValue = storedChainValue
        }
        return VerificationResult.Valid(lines.size)
    }
}
