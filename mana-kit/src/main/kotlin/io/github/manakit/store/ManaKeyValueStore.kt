package io.github.manakit.store

import android.content.SharedPreferences
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import java.util.concurrent.ConcurrentHashMap

/**
 * Key-value storage contract matching Mana's `ObjectStore` and `SecureStore` globals.
 *
 * Per Mana's runtime contract:
 * - [string], [boolean], and [number] return `null` for falsy values (`""`, `false`, `0`)
 *   as well as missing keys, and throw [IllegalStateException] on type mismatches.
 * - [get] returns the stored value as-is (including `""`, `false`, `0`).
 */
interface ManaKeyValueStore {
    suspend fun get(key: String): JsonElement?
    suspend fun set(key: String, value: JsonElement?)
    suspend fun remove(key: String)

    suspend fun string(key: String): String? {
        val value = get(key) ?: return null
        if (value is JsonNull) return null
        val prim = value as? JsonPrimitive
            ?: error("$key is not a string")
        if (!prim.isString) error("$key is not a string")
        return prim.content.ifEmpty { null }
    }

    suspend fun boolean(key: String): Boolean? {
        val value = get(key) ?: return null
        if (value is JsonNull) return null
        val prim = value as? JsonPrimitive
            ?: error("$key is not a boolean")
        if (prim.isString) error("$key is not a boolean")
        val bool = prim.booleanOrNull ?: error("$key is not a boolean")
        return if (bool) true else null
    }

    suspend fun number(key: String): Double? {
        val value = get(key) ?: return null
        if (value is JsonNull) return null
        val prim = value as? JsonPrimitive
            ?: error("$key is not a number")
        if (prim.isString) error("$key is not a number")
        val num = prim.doubleOrNull ?: error("$key is not a number")
        return if (num == 0.0) null else num
    }

    suspend fun stringArray(key: String): List<String>? {
        val value = get(key) ?: return null
        if (value is JsonNull) return null
        val array = value as? JsonArray
            ?: error("$key is not a string array")
        return array.map { element ->
            val prim = element as? JsonPrimitive
            if (prim == null || !prim.isString) {
                error("$key is not a string array")
            }
            prim.content
        }
    }
}

interface ManaStoreFactory {
    fun createObjectStore(extensionId: String): ManaKeyValueStore
    fun createSecureStore(extensionId: String): ManaKeyValueStore
}

class InMemoryManaStore(
    initial: Map<String, JsonElement> = emptyMap(),
) : ManaKeyValueStore {
    private val map = ConcurrentHashMap<String, JsonElement>(initial)

    override suspend fun get(key: String): JsonElement? = map[key]

    override suspend fun set(key: String, value: JsonElement?) {
        if (value == null || value is JsonNull) {
            map.remove(key)
        } else {
            map[key] = value
        }
    }

    override suspend fun remove(key: String) {
        map.remove(key)
    }

    companion object {
        fun ofStrings(entries: Map<String, String>): InMemoryManaStore =
            InMemoryManaStore(entries.mapValues { JsonPrimitive(it.value) })
    }
}

class InMemoryManaStoreFactory : ManaStoreFactory {
    private val objectStores = ConcurrentHashMap<String, InMemoryManaStore>()
    private val secureStores = ConcurrentHashMap<String, InMemoryManaStore>()

    override fun createObjectStore(extensionId: String): ManaKeyValueStore =
        objectStores.getOrPut(extensionId) { InMemoryManaStore() }

    override fun createSecureStore(extensionId: String): ManaKeyValueStore =
        secureStores.getOrPut(extensionId) { InMemoryManaStore() }
}

/**
 * Android [SharedPreferences]-backed [ManaKeyValueStore].
 * Pass an `EncryptedSharedPreferences` instance for `SecureStore`.
 */
class SharedPreferencesManaStore(
    private val prefs: SharedPreferences,
    private val json: Json = Json,
) : ManaKeyValueStore {
    override suspend fun get(key: String): JsonElement? {
        val raw = prefs.getString(key, null) ?: return null
        return json.parseToJsonElement(raw)
    }

    override suspend fun set(key: String, value: JsonElement?) {
        prefs.edit().apply {
            if (value == null || value is JsonNull) {
                remove(key)
            } else {
                putString(key, json.encodeToString(JsonElement.serializer(), value))
            }
        }.apply()
    }

    override suspend fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }
}
