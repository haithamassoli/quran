package android.os

/** For the host tests, which find it before the one of the host's android.jar: what was put off runs when they say so. */
internal class Handler(
    @Suppress("unused") looper: Looper?,
) {
    init {
        all += this
    }

    private val waiting = mutableListOf<Runnable>()

    fun runAll() = waiting.toList().also { waiting.clear() }.forEach(Runnable::run)

    fun post(task: Runnable) = waiting.add(task)

    fun postDelayed(
        task: Runnable,
        @Suppress("unused") millis: Long,
    ) = waiting.add(task)

    fun removeCallbacksAndMessages(
        @Suppress("unused") token: Any?,
    ) = waiting.clear()

    companion object {
        val all = mutableListOf<Handler>()
    }
}
