package app.homeweather

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class HttpError(val code: Int) : IOException("HTTP $code")

enum class LoadError { NETWORK, NO_STATION }

/** All network access goes to one host: Bright Sky, which serves DWD open data. */
object Api {
    var base = "https://api.brightsky.dev"

    fun get(path: String, params: Map<String, String>): String {
        val q = params.entries.joinToString("&") { it.key + "=" + URLEncoder.encode(it.value, "UTF-8") }
        val c = URL("$base/$path?$q").openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000; c.readTimeout = 30_000
            c.setRequestProperty("Accept", "application/json")
            if (c.responseCode != 200) throw HttpError(c.responseCode)
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    // Three decimals is about 100 m: precise enough for weather, without sending an exact address.
    fun pos(p: Place) = mapOf("lat" to String.format(Locale.ROOT, "%.3f", p.lat), "lon" to String.format(Locale.ROOT, "%.3f", p.lon))
}

class Prefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    var place: Place?
        get() = p.getString("place", null)?.let { JSONObject(it) }?.let { Place(it.getString("n"), it.getDouble("a"), it.getDouble("o")) }
        set(v) = p.edit().putString("place", v?.let { JSONObject().put("n", it.name).put("a", it.lat).put("o", it.lon).toString() }).apply()
    var alertLevel: Int get() = p.getInt("alertLevel", 1); set(v) = p.edit().putInt("alertLevel", v).apply()
    var officialOn: Boolean get() = p.getBoolean("officialOn", true); set(v) = p.edit().putBoolean("officialOn", v).apply()
    var snowOn: Boolean get() = p.getBoolean("snowOn", true); set(v) = p.edit().putBoolean("snowOn", v).apply()
    var snowCm: Int get() = p.getInt("snowCm", 5); set(v) = p.edit().putInt("snowCm", v).apply()
    var lastCheck: Long get() = p.getLong("lastCheck", 0); set(v) = p.edit().putLong("lastCheck", v).apply()
    var lastSnowAt: Long get() = p.getLong("lastSnowAt", 0); set(v) = p.edit().putLong("lastSnowAt", v).apply()
    var lastSnowCm: Double get() = p.getFloat("lastSnowCm", 0f).toDouble(); set(v) = p.edit().putFloat("lastSnowCm", v.toFloat()).apply()
    var seen: List<String>
        get() = p.getString("seen", "")!!.split("\n").filter { it.isNotEmpty() }
        set(v) = p.edit().putString("seen", v.takeLast(60).joinToString("\n")).apply()
}

object Repo {
    val snapshot = MutableStateFlow<Snapshot?>(null)
    val error = MutableStateFlow<LoadError?>(null)
    val loading = MutableStateFlow(false)
    private val lock = Mutex()

    private fun file(ctx: Context) = File(ctx.filesDir, "snapshot.json")
    private fun german() = Locale.getDefault().language == "de"

    fun loadCached(ctx: Context): Snapshot? {
        snapshot.value?.let { return it }
        return runCatching { parse(JSONObject(file(ctx).readText())) }.getOrNull()
            ?.takeIf { it.place == Prefs(ctx).place }?.also { snapshot.value = it }
    }

    private fun parse(o: JSONObject) = Snapshot(
        Place(o.getString("name"), o.getDouble("lat"), o.getDouble("lon")), Instant.ofEpochMilli(o.getLong("at")),
        o.optString("current").takeIf { it.isNotEmpty() }?.let { runCatching { Parse.current(it) }.getOrNull() },
        Parse.hours(o.getString("weather")),
        o.optString("alerts").takeIf { it.isNotEmpty() }?.let { Parse.alerts(it, german()) } ?: emptyList(),
        AlertState.valueOf(o.getString("alertState")),
    )

    fun clear(ctx: Context) { snapshot.value = null; file(ctx).delete() }

    /** Returns true if new weather was loaded. */
    suspend fun refresh(ctx: Context): Boolean = lock.withLock {
        val place = Prefs(ctx).place ?: return false
        loading.value = true
        try {
            withContext(Dispatchers.IO) {
                val zone = ZoneId.systemDefault()
                val today = LocalDate.now(zone)
                fun day(d: LocalDate) = d.atStartOfDay(zone).toOffsetDateTime().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                val pos = Api.pos(place)
                val weather = Api.get("weather", pos + mapOf("date" to day(today), "last_date" to day(today.plusDays(10))))
                val current = runCatching { Api.get("current_weather", pos) }.getOrNull()
                var state = AlertState.OK
                val alerts = try { Api.get("alerts", pos).also { Parse.alerts(it, true) } } catch (e: Exception) {
                    state = if (e is HttpError && e.code == 404) AlertState.UNCOVERED else AlertState.FAILED
                    null
                }
                val o = JSONObject().put("name", place.name).put("lat", place.lat).put("lon", place.lon).put("at", System.currentTimeMillis())
                    .put("weather", weather).put("current", current ?: "").put("alerts", alerts ?: "").put("alertState", state.name)
                var snap = parse(o)
                if (snap.hours.isEmpty()) throw HttpError(404)
                // A failed warnings request must not hide warnings that are already known.
                if (state == AlertState.FAILED) snapshot.value?.takeIf { it.place == place }?.let { snap = snap.copy(alerts = it.alerts) }
                if (Prefs(ctx).place == place) {
                    val tmp = File(ctx.filesDir, "snapshot.tmp")
                    tmp.writeText(o.toString()); tmp.renameTo(file(ctx))
                    snapshot.value = snap
                }
            }
            error.value = null
            true
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            Log.w("Weather", "refresh failed", e)
            error.value = if (e is HttpError && e.code == 404) LoadError.NO_STATION else LoadError.NETWORK
            false
        } finally { loading.value = false }
    }
}
