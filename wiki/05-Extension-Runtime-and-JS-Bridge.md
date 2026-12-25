# 05. Extension Runtime & JS Bridge

Each loaded extension runs inside its own isolated `ManaQuickJsRuntime` backed by `QuickJs.create(Dispatchers.Default)`.

## Key Runtime Details

- **Top-Level `await`:** Async `Target` methods are invoked via `await globalThis.__manaCall(method, argsJson)` with `asModule = false`, so QuickJS suspends the Kotlin coroutine until the JS `Promise` settles.
- **Cancellable Timers:** `setTimeout`, `clearTimeout`, `setInterval`, and `clearInterval` are backed by Kotlin coroutine `Job`s (`__manaTimerNative`). Calling `clearTimeout(id)` immediately cancels the underlying Kotlin `Job` so cleared HTTP deadline timers do not block `evaluate()`.
- **Serialized Calls:** A `Mutex` guards `QuickJs` evaluations per runtime instance to keep QuickJS single-context access safe across coroutines.
- **Resource Cleanup:** `ManaExtension.close()` cancels pending timer jobs, clears cached HTTP bodies and active `OkHttp` calls, and closes the `QuickJs` engine.
