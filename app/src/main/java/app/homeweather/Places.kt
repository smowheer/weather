package app.homeweather

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

object Places {
    /** The system lookup can block for a minute when its service does not answer. */
    private suspend fun <T : Any> lookup(f: () -> T?): T? = withTimeoutOrNull(8_000) {
        try { runInterruptible(Dispatchers.IO) { f() } } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
    }

    private fun label(a: Address) = a.locality ?: a.subAdminArea ?: a.featureName ?: a.adminArea

    @Suppress("DEPRECATION")
    suspend fun search(ctx: Context, q: String): List<Pair<Place, String>> = withContext(Dispatchers.IO) {
        val online = if (!Geocoder.isPresent()) emptyList() else lookup {
            Geocoder(ctx, Locale.getDefault()).getFromLocationName(if (q.trim().matches(Regex("\\d{5}"))) "$q, Deutschland" else q, 6).orEmpty().mapNotNull { a ->
                label(a)?.let { Place(it, a.latitude, a.longitude) to listOfNotNull(a.postalCode, a.adminArea, a.countryName).joinToString(", ") }
            }
        } ?: emptyList()
        // Works without Google services too, for larger towns.
        online.ifEmpty {
            MapData.get(ctx).places.filter { it.name.startsWith(q.trim(), true) || it.alt.startsWith(q.trim(), true) }.take(6).map { Place(it.name, it.lat, it.lon) to "" }
        }.distinctBy { it.first.name to it.second }
    }

    fun allowed(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @Suppress("DEPRECATION", "MissingPermission")
    suspend fun current(ctx: Context): Place? {
        if (!allowed(ctx)) return null
        val lm = ctx.getSystemService(LocationManager::class.java)
        val providers = lm.getProviders(true)
        fun last(maxAgeMs: Long) = providers.mapNotNull { lm.getLastKnownLocation(it) }.filter { System.currentTimeMillis() - it.time < maxAgeMs }.maxByOrNull { it.time }
        val loc = last(15 * 60_000L) ?: fresh(ctx, lm, providers) ?: last(24 * 3600_000L) ?: return null
        val name = withContext(Dispatchers.IO) {
            lookup { Geocoder(ctx, Locale.getDefault()).getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull()?.let(::label) }
        }
        return Place(name ?: ctx.getString(R.string.my_location), loc.latitude, loc.longitude)
    }

    @Suppress("MissingPermission")
    private suspend fun fresh(ctx: Context, lm: LocationManager, providers: List<String>): Location? {
        val provider = listOf("fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).firstOrNull { it in providers } ?: return null
        if (Build.VERSION.SDK_INT < 30) return null
        return withTimeoutOrNull(20_000) {
            suspendCancellableCoroutine { k ->
                val cancel = CancellationSignal()
                k.invokeOnCancellation { cancel.cancel() }
                lm.getCurrentLocation(provider, cancel, ctx.mainExecutor) { if (k.isActive) k.resume(it) }
            }
        }
    }
}
