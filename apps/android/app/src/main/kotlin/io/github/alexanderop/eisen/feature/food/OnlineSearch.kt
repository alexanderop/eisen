package io.github.alexanderop.eisen.feature.food

/** Why a request to Open Food Facts gave nothing: no network, or it asked to wait. */
enum class Failure { OFFLINE, BUSY }

/** The fewest letters a search of Open Food Facts is sent with. */
const val MIN_ONLINE_QUERY = 2

/**
 * The online part of the search on the add screen. One request per submit, never per keystroke. [searchAfter] is the one
 * place it changes.
 *
 *   ┌──────┐ Submit(q), new id r ┌─────────────────┐ Answer(r, Found)  ┌──────────────────┐
 *   │ Idle │ ──────────────────▶ │ Searching(q, r) │ ────────────────▶ │ Results(q, hits) │
 *   └──────┘                     └─────────────────┘ ───────┐          └──────────────────┘
 *      ▲  Results and Failed take another submit             │ Answer(r, Offline or Busy)
 *      │                                                     ▼
 *      └──── (the add screen opened again) ───────── Failed(q, why)
 *   A submit of the query being searched, of less than two letters, or an answer of another request: nothing.
 *   Over the rate limit a submit is Failed(q, BUSY) without a request.
 *
 * A query and a request are two identities on purpose. The query is what the lifter typed: "milk" can be asked for
 * twice, and both times it is the same text. The request is one trip to Open Food Facts: each submit that sends has its
 * own id. Matching an answer by its query let the answer of an earlier "milk" (milk, oats, milk) fill the later one.
 * Matched by its request, only the answer of the trip the screen waits for counts.
 */
sealed interface Online {
    data object Idle : Online

    /** Waiting for the answer of [request], sent for [query]. */
    data class Searching(val query: String, val request: String) : Online

    /** What was found, best first. A hit without its numbers is looked up by its barcode when it is picked. */
    data class Results(val query: String, val hits: List<SearchHit>) : Online

    data class Failed(val query: String, val why: Failure) : Online
}

/** What can happen to the online search. */
sealed interface SearchEvent {
    /** The lifter asked to search Open Food Facts for [query], as typed. */
    data class Submit(val query: String) : SearchEvent

    /** Open Food Facts answered the request with the id [request]. */
    data class Answer(val request: String, val answer: SearchAnswer) : SearchEvent
}

/** A search the runtime is to send: [query] under the id [request], which its answer carries back. */
data class SearchRequest(val request: String, val query: String)

/** The search after an event: what it shows, when requests went within the last minute, and a request to send, if any. */
data class SearchStep(val online: Online, val sent: List<Long>, val request: SearchRequest? = null)

/**
 * The online search after [event]. It reads only what it needs: what it shows ([online]), when the last requests went
 * ([sent], for the rate limit), the time and a source of new request ids. [newRequest] is called only when a request
 * goes, so ids come from the runtime and this stays pure. When nothing changes, [online] and [sent] come back as they were.
 */
fun searchAfter(online: Online, sent: List<Long>, event: SearchEvent, now: Long, newRequest: () -> String): SearchStep {
    val same = SearchStep(online, sent)
    return when (event) {
        is SearchEvent.Submit -> {
            val query = event.query.trim()
            when {
                query.length < MIN_ONLINE_QUERY -> same
                online is Online.Searching && online.query == query -> same
                !underLimit(sent, now, SEARCH_REQUESTS_PER_MINUTE) -> SearchStep(Online.Failed(query, Failure.BUSY), sent)
                else -> {
                    val request = newRequest()
                    SearchStep(Online.Searching(query, request), withRequest(sent, now), SearchRequest(request, query))
                }
            }
        }
        is SearchEvent.Answer -> {
            if (online !is Online.Searching || online.request != event.request) return same
            val shown = when (val answer = event.answer) {
                is SearchAnswer.Found -> Online.Results(online.query, answer.hits.map { hit -> hit.copy(food = hit.food?.let(::foodWithin)) })
                SearchAnswer.Offline -> Online.Failed(online.query, Failure.OFFLINE)
                SearchAnswer.Busy -> Online.Failed(online.query, Failure.BUSY)
            }
            SearchStep(shown, sent)
        }
    }
}
