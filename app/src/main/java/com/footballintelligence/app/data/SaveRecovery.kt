package com.footballintelligence.app.data

/** Pure save-selection policy, separated from Android preferences for regression testing. */
internal data class SaveRecoveryResult<T>(
    val value: T?,
    val restoreBackup: Boolean
)

internal object SaveRecovery {
    fun <T> recover(
        primaryRaw: String?,
        backupRaw: String?,
        decode: (String) -> T?
    ): SaveRecoveryResult<T> {
        if (primaryRaw != null) {
            val primary = runCatching { decode(primaryRaw) }.getOrNull()
            if (primary != null) return SaveRecoveryResult(primary, restoreBackup = false)
        }
        if (backupRaw != null) {
            val backup = runCatching { decode(backupRaw) }.getOrNull()
            if (backup != null) return SaveRecoveryResult(backup, restoreBackup = true)
        }
        return SaveRecoveryResult(null, restoreBackup = false)
    }
}
