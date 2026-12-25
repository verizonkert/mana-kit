package io.github.manakit

import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.binding.asyncFunction
import com.dokar.quickjs.binding.define
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickJsSmokeTest {
    @Test(timeout = 10_000)
    fun `asyncFunction and top-level await work in quickjs-kt`() = runBlocking {
        val qjs = QuickJs.create(Dispatchers.Default)
        try {
            qjs.define("host") {
                asyncFunction("ping") { args ->
                    delay(10)
                    "pong:" + args.firstOrNull()
                }
            }
            val result = qjs.evaluate<String>(
                """
                const r = await host.ping("hello");
                r;
                """.trimIndent()
            )
            assertEquals("pong:hello", result)
        } finally {
            qjs.close()
        }
    }
}
