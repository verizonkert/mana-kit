package io.github.manakit

import io.github.manakit.store.InMemoryManaStore
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManaStoreTest {
    @Test
    fun `typed accessors return null for falsy values while get preserves them`() = runTest {
        val store = InMemoryManaStore()
        store.set("emptyStr", JsonPrimitive(""))
        store.set("falseBool", JsonPrimitive(false))
        store.set("zeroNum", JsonPrimitive(0))
        store.set("arr", JsonArray(listOf(JsonPrimitive("a"), JsonPrimitive("b"))))

        assertEquals(JsonPrimitive(""), store.get("emptyStr"))
        assertNull(store.string("emptyStr"))

        assertEquals(JsonPrimitive(false), store.get("falseBool"))
        assertNull(store.boolean("falseBool"))

        assertEquals(JsonPrimitive(0), store.get("zeroNum"))
        assertNull(store.number("zeroNum"))

        assertEquals(listOf("a", "b"), store.stringArray("arr"))
    }

    @Test(expected = IllegalStateException::class)
    fun `typed accessor throws on type mismatch`() = runTest {
        val store = InMemoryManaStore()
        store.set("num", JsonPrimitive(42))
        store.string("num")
    }
}
