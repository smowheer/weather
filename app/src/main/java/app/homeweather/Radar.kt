package app.homeweather

import android.graphics.Bitmap
import android.util.Base64
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Instant
import java.util.zip.InflaterInputStream
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** The DWD "DE1200" radar grid: polar stereographic, 1 km cells, 1100 wide, 1200 high, origin at the top left. */
object Grid {
    const val W = 1100
    const val H = 1200
    private const val A = 6378137.0
    private const val B = 6356752.3142451802
    private val e = sqrt(1 - (B * B) / (A * A))

    private fun t(phi: Double): Double {
        val s = e * sin(phi)
        return tan(Math.PI / 4 - phi / 2) / ((1 - s) / (1 + s)).pow(e / 2)
    }

    fun xy(lat: Double, lon: Double): Pair<Double, Double> {
        val ts = Math.toRadians(60.0)
        val m = cos(ts) / sqrt(1 - (e * sin(ts)).pow(2))
        val rho = A * m * t(Math.toRadians(lat)) / t(ts)
        val l = Math.toRadians(lon - 10)
        val x = rho * sin(l) + 543196.83521776402
        val y = -rho * cos(l) + 3622588.8619310018
        return x / 1000 to -y / 1000
    }

    fun covers(lat: Double, lon: Double) = xy(lat, lon).let { (x, y) -> x > 0 && x < W - 1 && y > 0 && y < H - 1 }
}

class RadarFrame(val time: Instant, val forecast: Boolean, private val packed: ByteArray, val w: Int, val h: Int) {
    /** Values are 0.01 mm per 5 minutes. */
    fun values(): ShortArray {
        val raw = ByteArray(w * h * 2)
        DataInputStream(InflaterInputStream(ByteArrayInputStream(packed))).use { it.readFully(raw) }
        return ShortArray(w * h).also { ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(it) }
    }

    fun bitmap(): Bitmap {
        val v = values()
        return Bitmap.createBitmap(IntArray(v.size) { color(v[it] * MM_PER_HOUR) }, w, h, Bitmap.Config.ARGB_8888)
    }

    companion object {
        const val MM_PER_HOUR = 0.12
        val SCALE = listOf(0.1 to 0xB39BD7F5, 0.5 to 0xCC4FA8E8, 1.0 to 0xD91F6FD0, 2.5 to 0xE02EAD4B, 5.0 to 0xE6F2D21B, 10.0 to 0xEBF58A1F, 25.0 to 0xF0E0302B, 50.0 to 0xF5A21CAF)
        fun color(mmh: Double): Int = (SCALE.lastOrNull { mmh >= it.first }?.second ?: 0L).toInt()
    }
}

class RadarData(val left: Int, val top: Int, val frames: List<RadarFrame>) {
    /** Strongest rate in mm/h in the 3 x 3 km around a grid position, for each frame. */
    fun ratesAt(gx: Double, gy: Double): List<Pair<Instant, Double>> = frames.map { f ->
        val v = f.values()
        var best = 0
        val cx = Math.round(gx).toInt() - left; val cy = Math.round(gy).toInt() - top
        for (y in cy - 1..cy + 1) for (x in cx - 1..cx + 1) if (x in 0 until f.w && y in 0 until f.h) best = maxOf(best, v[y * f.w + x].toInt())
        f.time to best * RadarFrame.MM_PER_HOUR
    }

    companion object {
        const val NEAR_M = 200_000

        /** With [near] = null the whole grid is loaded. */
        fun load(near: Place?, distance: Int = NEAR_M, now: Instant = Instant.now(), pastMin: Long = 60): RadarData {
            val p = mapOf("date" to now.minusSeconds(pastMin * 60).toString(), "last_date" to now.plusSeconds(2 * 3600).toString(), "format" to "compressed")
            return parse(Api.get("radar", if (near == null) p else p + Api.pos(near) + ("distance" to "$distance")), now)
        }

        fun parse(json: String, now: Instant): RadarData {
            val o = JSONObject(json)
            val b = o.optJSONArray("bbox")
            val (top, left, bottom, right) = if (b == null) listOf(0, 0, Grid.H - 1, Grid.W - 1) else List(4) { b.getInt(it) }
            val arr = o.getJSONArray("radar")
            return RadarData(left, top, (0 until arr.length()).map { i ->
                val r = arr.getJSONObject(i)
                val t = Parse.instant(r.getString("timestamp"))
                // The source is "RADOLAN::RV::<time of the scan>": anything later than its scan is a forecast.
                val scan = runCatching { Parse.instant(r.getString("source").substringAfterLast("::")) }.getOrNull()
                RadarFrame(t, t > (scan ?: now), Base64.decode(r.getString("precipitation_5"), Base64.DEFAULT), right - left + 1, bottom - top + 1)
            }.sortedBy { it.time })
        }
    }
}

data class MapPlace(val name: String, val alt: String, val x: Float, val y: Float, val lat: Double, val lon: Double, val pop: Int, val german: Boolean)
class MapData(val states: List<FloatArray>, val borders: List<FloatArray>, val lakes: List<FloatArray>, val places: List<MapPlace>) {
    companion object {
        @Volatile private var cached: MapData? = null
        fun get(ctx: android.content.Context): MapData = cached ?: ctx.assets.open("map.json").bufferedReader().use { r ->
            val o = JSONObject(r.readText())
            fun lines(k: String) = o.getJSONArray(k).let { a -> (0 until a.length()).map { i -> a.getJSONArray(i).let { l -> FloatArray(l.length()) { l.getDouble(it).toFloat() } } } }
            val ps = o.getJSONArray("places")
            MapData(lines("states"), lines("borders"), lines("lakes"), (0 until ps.length()).map { i -> ps.getJSONObject(i).let {
                MapPlace(it.getString("n"), it.getString("e"), it.getDouble("x").toFloat(), it.getDouble("y").toFloat(), it.getDouble("lat"), it.getDouble("lon"), it.getInt("pop"), it.getString("c") == "DEU") } })
        }.also { cached = it }
    }
}
