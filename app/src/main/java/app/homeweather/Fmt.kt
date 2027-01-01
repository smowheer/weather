package app.homeweather

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object Fmt {
    fun time(t: Instant): String = DateTimeFormatter.ofPattern("HH:mm").format(t.atZone(ZoneId.systemDefault()))
    fun dayTime(t: Instant): String = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.getDefault()).format(t.atZone(ZoneId.systemDefault()))
    fun day(d: LocalDate): String = DateTimeFormatter.ofPattern("EEE d.M.", Locale.getDefault()).format(d)
    fun temp(t: Double?): String = t?.let { "${it.roundToInt()}°" } ?: "–°"
    fun cm(v: Double): String = if (v < 1) "<1" else "${v.roundToInt()}"
    fun mm(v: Double): String = String.format(Locale.getDefault(), if (v < 10) "%.1f" else "%.0f", v)

    fun icon(i: String?) = when (i) {
        "clear-day" -> R.drawable.wx_clear_day
        "clear-night" -> R.drawable.wx_clear_night
        "partly-cloudy-day" -> R.drawable.wx_partly_cloudy_day
        "partly-cloudy-night" -> R.drawable.wx_partly_cloudy_night
        "fog" -> R.drawable.wx_fog
        "wind" -> R.drawable.wx_wind
        "rain" -> R.drawable.wx_rain
        "sleet" -> R.drawable.wx_sleet
        "snow" -> R.drawable.wx_snow
        "hail" -> R.drawable.wx_hail
        "thunderstorm" -> R.drawable.wx_thunderstorm
        else -> R.drawable.wx_cloudy
    }

    fun iconText(i: String?) = when (i) {
        "clear-day", "clear-night" -> R.string.c_clear
        "partly-cloudy-day", "partly-cloudy-night" -> R.string.c_partly
        "fog" -> R.string.c_fog
        "wind" -> R.string.c_wind
        "rain" -> R.string.c_rain
        "sleet" -> R.string.c_sleet
        "snow" -> R.string.c_snow
        "hail" -> R.string.c_hail
        "thunderstorm" -> R.string.c_thunderstorm
        else -> R.string.c_cloudy
    }
}
