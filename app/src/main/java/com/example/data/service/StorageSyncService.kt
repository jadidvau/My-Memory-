package com.example.data.service

import com.example.data.model.MemoryEntry
import com.example.data.model.Notebook

sealed class SyncStatus {
    data object LocalOnly : SyncStatus()
    data class Synced(val lastSyncedAtMs: Long) : SyncStatus()
    data class Unavailable(val reason: String) : SyncStatus()
}

/**
 * Abstract storage synchronization contract.
 * Keeps all persistence decoupled from the UI so a future cloud provider
 * (e.g., Google Drive, S3, or Firebase) can be plugged in without refactoring.
 */
interface StorageSyncService {
    val providerName: String
    val isCloudEnabled: Boolean

    suspend fun getStatus(): SyncStatus
    suspend fun pushNotebooks(notebooks: List<Notebook>): Result<Unit>
    suspend fun pushEntries(entries: List<MemoryEntry>): Result<Unit>
    suspend fun pullLatest(): Result<Pair<List<Notebook>, List<MemoryEntry>>>
}

/**
 * Default offline-first implementation that stores everything strictly on-device.
 */
class LocalOnlyStorageSyncService : StorageSyncService {
    override val providerName: String = "Local Device Storage (Room SQLite)"
    override val isCloudEnabled: Boolean = false

    override suspend fun getStatus(): SyncStatus = SyncStatus.LocalOnly

    override suspend fun pushNotebooks(notebooks: List<Notebook>): Result<Unit> =
        Result.success(Unit)

    override suspend fun pushEntries(entries: List<MemoryEntry>): Result<Unit> =
        Result.success(Unit)

    override suspend fun pullLatest(): Result<Pair<List<Notebook>, List<MemoryEntry>>> =
        Result.failure(UnsupportedOperationException("Cloud Sync is coming soon. Memories remain stored locally."))
}
