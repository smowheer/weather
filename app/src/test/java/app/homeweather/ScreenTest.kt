package app.homeweather

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.*
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Runs the real activity against the stand-in server and saves pictures to build/shots. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-rDE-w400dp-h860dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenTest {
    private lateinit var fake: Fake
    @get:Rule(order = 0) val setup = object : ExternalResource() {
        override fun before() {
            val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
            androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
            fake = Fake(); Api.base = fake.url; Repo.clear(ctx)
            Prefs(ctx).place = Place("Berlin", 52.52, 13.405)
        }
        override fun after() = fake.stop()
    }
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(n: String) {
        rule.waitForIdle()
        rule.runOnIdle {
            val v = rule.activity.window.decorView
            save(android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888).also { v.draw(android.graphics.Canvas(it)) }, n)
        }
    }
    private fun waitText(t: String) = rule.waitUntil(30_000) { rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun tour(prefix: String, radar: String, settings: String, next: String, from: String, days: String) {
        waitText(next); waitText(from)
        shot("${prefix}_weather")
        rule.onNodeWithText(days).performScrollTo()
        shot("${prefix}_weather2")
        rule.onNodeWithText(radar).performClick()
        rule.waitUntil(30_000) { rule.onAllNodesWithText(":", substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle(); Thread.sleep(1500); rule.waitForIdle()
        shot("${prefix}_radar")
        rule.onNodeWithText(settings).performClick()
        shot("${prefix}_settings")
    }

    @Test @Config(sdk = [28, 36]) fun english() {
        tour("en", "Radar", "Settings", "Next 2 hours", "Precipitation from", "Next days")
        rule.onNodeWithText("Change place").performClick()
        rule.onNodeWithText("Search town or postcode").performTextInput("Münch")
        rule.onNodeWithText("Search").performClick()
        waitText("München")
        rule.onNodeWithText("München").performClick()
        waitText("München")
        Assert.assertEquals("München", Prefs(rule.activity).place!!.name)
    }

    @Test @Config(qualifiers = "de-rDE-w400dp-h860dp-night-xhdpi") fun germanDark() =
        tour("de", "Radar", "Einstellungen", "Nächste 2 Stunden", "Niederschlag ab", "Nächste Tage")
}
