package app.homeweather

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Repo.loadCached(this)
        setContent { AppTheme { AppRoot() } }
    }

    override fun onStart() {
        super.onStart()
        if (Prefs(this).place == null) return
        UpdateWorker.schedule(this)
        val at = Repo.snapshot.value?.fetchedAt
        if (at == null || at < Instant.now().minusSeconds(10 * 60)) refresh()
    }

    private fun refresh() { lifecycleScope.launch { refreshAll(this@MainActivity) } }
}

suspend fun refreshAll(ctx: android.content.Context) {
    val ok = Repo.refresh(ctx)
    withContext(Dispatchers.IO) {
        WeatherWidget.updateAll(ctx)
        if (ok) Repo.snapshot.value?.let { Notifier.check(ctx, it) }
    }
}
