package app.clearsms.work

import android.os.Process
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.Executors

/**
 * Runs [block] with threads for sorting many messages at once. They run at
 * background priority, so an import never holds up what is on screen; with the
 * screen idle they get the processor to themselves.
 */
suspend fun <T> withBackgroundThreads(block: suspend (CoroutineDispatcher) -> T): T {
    val count = Runtime.getRuntime().availableProcessors().coerceIn(2, 6)
    val threads =
        Executors.newFixedThreadPool(count) { work ->
            Thread {
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                work.run()
            }
        }
    return threads.asCoroutineDispatcher().use { block(it) }
}
