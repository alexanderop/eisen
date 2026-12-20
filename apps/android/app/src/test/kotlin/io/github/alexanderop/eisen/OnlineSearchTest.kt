package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.feature.food.Failure
import io.github.alexanderop.eisen.feature.food.Food
import io.github.alexanderop.eisen.feature.food.FoodSource
import io.github.alexanderop.eisen.feature.food.MAX_KCAL_PER_100
import io.github.alexanderop.eisen.feature.food.Online
import io.github.alexanderop.eisen.feature.food.SEARCH_REQUESTS_PER_MINUTE
import io.github.alexanderop.eisen.feature.food.SearchAnswer
import io.github.alexanderop.eisen.feature.food.SearchEvent
import io.github.alexanderop.eisen.feature.food.SearchRequest
import io.github.alexanderop.eisen.feature.food.SearchStep
import io.github.alexanderop.eisen.feature.food.hitOf
import io.github.alexanderop.eisen.feature.food.searchAfter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * The online food search on its own: only what it reads (what it shows, when requests went, the clock and a new request
 * id), never the app's Model. The app's wiring of it is in `FoodUpdateTest`.
 */
class OnlineSearchTest {
    private val now = 1_000_000L
    private val milk = Food("off:4311501065525", "Milch", "Edeka", "4311501065525", kcal = 64.0, source = FoodSource.SCANNED)
    private val oats = Food("off:4337185761638", "Skyr", "K Classic", "4337185761638", kcal = 372.0, source = FoodSource.SCANNED)

    /** A search driven by events, with request ids r1, r2, ... in order. */
    private class Drive(var online: Online = Online.Idle, var sent: List<Long> = emptyList(), var last: SearchStep? = null) {
        private var ids = 0

        fun send(event: SearchEvent, now: Long = 1_000_000L): Drive {
            val step = searchAfter(online, sent, event, now) { "r${++ids}" }
            online = step.online
            sent = step.sent
            last = step
            return this
        }

        fun submit(query: String, now: Long = 1_000_000L) = send(SearchEvent.Submit(query), now)
        fun answer(request: String, answer: SearchAnswer) = send(SearchEvent.Answer(request, answer))
    }

    @Test fun `a submit sends one request with a new id, and only its answer is shown`() {
        val search = Drive().submit(" milk ")
        assertEquals(Online.Searching("milk", "r1"), search.online)
        assertEquals(SearchRequest("r1", "milk"), search.last!!.request)
        assertEquals(listOf(now), search.sent)
        search.answer("r1", SearchAnswer.Found(listOf(hitOf(milk))))
        assertEquals(Online.Results("milk", listOf(hitOf(milk))), search.online)
        assertNull(search.last!!.request)
    }

    // The bug of #2: milk, then oats, then milk again. The answer of the first milk must not fill the last one.
    @Test fun `milk, oats, milk - the answer of the first milk is stale for the last milk`() {
        val search = Drive().submit("milk").submit("oats").submit("milk")
        assertEquals(Online.Searching("milk", "r3"), search.online)
        val before = search.online
        search.answer("r1", SearchAnswer.Found(listOf(hitOf(oats))))
        assertSame(before, search.online)
        search.answer("r2", SearchAnswer.Found(listOf(hitOf(oats))))
        assertSame(before, search.online)
        search.answer("r3", SearchAnswer.Found(listOf(hitOf(milk))))
        assertEquals(Online.Results("milk", listOf(hitOf(milk))), search.online)
    }

    @Test fun `a stale failure changes nothing, the current one shows`() {
        val search = Drive().submit("milk").submit("oats")
        search.answer("r1", SearchAnswer.Offline)
        assertEquals(Online.Searching("oats", "r2"), search.online)
        search.answer("r1", SearchAnswer.Busy)
        assertEquals(Online.Searching("oats", "r2"), search.online)
        search.answer("r2", SearchAnswer.Offline)
        assertEquals(Online.Failed("oats", Failure.OFFLINE), search.online)
        assertEquals(Online.Failed("oats", Failure.BUSY), Drive().submit("oats").answer("r1", SearchAnswer.Busy).online)
    }

    @Test fun `an answer arrives once - a second answer of the same request changes nothing`() {
        val search = Drive().submit("milk").answer("r1", SearchAnswer.Found(listOf(hitOf(milk))))
        val shown = search.online
        search.answer("r1", SearchAnswer.Offline)
        assertSame(shown, search.online)
    }

    @Test fun `the same query submitted twice while it runs is one request`() {
        val search = Drive().submit("milk")
        val step = search.submit("milk ").last!!
        assertNull(step.request)
        assertEquals(Online.Searching("milk", "r1"), step.online)
        assertEquals(listOf(now), step.sent)
    }

    @Test fun `the same query submitted again after its answer is a new request, and the old id is stale`() {
        val search = Drive().submit("milk").answer("r1", SearchAnswer.Offline).submit("milk")
        assertEquals(Online.Searching("milk", "r2"), search.online)
        search.answer("r1", SearchAnswer.Found(listOf(hitOf(oats))))
        assertEquals(Online.Searching("milk", "r2"), search.online)
    }

    @Test fun `a query shorter than two letters sends nothing`() {
        val step = Drive().submit(" m ").last!!
        assertSame(Online.Idle, step.online)
        assertNull(step.request)
    }

    @Test fun `over the rate limit a submit fails as busy without a request or a new id`() {
        val full = List(SEARCH_REQUESTS_PER_MINUTE) { now - it }
        var asked = 0
        val step = searchAfter(Online.Idle, full, SearchEvent.Submit("milk"), now) { asked++; "never" }
        assertEquals(Online.Failed("milk", Failure.BUSY), step.online)
        assertNull(step.request)
        assertSame(full, step.sent)
        assertEquals(0, asked)
        // A minute later the oldest has left the window.
        assertEquals(SearchRequest("r", "milk"), searchAfter(Online.Idle, full, SearchEvent.Submit("milk"), now + 60_000) { "r" }.request)
    }

    @Test fun `an answer with no search running changes nothing`() {
        val failed = Online.Failed("milk", Failure.OFFLINE)
        assertSame(failed, searchAfter(failed, emptyList(), SearchEvent.Answer("r1", SearchAnswer.Busy), now) { "x" }.online)
        assertSame(Online.Idle, searchAfter(Online.Idle, emptyList(), SearchEvent.Answer("r1", SearchAnswer.Busy), now) { "x" }.online)
    }

    @Test fun `found foods are kept within the limits`() {
        val huge = milk.copy(kcal = 1e9)
        val shown = Drive().submit("milk").answer("r1", SearchAnswer.Found(listOf(hitOf(huge)))).online as Online.Results
        assertEquals(MAX_KCAL_PER_100, shown.hits.single().food!!.kcal, 0.0)
    }
}
