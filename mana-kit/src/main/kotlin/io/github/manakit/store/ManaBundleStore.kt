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
            val tmp = File(directory, "${safeId(extensionId)}.mana.tmp")
            try {
                tmp.writeBytes(bytes)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    try {
                        Files.move(
                            tmp.toPath(),
                            target.toPath(),
                            StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE,
                        )
                    } catch (_: Throwable) {
                        Files.move(
                            tmp.toPath(),
                            target.toPath(),
                            StandardCopyOption.REPLACE_EXISTING,
                        )
                    }
                } else {
                    if (target.exists() && !target.delete()) {
                        throw IOException("Failed to replace existing bundle: $target")
                    }
                    if (!tmp.renameTo(target)) {
                        throw IOException("Failed to move temp bundle $tmp to $target")
                    }
                }
            } finally {
                if (tmp.exists()) tmp.delete()
            }
            Unit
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
            !file.exists() || file.delete()
        }
    }

    override suspend fun hasBundle(extensionId: String): Boolean = lockFor(extensionId).withLock {
        withContext(Dispatchers.IO) {
            bundleFile(extensionId).isFile
        }
    }
}
