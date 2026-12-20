package io.github.alexanderop.eisen.feature.food.platform

import android.content.Context
import android.util.Log
import io.github.alexanderop.eisen.BuildConfig
import io.github.alexanderop.eisen.feature.food.fullProduct
import io.github.alexanderop.eisen.feature.food.ProductAnswer
import io.github.alexanderop.eisen.feature.food.SEARCH_PAGE_SIZE
import io.github.alexanderop.eisen.feature.food.SearchAnswer
import io.github.alexanderop.eisen.feature.food.countryTag
import io.github.alexanderop.eisen.feature.food.productAnswer
import io.github.alexanderop.eisen.feature.food.searchAnswer
import io.github.alexanderop.eisen.feature.food.searchFields
import io.github.alexanderop.eisen.feature.food.searchLangs
import io.github.alexanderop.eisen.feature.food.searchQuery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

/**
 * The requests to Open Food Facts: a product by its barcode, and a search. Plain `HttpURLConnection` on
 * `Dispatchers.IO`, cancellable ([cancellableGet]); the jobs belong to [FoodRequests], which the runtime holds, so a
 * slow search never delays a barcode lookup. What the answer means is decided in `feature/food` (pure), and
 * whether a request may go at all (the rate limits) in `update`. Nothing but the barcode or the typed search
 * leaves the phone, and the User-Agent names the app as their terms ask, never a person.
 *
 * Debug builds answer from the app's `files/off/` when that folder exists (`product/<barcode>.json`,
 * `search/<query>.json`; a file that is missing is no network), so a journey needs neither the internet nor
 * a camera. Release builds never look there.
 */
object OpenFoodFactsClient {
    private const val BASE = "https://world.openfoodfacts.org"
    private const val SEARCH = "https://search.openfoodfacts.org/search"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    /** `AppName/Version (contact)`, the form Open Food Facts asks for, with the project's page as the contact. */
    val USER_AGENT = "Eisen/${BuildConfig.VERSION_NAME} (Android; https://github.com/alexanderop/eisen)"

    /** The runtime's jobs for these requests. Each call makes a new set, so the runtime decides when one ends. */
    fun requests(context: Context): FoodRequests =
        FoodRequests(CoroutineScope(SupervisorJob() + Dispatchers.IO), { search(context, it) }, { fetch(context, it).first },
            details = { code, online ->
                val store = ProductFiles(context.filesDir)
                store.read(code) ?: if (online) fetch(context, code).second else null
            })

    private suspend fun fetch(context: Context, barcode: String): Pair<ProductAnswer, String?> {
        val (status, body) = local(context, "product", barcode) ?: get("$BASE/api/v2/product/$barcode")
        val details = fullProduct(barcode, status, body)
        if (details != null) ProductFiles(context.filesDir).save(barcode, details)
        return productAnswer(barcode, status, body, Locale.getDefault().language) to details
    }

    /**
     * Search-a-licious, the full-text search Open Food Facts documents for it: the phone's language first, and only
     * products sold in the phone's country (Germany for a phone set to Germany).
     */
    private suspend fun search(context: Context, query: String): SearchAnswer {
        val locale = Locale.getDefault()
        val lang = locale.language
        val country = runCatching { Locale.Builder().setRegion(locale.country).build().getDisplayCountry(Locale.ENGLISH) }.getOrNull()?.let(::countryTag)
        fun encode(value: String) = URLEncoder.encode(value, Charsets.UTF_8)
        val url = "$SEARCH?q=${encode(searchQuery(query, country))}&langs=${encode(searchLangs(lang))}&page_size=$SEARCH_PAGE_SIZE&fields=${encode(searchFields(lang))}"
        val (status, body) = local(context, "search", query.trim().lowercase()) ?: get(url)
        return searchAnswer(status, body, lang)
    }

    /** The status and the body, 0 and null when there was no answer. A cancelled caller closes the connection. */
    private suspend fun get(url: String): Pair<Int, String?> {
        val connection = runCatching {
            (URI(url).toURL().openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
        }.getOrNull() ?: return 0 to null
        return cancellableGet(connection) { Log.i(TAG, it) }
    }

    /** A debug build's answer from `files/off/<kind>/<key>.json`; null when the folder is not there (the network then). */
    private suspend fun local(context: Context, kind: String, key: String): Pair<Int, String?>? = withContext(Dispatchers.IO) { localNow(context, kind, key) }

    private fun localNow(context: Context, kind: String, key: String): Pair<Int, String?>? {
        if (!BuildConfig.DEBUG) return null
        val folder = File(context.filesDir, "off")
        if (!folder.isDirectory) return null
        val file = File(folder, "$kind/$key.json")
        Log.i(TAG, "answered $kind $key from files/off (${if (file.isFile) "found" else "missing: no network"})")
        return if (file.isFile) 200 to file.readText() else 0 to null
    }

    private const val TAG = "EisenFood"
}
