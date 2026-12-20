package io.github.alexanderop.eisen.feature.food.platform

import io.github.alexanderop.eisen.feature.food.ProductAnswer
import io.github.alexanderop.eisen.feature.food.SearchAnswer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import java.net.HttpURLConnection
import kotlin.coroutines.resume

/**
 * The jobs of the requests to Open Food Facts, owned by the runtime (`Eisen`), which calls them on the main thread.
 *
 * - A search is one job at a time. It ends when its answer is dispatched, when [search] starts the next one, or when
 *   [keep] finds the model no longer waits for its request (the add screen closed, a new query, an answer arrived).
 *   A cancelled job never answers: no Offline for a search the lifter left behind. Its answer would be ignored anyway,
 *   since `searchAfter` matches answers by request.
 * - A barcode lookup is a job of its own, never cancelled and never queued behind a search.
 *
 * The transports are suspend functions, so cancellation reaches the request: the real one is [cancellableGet].
 */
class FoodRequests(
    private val scope: CoroutineScope,
    private val find: suspend (query: String) -> SearchAnswer,
    private val lookUp: suspend (barcode: String) -> ProductAnswer,
    private val details: suspend (String, Boolean) -> String? = { _, _ -> null },
) {
    private var current: Pair<String, Job>? = null

    /** Searches for [query] under [request], cancelling the search before it. [done] runs on a background thread. */
    fun search(request: String, query: String, done: (SearchAnswer) -> Unit) {
        current?.second?.cancel()
        current = request to scope.launch {
            val answer = find(query)
            ensureActive()
            done(answer)
        }
    }

    /** Cancels the running search unless it is the one with the id [request], the one the model waits for. */
    fun keep(request: String?) {
        val (running, job) = current ?: return
        if (running == request && job.isActive) return
        job.cancel()
        current = null
    }

    /** Ends every job, for good: the runtime starts over with new requests. */
    fun close() = scope.cancel()

    fun details(barcode: String, online: Boolean, done: (String?) -> Unit) {
        scope.launch { done(details.invoke(barcode, online)) }
    }

    /** Looks up [barcode]. [done] runs on a background thread. */
    fun product(barcode: String, done: (ProductAnswer) -> Unit) {
        scope.launch { done(lookUp(barcode)) }
    }
}

/**
 * The status and the body of a GET on [connection], 0 and null when there was no answer. Cancelling the caller returns
 * at once with no answer, and disconnects, which closes the socket under a blocked read. A cancel that comes before the
 * connection exists is caught right after connecting.
 */
suspend fun cancellableGet(connection: HttpURLConnection, log: (String) -> Unit = {}): Pair<Int, String?> =
    suspendCancellableCoroutine { waiting ->
        val io = Dispatchers.IO.asExecutor()
        // Off the cancelling thread, which is the main thread when the runtime cancels.
        waiting.invokeOnCancellation { io.execute { connection.disconnect() } }
        io.execute {
            val answer = try {
                connection.connect()
                if (!waiting.isActive) null else {
                    val status = connection.responseCode
                    val stream = if (status < 400) connection.inputStream else connection.errorStream
                    status to stream?.use { it.readBytes().decodeToString() }
                }
            } catch (error: IOException) {
                if (waiting.isActive) log("no answer from Open Food Facts: ${error.javaClass.simpleName}")
                0 to null
            } finally {
                connection.disconnect()
            }
            // After a cancel this is ignored.
            if (answer != null) waiting.resume(answer)
        }
    }
