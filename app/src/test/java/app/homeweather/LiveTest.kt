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

/** Uses the real service. Runs only with LIVE=1. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-rDE-w400dp-h860dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveTest {
    @get:Rule(order = 0) val setup = object : ExternalResource() {
        override fun before() {
            Assume.assumeTrue(System.getenv("LIVE") == "1")
            val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
            androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
            Api.base = "https://api.brightsky.dev"; Repo.clear(ctx)
            Prefs(ctx).place = Place("Oberstdorf", 47.41, 10.28)
        }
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

    @Test fun live() {
        waitText("Next 2 hours"); shot("live_weather")
        rule.onNodeWithText("Next days").performScrollTo(); rule.onNodeWithText("Data:", substring = true).performScrollTo(); shot("live_weather2")
        rule.onNodeWithText("Radar").performClick()
        waitText("measured"); Thread.sleep(1000); shot("live_radar")
        rule.onNodeWithText("Germany").performClick()
        rule.waitForIdle(); waitText("measured"); Thread.sleep(1500); shot("live_germany")
        Assert.assertEquals(AlertState.OK, Repo.snapshot.value!!.alertState)
    }
}
