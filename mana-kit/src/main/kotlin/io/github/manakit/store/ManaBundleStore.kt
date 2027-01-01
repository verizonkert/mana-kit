package io.github.manakit.store

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Local storage for downloaded `.mana` extension bundles.
 * Implementations should ensure concurrent writes for the same extension ID are serialized
 * and replacements are atomic so partial downloads never corrupt installed bundles.
 */
interface ManaBundleStore {
    suspend fun saveBundle(extensionId: String, bundleJs: String, expectedSha256: String? = null)
    suspend fun readBundle(extensionId: String): String?
    suspend fun deleteBundle(extensionId: String): Boolean
    suspend fun hasBundle(extensionId: String): Boolean
    suspend fun listBundles(): List<String>
    suspend fun clearAll(): Int
    suspend fun hasPreviousVersion(extensionId: String): Boolean
    suspend fun rollback(extensionId: String): Boolean
}

/**
 * Disk-backed [ManaBundleStore] storing `<extensionId>.mana` files inside [directory].
 * Uses a per-extension [Mutex] and atomic `.mana.tmp` -> `.mana` replacement.
 */
class FileManaBundleStore(
    private val directory: File,
) : ManaBundleStore {

    private val locks = ConcurrentHashMap<String, Mutex>()

    private fun lockFor(extensionId: String): Mutex =
        locks.getOrPut(extensionId) { Mutex() }

    private fun safeId(extensionId: String): String =
        extensionId.replace(Regex("[^a-zA-Z0-9._-]"), "_")

    private fun bundleFile(extensionId: String): File =
        File(directory, "${safeId(extensionId)}.mana")

    private fun backupFile(extensionId: String): File =
        File(directory, "${safeId(extensionId)}.mana.bak")

    override suspend fun saveBundle(
        extensionId: String,
        bundleJs: String,
        expectedSha256: String?,
    ): Unit = lockFor(extensionId).withLock {
        withContext(Dispatchers.IO) {
            if (!directory.exists() && !directory.mkdirs()) {
                throw IOException("Failed to create bundle directory: $directory")
            }
            val bytes = bundleJs.toByteArray(Charsets.UTF_8)
            if (!expectedSha256.isNullOrBlank()) {
                val actual = MessageDigest.getInstance("SHA-256")
                    .digest(bytes)
                    .joinToString("") { "%02x".format(it) }
                if (!actual.equals(expectedSha256, ignoreCase = true)) {
                    throw IOException(
                        "Hash mismatch saving $extensionId: expected $expectedSha256, got $actual"
                    )
                }
            }

            val target = bundleFile(extensionId)
            val backup = backupFile(extensionId)
            val tmp = File(directory, "${safeId(extensionId)}.mana.tmp")
            try {
                tmp.writeBytes(bytes)
                if (target.isFile) {
                    moveFile(target, backup)
                }
                moveFile(tmp, target)
            } finally {
                if (tmp.exists()) tmp.delete()
            }
            Unit
        }
    }

    private fun moveFile(source: File, destination: File) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            try {
                Files.move(
                    source.toPath(),
                    destination.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: Throwable) {
                Files.move(
                    source.toPath(),
                    destination.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
        } else {
            if (destination.exists() && !destination.delete()) {
                throw IOException("Failed to replace existing file: $destination")
            }
            if (!source.renameTo(destination)) {
                throw IOException("Failed to move $source to $destination")
            }
        }
    }

    override suspend fun readBundle(extensionId: String): String? = lockFor(extensionId).withLock {
        withContext(Dispatchers.IO) {
            val file = bundleFile(extensionId)
            if (file.isFile) file.readText(Charsets.UTF_8) else null
        }
    }

    override suspend fun deleteBundle(extensionId: String): Boolean = lockFor(extensionId).withLock {
        withContext(Dispatchers.IO) {
            val file = bundleFile(extensionId)
            val backup = backupFile(extensionId)
            val mainDeleted = !file.exists() || file.delete()
            val backupDeleted = !backup.exists() || backup.delete()
            mainDeleted && backupDeleted
        }
    }

    override suspend fun hasBundle(extensionId: String): Boolean = lockFor(extensionId).withLock {
        withContext(Dispatchers.IO) {
            bundleFile(extensionId).isFile
        }
    }

    override suspend fun listBundles(): List<String> = withContext(Dispatchers.IO) {
        if (!directory.isDirectory) return@withContext emptyList()
        directory.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".mana") }
            ?.map { it.name.removeSuffix(".mana") }
            ?.sorted()
            ?: emptyList()
    }

    override suspend fun clearAll(): Int = withContext(Dispatchers.IO) {
        if (!directory.isDirectory) return@withContext 0
        var deleted = 0
        directory.listFiles()?.forEach { file ->
            if (file.isFile && (file.name.endsWith(".mana") || file.name.endsWith(".mana.bak") || file.name.endsWith(".mana.tmp"))) {
                if (file.delete()) deleted++
            }
        }
        deleted
    }

    override suspend fun hasPreviousVersion(extensionId: String): Boolean = lockFor(extensionId).withLock {
        withContext(Dispatchers.IO) {
            backupFile(extensionId).isFile
        }
    }

    override suspend fun rollback(extensionId: String): Boolean = lockFor(extensionId).withLock {
        withContext(Dispatchers.IO) {
            val current = bundleFile(extensionId)
            val backup = backupFile(extensionId)
            if (!backup.isFile) return@withContext false
            val tmp = File(directory, "${safeId(extensionId)}.mana.tmp")
            try {
                if (current.isFile) {
                    moveFile(current, tmp)
                }
                moveFile(backup, current)
                if (tmp.isFile) {
                    moveFile(tmp, backup)
                }
                true
            } finally {
                if (tmp.exists()) tmp.delete()
            }
        }
    }
}
