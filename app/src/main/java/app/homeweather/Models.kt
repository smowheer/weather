package app.homeweather

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import kotlin.math.max

data class Place(val name: String, val lat: Double, val lon: Double)

data class Hour(
    val time: Instant, val temp: Double?, val precip: Double, val pop: Int?,
    val condition: String?, val icon: String?, val wind: Double?, val gust: Double?, val humidity: Int?,
)

data class Alert(
    val id: String, val severity: String, val event: String, val eventDe: String, val headline: String,
    val description: String, val instruction: String?, val onset: Instant, val expires: Instant?,
) {
    val level get() = LEVELS.indexOf(severity).coerceAtLeast(0)
    /** Snow and ice always matter to this app, whatever their official level. */
    val wintry get() = Regex("SCHNEE|GLÄTTE|GLATTEIS|GLATT").containsMatchIn(eventDe.uppercase())

    companion object { val LEVELS = listOf("minor", "moderate", "severe", "extreme") }
}

enum class AlertState { OK, FAILED, UNCOVERED }

data class Snapshot(
    val place: Place, val fetchedAt: Instant, val current: Hour?, val hours: List<Hour>,
    val alerts: List<Alert>, val alertState: AlertState,
) {
    /** The measured value if it is recent, otherwise the forecast for this hour. */
    fun now(at: Instant = Instant.now()): Hour? {
        val hour = hours.lastOrNull { it.time <= at } ?: hours.firstOrNull()
        val c = current?.takeIf { it.time > at.minusSeconds(2 * 3600) } ?: return hour
        return c.copy(temp = c.temp ?: hour?.temp, icon = c.icon ?: hour?.icon, wind = c.wind ?: hour?.wind, gust = c.gust ?: hour?.gust, humidity = c.humidity ?: hour?.humidity)
    }
    fun upcoming(at: Instant = Instant.now()) = hours.filter { it.time > at }
    fun activeAlerts(at: Instant = Instant.now()) =
        alerts.filter { it.expires == null || it.expires > at }.sortedWith(compareByDescending<Alert> { it.level }.thenBy { it.onset })
}

data class Day(val date: LocalDate, val min: Double, val max: Double, val precip: Double, val snow: Double, val pop: Int?, val icon: String)

data class SnowOutlook(val cm: Double, val from: Instant)

object Logic {
    /**
     * Rough fresh snow in cm for the hour that ends at [h]. The source gives only melted precipitation (mm),
     * so this uses the common rule of 1 mm of water = 1 cm of snow, and less when it is wet.
     */
    fun snowCm(h: Hour): Double {
        val t = h.temp
        val ratio = when (h.condition) {
            "snow" -> if (t == null || t <= 0.5) 1.0 else if (t <= 1.5) 0.6 else 0.2
            "sleet" -> if (t != null && t <= 1.0) 0.3 else 0.0
            else -> 0.0
        }
        return h.precip * ratio
    }

    fun snowOutlook(hours: List<Hour>, at: Instant, spanHours: Long = 24): SnowOutlook? {
        val snowy = hours.filter { it.time > at && it.time <= at.plusSeconds(spanHours * 3600) && snowCm(it) > 0 }
        if (snowy.isEmpty()) return null
        // Precipitation covers the 60 minutes before the timestamp.
        return SnowOutlook(snowy.sumOf(::snowCm), maxOf(at, snowy.first().time.minusSeconds(3600)))
    }

    private val rank = listOf("thunderstorm", "hail", "snow", "sleet", "rain", "fog", "wind")

    fun days(hours: List<Hour>, zone: ZoneId): List<Day> {
        // Rain that fell from 23:00 to 24:00 is stamped 00:00, so sums are grouped by the start of each hour.
        val sums = hours.groupBy { it.time.minusSeconds(3600).atZone(zone).toLocalDate() }
        return hours.groupBy { it.time.atZone(zone).toLocalDate() }.toSortedMap().mapNotNull { (date, hs) ->
            val temps = hs.mapNotNull { it.temp }
            if (temps.isEmpty() || hs.size < 12) return@mapNotNull null
            val fallen = sums[date].orEmpty()
            Day(date, temps.min(), temps.max(), fallen.sumOf { it.precip }, fallen.sumOf(::snowCm), hs.mapNotNull { it.pop }.maxOrNull(), dayIcon(hs, zone, fallen.sumOf { it.precip }, fallen.sumOf(::snowCm)))
        }
    }

    private fun dayIcon(hs: List<Hour>, zone: ZoneId, precip: Double, snow: Double): String {
        val day = hs.filter { it.time.atZone(zone).hour in 7..20 }.ifEmpty { hs }
        val icons = day.mapNotNull { it.icon }
        rank.firstOrNull { r -> icons.count { it == r } >= if (r == "thunderstorm" || r == "hail") 1 else 3 }?.let { return it }
        // Light but long-lasting snow or rain has a plain cloud as its hourly icon, yet it matters for the day.
        if (snow >= 1) return "snow"
        if (precip >= 2) return "rain"
        val sky = icons.map { it.replace("-night", "-day") }.filter { it in setOf("clear-day", "partly-cloudy-day", "cloudy") }
        return sky.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: icons.firstOrNull() ?: "cloudy"
    }

    fun wantsAlert(a: Alert, minLevel: Int) = a.wintry || a.level >= minLevel

    /** Same event, level and start day counts as one: DWD reissues warnings often. */
    fun alertKey(a: Alert, zone: ZoneId) = "${a.eventDe}|${a.level}|${a.onset.atZone(zone).toLocalDate()}"

    /** At most one snow notification in 18 hours, unless the forecast has grown by 5 cm or more. */
    fun shouldNotifySnow(cm: Double, threshold: Int, lastAt: Long, lastCm: Double, nowMs: Long): Boolean {
        if (threshold <= 0 || cm < threshold) return false
        return nowMs - lastAt > 18 * 3600_000L || cm >= lastCm + 5
    }
}

object Parse {
    private fun JSONObject.num(k: String) = if (isNull(k)) null else optDouble(k).takeUnless { it.isNaN() }
    private fun JSONObject.str(k: String) = if (isNull(k)) null else optString(k)
    fun instant(s: String): Instant = OffsetDateTime.parse(s).toInstant()
    private fun <T> JSONArray.map(f: (JSONObject) -> T) = (0 until length()).map { f(getJSONObject(it)) }

    fun hours(json: String) = JSONObject(json).getJSONArray("weather").map { o ->
        Hour(instant(o.getString("timestamp")), o.num("temperature"), max(0.0, o.num("precipitation") ?: 0.0), o.num("precipitation_probability")?.toInt(),
            o.str("condition"), o.str("icon"), o.num("wind_speed"), o.num("wind_gust_speed"), o.num("relative_humidity")?.toInt())
    }.sortedBy { it.time }

    fun current(json: String): Hour = JSONObject(json).getJSONObject("weather").let { o ->
        Hour(instant(o.getString("timestamp")), o.num("temperature"), o.num("precipitation_60") ?: 0.0, null, o.str("condition"), o.str("icon"),
            o.num("wind_speed_10") ?: o.num("wind_speed_60"), o.num("wind_gust_speed_10") ?: o.num("wind_gust_speed_60"), o.num("relative_humidity")?.toInt())
    }

    fun alerts(json: String, german: Boolean): List<Alert> = JSONObject(json).getJSONArray("alerts").map { o ->
        fun loc(k: String) = o.str(k + if (german) "_de" else "_en") ?: o.str(k + "_de")
        if (o.optString("status") == "test" || o.optString("response_type") == "allclear") null
        else Alert(o.optString("alert_id"), o.str("severity") ?: "minor", loc("event") ?: "", o.str("event_de") ?: "", loc("headline") ?: "",
            loc("description") ?: "", loc("instruction"), instant(o.str("onset") ?: o.getString("effective")), o.str("expires")?.let(::instant))
    }.filterNotNull()
}
