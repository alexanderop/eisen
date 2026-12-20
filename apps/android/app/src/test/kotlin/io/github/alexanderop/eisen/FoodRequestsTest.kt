package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.feature.food.ProductAnswer
import io.github.alexanderop.eisen.feature.food.SearchAnswer
import io.github.alexanderop.eisen.feature.food.platform.FoodRequests
import io.github.alexanderop.eisen.feature.food.platform.cancellableGet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The runtime's side of #3: one search job at a time, cancelled when it is superseded or the search is dismissed, and
 * barcode lookups that never wait behind a search. The transports are controlled fakes: a slow search holds a real
 * thread until the test lets it go, the way a stalled HTTP read does.
 */
class FoodRequestsTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val release = ConcurrentHashMap<String, CountDownLatch>()
    private val started = ConcurrentHashMap<String, CountDownLatch>()
    private val cancelled = CountDownLatch(1)
    private val answers = CopyOnWriteArrayList<Pair<String, SearchAnswer>>()

    private fun gate(map: ConcurrentHashMap<String, CountDownLatch>, query: String) = map.getOrPut(query) { CountDownLatch(1) }

    /** A search for "slow…" blocks its thread until released; any other answers at once. */
    private val requests = FoodRequests(
        scope,
        find = { query ->
            gate(started, query).countDown()
            if (query.startsWith("slow")) {
                try {
                    runInterruptible { gate(release, query).await() }
                } catch (stop: CancellationException) {
                    cancelled.countDown()
                    throw stop
                }
            }
            SearchAnswer.Found(emptyList())
        },
        lookUp = { ProductAnswer.NotFound },
    )

    @After fun stop() {
        release.values.forEach { it.countDown() }
        scope.cancel()
    }

    private fun search(request: String, query: String, done: CountDownLatch? = null) =
        requests.search(request, query) { answers += request to it; done?.countDown() }

    private fun CountDownLatch.waited() = await(5, TimeUnit.SECONDS)

    @Test fun `a new search answers while the one it replaced still hangs, and the old one is cancelled without an answer`() {
        search("r1", "slow milk")
        assertTrue(gate(started, "slow milk").waited())
        val done = CountDownLatch(1)
        search("r2", "oats", done)
        assertTrue("the new search waited for the old one", done.waited())
        assertEquals(listOf("r2" to SearchAnswer.Found(emptyList())), answers.toList())
        // The catch runs as the job ends: from here on its answer can no longer come.
        assertTrue(cancelled.waited())
        assertEquals("a cancelled search must not answer, not even as offline", listOf("r2"), answers.map { it.first })
    }

    @Test fun `a barcode lookup answers while a search hangs, and the search goes on`() {
        val searched = CountDownLatch(1)
        search("r1", "slow skyr", searched)
        assertTrue(gate(started, "slow skyr").waited())
        val looked = CountDownLatch(1)
        requests.product("4337185761638") { looked.countDown() }
        assertTrue("the lookup waited for the search", looked.waited())
        requests.keep("r1")
        gate(release, "slow skyr").countDown()
        assertTrue(searched.waited())
        assertEquals(listOf("r1"), answers.map { it.first })
        assertEquals(1L, cancelled.count)
    }

    @Test fun `a dismissed search is cancelled and never answers`() {
        search("r1", "slow milk")
        assertTrue(gate(started, "slow milk").waited())
        requests.keep(null)
        assertTrue(cancelled.waited())
        assertTrue(answers.isEmpty())
    }

    @Test fun `keeping the request the model waits for leaves it running`() {
        val done = CountDownLatch(1)
        search("r1", "slow milk", done)
        assertTrue(gate(started, "slow milk").waited())
        requests.keep("r1")
        gate(release, "slow milk").countDown()
        assertTrue(done.waited())
        assertEquals(1L, cancelled.count)
    }

    // Cancellation has to reach the blocking read itself, or a stalled server keeps the thread and the socket.
    @Test fun `cancelling a get closes the connection of a server that never answers`() = runBlocking {
        ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1")).use { server ->
            val closed = CountDownLatch(1)
            val accepted = CountDownLatch(1)
            Thread {
                server.accept().use { socket ->
                    // Never answers. A read of -1 means the client hung up.
                    socket.getInputStream().let { input ->
                        if (input.read() != -1) accepted.countDown()
                        while (input.read() != -1) Unit
                    }
                    closed.countDown()
                }
            }.apply { isDaemon = true }.start()
            val connection = URI("http://127.0.0.1:${server.localPort}/search").toURL().openConnection() as HttpURLConnection
            connection.readTimeout = 60_000
            var answer: Pair<Int, String?>? = null
            val get = scope.launch { answer = cancellableGet(connection) }
            assertTrue(accepted.waited())
            val began = System.nanoTime()
            get.cancel()
            withTimeout(2_000) { get.join() }
            assertTrue("the cancelled get kept the connection open", closed.waited())
            assertEquals("a cancelled get gives no answer, so no offline error", null, answer)
            assertTrue(System.nanoTime() - began < TimeUnit.SECONDS.toNanos(5))
        }
    }
}
