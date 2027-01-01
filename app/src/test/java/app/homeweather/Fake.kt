package app.homeweather

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.zip.DeflaterOutputStream
import kotlin.math.*

/** A local stand-in for the Bright Sky API, with the same response format. */
class Fake(val now: Instant = Instant.now()) {
    var alertStatus = 200
    var weatherStatus = 200
    val requests = mutableListOf<String>()
    private val server = java.net.ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1"))
    val url get() = "http://127.0.0.1:${server.localPort}"

    init {
        kotlin.concurrent.thread(isDaemon = true) {
            while (!server.isClosed) {
                val s = runCatching { server.accept() }.getOrNull() ?: break
                kotlin.concurrent.thread(isDaemon = true) { runCatching { s.use(::answer) } }
            }
        }
    }

    private fun answer(s: java.net.Socket) {
        val r = s.getInputStream().bufferedReader()
        val target = r.readLine().split(" ")[1]
        while (!r.readLine().isNullOrEmpty()) { /* headers */ }
        synchronized(requests) { requests += target }
        val (code, body) = when (target.substringBefore("?")) {
            "/weather" -> weatherStatus to weather()
            "/current_weather" -> 200 to """{"weather":{"source_id":1,"timestamp":"${now.truncatedTo(ChronoUnit.HOURS)}","temperature":1.4,"condition":"dry","icon":"cloudy","precipitation_60":0,"relative_humidity":86,"wind_speed_10":14.2,"wind_gust_speed_10":31.0,"wind_speed_60":null},"sources":[]}"""
            "/alerts" -> alertStatus to alerts()
            "/radar" -> 200 to radar(java.net.URLDecoder.decode(target.substringAfter("?"), "UTF-8"))
            else -> 404 to "{}"
        }
        val b = body.toByteArray()
        s.getOutputStream().run { write("HTTP/1.1 $code X\r\nContent-Length: ${b.size}\r\nConnection: close\r\n\r\n".toByteArray()); write(b); flush() }
    }
    fun stop() = server.close()

    fun weather(): String {
        val start = now.truncatedTo(ChronoUnit.DAYS).minus(1, ChronoUnit.HOURS)
        val a = JSONArray()
        for (i in 0..240) {
            val t = start.plus(i.toLong(), ChronoUnit.HOURS)
            val rel = ChronoUnit.HOURS.between(now, t)
            val snow = rel in 5..13
            val rain = rel in 60..68
            a.put(JSONObject().put("timestamp", "$t").put("source_id", 1).put("temperature", if (snow) -1.0 else 3 + 4 * sin(i / 24.0 * 2 * PI - 2) + i / 60.0)
                .put("precipitation", if (snow) 0.9 else if (rain) 1.3 else 0.0).put("precipitation_probability", if (snow) 85 else if (rain) 70 else if (rel < 0) JSONObject.NULL else 4)
                .put("condition", if (snow) "snow" else if (rain) "rain" else "dry").put("icon", if (snow) "snow" else if (rain) "rain" else if (i % 24 in 7..17) "partly-cloudy-day" else "clear-night")
                .put("wind_speed", 12.0).put("wind_gust_speed", 25.0).put("relative_humidity", JSONObject.NULL))
        }
        return JSONObject().put("weather", a).put("sources", JSONArray()).toString()
    }

    fun alert(sev: String, code: Int, en: String, de: String, from: Long, status: String = "actual", type: String = "prepare") = JSONObject()
        .put("id", code).put("alert_id", "2.49.$code").put("status", status).put("effective", "$now").put("onset", "${now.plusSeconds(from * 3600)}").put("expires", "${now.plusSeconds((from + 9) * 3600)}")
        .put("severity", sev).put("response_type", type).put("event_code", code).put("event_en", en).put("event_de", de)
        .put("headline_en", "Official WARNING of ${en.uppercase()}").put("headline_de", "Amtliche WARNUNG vor $de")
        .put("description_en", "There is a risk of $en (level 1 of 4). Amount: 5-10 cm.").put("description_de", "Es tritt $de auf.").put("instruction_en", JSONObject.NULL).put("instruction_de", JSONObject.NULL)

    var alertList = listOf(alert("minor", 71, "snowfall", "SCHNEEFALL", 5), alert("minor", 51, "wind gusts", "WINDBÖEN", 1), alert("moderate", 52, "squalls", "STURMBÖEN", 8), alert("extreme", 98, "test", "TESTWARNUNG", 0, status = "test"))
    fun alerts() = JSONObject().put("alerts", JSONArray(alertList)).put("location", JSONObject()).toString()

    fun radar(query: String): String {
        val q = query.split("&").associate { it.substringBefore("=") to it.substringAfter("=") }
        val from = Instant.parse(q["date"]); val to = Instant.parse(q["last_date"])
        val o = JSONObject()
        var box = intArrayOf(0, 0, 1199, 1099)
        q["lat"]?.let {
            val (x, y) = Grid.xy(it.toDouble(), q["lon"]!!.toDouble()); val d = q["distance"]!!.toInt() / 1000
            box = intArrayOf(max(y.roundToInt() - d, 0), max(x.roundToInt() - d, 0), min(y.roundToInt() + d, 1199), min(x.roundToInt() + d, 1099))
            o.put("bbox", JSONArray(box.toList()))
        }
        val a = JSONArray()
        var t = Instant.ofEpochSecond((from.epochSecond + 299) / 300 * 300)
        while (t <= to) {
            val w = box[3] - box[1] + 1; val h = box[2] - box[0] + 1
            val buf = ByteBuffer.allocate(w * h * 2).order(ByteOrder.LITTLE_ENDIAN)
            val k = (t.epochSecond - now.epochSecond) / 300.0
            for (y in box[0]..box[2]) for (x in box[1]..box[3]) {
                // A rain band that moves east 5 km per frame and reaches Berlin (783, 416) about an hour from now
                val dist = abs(x - (700 + k * 5) + (y - 416) * 0.35 + 14 * sin(y / 23.0))
                buf.putShort(max(0.0, 160 * exp(-dist * dist / 900) * (0.6 + 0.4 * sin(x / 9.0) * cos(y / 11.0)) - 6).toInt().toShort())
            }
            val bytes = ByteArrayOutputStream().also { b -> DeflaterOutputStream(b).use { it.write(buf.array()) } }.toByteArray()
            val scan = minOf(t, now)
            a.put(JSONObject().put("timestamp", "$t").put("source", "RADOLAN::RV::$scan").put("precipitation_5", Base64.getEncoder().encodeToString(bytes)))
            t = t.plusSeconds(300)
        }
        return o.put("radar", a).put("geometry", JSONObject()).toString()
    }
}
