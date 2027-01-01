package app.homeweather

import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlinx.coroutines.runBlocking
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

fun save(b: Bitmap, name: String) { File("build/shots").mkdirs(); File("build/shots/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-rDE-w400dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppTest {
    private val ctx: Context get() = RuntimeEnvironment.getApplication()
    private val berlin = Place("Berlin", 52.52, 13.405)
    private lateinit var fake: Fake
    private val nm get() = shadowOf(ctx.getSystemService(NotificationManager::class.java))

    @Before fun up() { fake = Fake(); Api.base = fake.url; Repo.clear(ctx); Prefs(ctx).place = berlin }
    @After fun down() { fake.stop(); Repo.clear(ctx) }
    private fun hour(t: Instant, temp: Double, p: Double, c: String?, icon: String = "cloudy") = Hour(t, temp, p, 50, c, icon, null, null, null)

    @Test fun projectionMatchesPyproj() {
        // Reference values from pyproj with the DWD DE1200 definition
        for ((ll, want) in listOf((52.52 to 13.405) to (783.5024 to 416.2597), (48.137 to 11.575) to (668.5331 to 935.7811), (54.32 to 10.13) to (551.9065 to 216.0722))) {
            val (x, y) = Grid.xy(ll.first, ll.second)
            assertEquals(want.first, x, 0.01); assertEquals(want.second, y, 0.01)
        }
        assertFalse(Grid.covers(40.4, -3.7))
    }

    @Test fun snowEstimate() {
        val t = Instant.parse("2027-01-01T00:00:00Z")
        val hs = (1..30).map { hour(t.plusSeconds(it * 3600L), if (it < 10) 4.0 else -1.0, 1.0, if (it < 10) "rain" else "snow") }
        val o = Logic.snowOutlook(hs, t)!!
        assertEquals(15.0, o.cm, 0.01) // hours 10 to 24
        assertEquals(t.plusSeconds(9 * 3600), o.from)
        assertNull(Logic.snowOutlook(hs.take(9), t))
    }

    @Test fun midnightRainBelongsToTheDayBefore() {
        val t = Instant.parse("2027-01-01T00:00:00Z")
        val hs = (0..47).map { hour(t.plusSeconds(it * 3600L), 1.0, if (it == 24) 2.0 else 0.0, "rain") }
        val d = Logic.days(hs, ZoneOffset.UTC)
        assertEquals(listOf(2.0, 0.0), d.map { it.precip })
    }

    @Test fun longLightSnowGivesASnowDay() {
        val t = Instant.parse("2027-01-01T00:00:00Z")
        val d = Logic.days((0..23).map { hour(t.plusSeconds(it * 3600L), -2.0, 0.2, "snow") }, ZoneOffset.UTC)
        assertEquals("snow", d.single().icon)
    }

    @Test fun snowNotificationRules() {
        val h = 3600_000L
        assertTrue(Logic.shouldNotifySnow(6.0, 5, 0, 0.0, 100 * h))
        assertFalse(Logic.shouldNotifySnow(4.9, 5, 0, 0.0, 100 * h))
        assertFalse(Logic.shouldNotifySnow(7.0, 5, 95 * h, 6.0, 100 * h))
        assertTrue(Logic.shouldNotifySnow(11.0, 5, 95 * h, 6.0, 100 * h))
        assertTrue(Logic.shouldNotifySnow(6.0, 5, 81 * h, 6.0, 100 * h))
    }

    @Test fun refreshNotifiesOnceForEachWarning() = runBlocking {
        assertTrue(Repo.refresh(ctx))
        val s = Repo.snapshot.value!!
        assertEquals(3, s.alerts.size) // the test warning is dropped
        assertEquals(1.4, s.now()!!.temp!!, 0.01)
        Notifier.check(ctx, s)
        val titles = nm.allNotifications.map { it.extras.getString("android.title")!! }
        assertEquals(titles.toString(), 3, titles.size) // snowfall although minor, squalls, own snow alert; not minor wind
        assertTrue(titles.any { it.contains("SNOWFALL") } && titles.any { it.contains("SQUALLS") } && titles.any { it.startsWith("Snow coming: about 8") })
        nm.setNotificationsEnabled(true)
        ctx.getSystemService(NotificationManager::class.java).cancelAll()
        assertTrue(Repo.refresh(ctx))
        Notifier.check(ctx, Repo.snapshot.value!!)
        assertEquals(0, nm.size())
        // Position is rounded before it is sent
        assertTrue(fake.requests.first().contains("lat=52.520&lon=13.405"))
    }

    @Test fun notificationsOffKeepsWarningForLater() = runBlocking {
        Repo.refresh(ctx)
        nm.setNotificationsEnabled(false)
        Notifier.check(ctx, Repo.snapshot.value!!)
        nm.setNotificationsEnabled(true)
        assertEquals(0, nm.size())
        Notifier.check(ctx, Repo.snapshot.value!!)
        assertEquals(3, nm.size())
    }

    @Test fun failuresAreVisibleAndKeepOldData() = runBlocking {
        Repo.refresh(ctx)
        fake.alertStatus = 500
        assertTrue(Repo.refresh(ctx))
        assertEquals(AlertState.FAILED, Repo.snapshot.value!!.alertState)
        assertEquals(3, Repo.snapshot.value!!.alerts.size)
        fake.alertStatus = 404
        Repo.refresh(ctx)
        assertEquals(AlertState.UNCOVERED, Repo.snapshot.value!!.alertState)
        fake.weatherStatus = 503
        assertFalse(Repo.refresh(ctx))
        assertEquals(LoadError.NETWORK, Repo.error.value)
        assertNotNull(Repo.snapshot.value)
    }

    @Test fun radarDecodesAndLocates() {
        val now = fake.now
        val near = RadarData.load(berlin, now = now)
        assertEquals(401, near.frames[0].w)
        assertTrue(near.frames.any { it.forecast } && near.frames.any { !it.forecast })
        val (x, y) = Grid.xy(berlin.lat, berlin.lon)
        val small = RadarData.load(berlin, 2000, now, 5).ratesAt(x, y)
        assertTrue(small.first().second < 0.1 && small.maxOf { it.second } > 2)
        val all = RadarData.load(null, now = now)
        assertEquals(1100, all.frames[0].w)
        assertEquals(near.ratesAt(x, y).map { it.second }, all.ratesAt(x, y).map { it.second })
    }

    private fun widget(w: Int, h: Int, name: String): View {
        val o = Bundle().apply { putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w); putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h) }
        val v = WeatherWidget.build(ctx, o).apply(ctx, FrameLayout(ctx))
        val d = ctx.resources.displayMetrics.density
        v.measure(View.MeasureSpec.makeMeasureSpec((w * d).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((h * d).toInt(), View.MeasureSpec.EXACTLY))
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        save(Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }, name)
        return v
    }

    @Test fun widgetSizes() = runBlocking {
        assertEquals("Tap to set your place", run { Prefs(ctx).place = null; widget(320, 130, "widget_empty") }.findViewById<TextView>(R.id.w_range).text)
        Prefs(ctx).place = berlin
        Repo.refresh(ctx)
        val big = widget(320, 130, "widget_big")
        assertEquals("1°", big.findViewById<TextView>(R.id.w_temp).text)
        assertTrue(big.findViewById<TextView>(R.id.w_note).text.contains("Squalls"))
        assertEquals("Berlin · ${Fmt.time(Repo.snapshot.value!!.fetchedAt)}", big.findViewById<TextView>(R.id.w_place).text)
        widget(130, 60, "widget_small"); Unit
    }
}
