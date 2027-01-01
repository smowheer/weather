package app.homeweather

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

private val Light = lightColorScheme(
    primary = Color(0xFF1565C0), background = Color(0xFFF1F5FA), surface = Color(0xFFF1F5FA), surfaceContainer = Color(0xFFFFFFFF),
    onBackground = Color(0xFF10202E), onSurface = Color(0xFF10202E), onSurfaceVariant = Color(0xFF4A5B6B), secondaryContainer = Color(0xFFD5E6FA))
private val Dark = darkColorScheme(
    primary = Color(0xFF90C2F9), onPrimary = Color(0xFF0B2A4A), background = Color(0xFF0D151D), surface = Color(0xFF0D151D), surfaceContainer = Color(0xFF18232E),
    onBackground = Color(0xFFEDF3F9), onSurface = Color(0xFFEDF3F9), onSurfaceVariant = Color(0xFFA9B8C6), secondaryContainer = Color(0xFF24415F))

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(if (isSystemInDarkTheme()) Dark else Light) {
    Surface(color = MaterialTheme.colorScheme.background, content = content)
}

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var place by remember { mutableStateOf(Prefs(ctx).place) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun setPlace(p: Place) {
        Prefs(ctx).place = p
        Repo.clear(ctx)
        place = p; choosing = false
        UpdateWorker.schedule(ctx)
        scope.launch { refreshAll(ctx) }
        if (Build.VERSION.SDK_INT >= 33 && !Notifier.enabled(ctx)) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    if (place == null || choosing) {
        androidx.activity.compose.BackHandler(place != null) { choosing = false }
        PlaceScreen(onPick = ::setPlace, onClose = if (place != null) ({ choosing = false }) else null)
        return
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                listOf(R.drawable.ic_nav_weather to R.string.tab_weather, R.drawable.ic_nav_radar to R.string.tab_radar, R.drawable.ic_nav_settings to R.string.tab_settings).forEachIndexed { i, (icon, label) ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Icon(painterResource(icon), null) }, label = { Text(stringResource(label)) })
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> WeatherScreen(place!!, onPlace = { choosing = true }, onRefresh = { scope.launch { refreshAll(ctx) } })
                1 -> RadarScreen(place!!)
                else -> SettingsScreen(place!!, onPlace = { choosing = true })
            }
        }
    }
}

@Composable
fun PlaceScreen(onPick: (Place) -> Unit, onClose: (() -> Unit)?) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var q by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Pair<Place, String>>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var locFailed by remember { mutableStateOf(false) }
    fun locate() = scope.launch {
        busy = true; locFailed = false
        val p = Places.current(ctx)
        busy = false
        if (p != null) onPick(p) else locFailed = true
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) locate() else locFailed = true }
    fun search() { if (q.isNotBlank()) scope.launch { busy = true; results = Places.search(ctx, q); busy = false } }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.choose_place), style = MaterialTheme.typography.headlineSmall)
        Button({ if (Places.allowed(ctx)) locate() else ask.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }, Modifier.fillMaxWidth(), enabled = !busy) { Text(stringResource(R.string.use_location)) }
        if (locFailed) Text(stringResource(R.string.no_location), color = MaterialTheme.colorScheme.error)
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.search_place)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { search() }),
            trailingIcon = { TextButton(::search, enabled = !busy) { Text(stringResource(R.string.search)) } })
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f)) {
            results?.let { r ->
                if (r.isEmpty()) item { Text(stringResource(R.string.nothing_found)) }
                items(r) { (p, detail) ->
                    Column(Modifier.fillMaxWidth().clickable { onPick(p) }.padding(vertical = 12.dp)) {
                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                        if (detail.isNotEmpty()) Muted(detail)
                    }
                }
            }
        }
        if (onClose != null) TextButton(onClose) { Text(stringResource(R.string.close)) }
    }
}

@Composable
fun Muted(t: String, modifier: Modifier = Modifier) = Text(t, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable
fun Panel(modifier: Modifier = Modifier, title: String? = null, color: Color = MaterialTheme.colorScheme.surfaceContainer, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(color).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title != null) Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }

@Composable
fun WeatherScreen(place: Place, onPlace: () -> Unit, onRefresh: () -> Unit) {
    val snap by Repo.snapshot.collectAsState()
    val error by Repo.error.collectAsState()
    val loading by Repo.loading.collectAsState()
    val s = snap
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(s) { while (true) { now = Instant.now(); delay(60_000) } }
    var nowcast by remember(place) { mutableStateOf<List<Pair<Instant, Double>>?>(null) }
    LaunchedEffect(place, s?.fetchedAt) {
        if (s != null && Grid.covers(place.lat, place.lon)) withContext(Dispatchers.IO) {
            runCatching { Grid.xy(place.lat, place.lon).let { (x, y) -> RadarData.load(place, 2000, pastMin = 5).ratesAt(x, y) } }.onSuccess { nowcast = it }.onFailure { nowcast = null }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(onClickLabel = stringResource(R.string.change_place), onClick = onPlace)) {
                Text(place.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Muted(if (s != null) stringResource(R.string.updated, if (s.fetchedAt < now.minusSeconds(18 * 3600)) Fmt.dayTime(s.fetchedAt) else Fmt.time(s.fetchedAt)) else if (loading) stringResource(R.string.loading) else "")
            }
            if (loading) CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 2.dp)
            else IconButton(onRefresh) { Icon(painterResource(R.drawable.ic_refresh), stringResource(R.string.refresh)) }
        }
        error?.let { e ->
            Panel(color = MaterialTheme.colorScheme.errorContainer) {
                Text(stringResource(if (e == LoadError.NO_STATION) R.string.no_station else if (s == null) R.string.load_failed_empty else R.string.load_failed), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
        if (s == null) return@Column
        Now(s, now)
        s.activeAlerts(now).forEach { AlertCard(it) }
        when (s.alertState) {
            AlertState.FAILED -> Panel(color = MaterialTheme.colorScheme.errorContainer) { Text(stringResource(R.string.alerts_failed), color = MaterialTheme.colorScheme.onErrorContainer) }
            AlertState.UNCOVERED -> Muted(stringResource(R.string.alerts_uncovered))
            AlertState.OK -> if (s.activeAlerts(now).isEmpty()) Muted("✓ " + stringResource(R.string.no_alerts))
        }
        Logic.snowOutlook(s.hours, now)?.takeIf { it.cm >= 0.5 }?.let {
            Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
                Text("❄ " + stringResource(R.string.snow_next24, Fmt.cm(it.cm), Fmt.dayTime(it.from)), fontWeight = FontWeight.Medium)
                Muted(stringResource(R.string.snow_note))
            }
        }
        nowcast?.filter { it.first >= now.minusSeconds(300) }?.takeIf { it.isNotEmpty() }?.let { NowcastCard(it) }
        Panel(title = stringResource(R.string.hourly)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                items(s.upcoming(now).take(36)) { h ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(Fmt.time(h.time), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Image(painterResource(Fmt.icon(h.icon)), stringResource(Fmt.iconText(h.icon)), Modifier.padding(vertical = 4.dp).size(34.dp))
                        Text(Fmt.temp(h.temp), fontWeight = FontWeight.SemiBold)
                        Text(if (h.precip >= 0.1) stringResource(R.string.precip_mm, Fmt.mm(h.precip)) else " ", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        Text(h.pop?.takeIf { it >= 5 }?.let { "$it %" } ?: " ", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        val zone = ZoneId.systemDefault()
        val days = Logic.days(s.hours, zone).filter { it.date >= LocalDate.now(zone) }
        Panel(title = stringResource(R.string.daily)) {
            val lo = days.minOfOrNull { it.min } ?: 0.0
            val hi = days.maxOfOrNull { it.max } ?: 1.0
            days.forEach { DayRow(it, lo, hi, it.date == LocalDate.now(zone)) }
        }
        Muted(stringResource(R.string.source))
    }
}

@Composable
private fun Now(s: Snapshot, at: Instant) {
    val c = s.now(at) ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(Fmt.icon(c.icon)), null, Modifier.size(96.dp))
        Spacer(Modifier.width(16.dp))
        Column {
            Text(Fmt.temp(c.temp), fontSize = 60.sp, lineHeight = 64.sp, fontWeight = FontWeight.Light)
            Text(stringResource(Fmt.iconText(c.icon)), style = MaterialTheme.typography.titleMedium)
            c.wind?.let { w -> Muted(c.gust?.let { stringResource(R.string.wind, w.roundToInt(), it.roundToInt()) } ?: stringResource(R.string.wind_only, w.roundToInt())) }
            c.humidity?.let { Muted(stringResource(R.string.humidity, it)) }
        }
    }
}

/** DWD's own level colours: yellow, orange, red, violet. */
private val alertColors = listOf(Color(0xFFFFE066), Color(0xFFFFB347), Color(0xFFE5554F), Color(0xFF8E3AA8))

@Composable
private fun AlertCard(a: Alert) {
    var open by rememberSaveable(a.id) { mutableStateOf(false) }
    val fg = if (a.level >= 2) Color.White else Color(0xFF221A00)
    Panel(Modifier.clickable { open = !open }, color = alertColors[a.level]) {
        Text("⚠ " + a.headline, color = fg, fontWeight = FontWeight.Bold)
        Text(Fmt.dayTime(a.onset) + (a.expires?.let { " " + stringResource(R.string.until, Fmt.dayTime(it)) } ?: ""), color = fg)
        if (open) { Text(a.description, color = fg); a.instruction?.let { Text(it, color = fg) } }
    }
}

@Composable
private fun NowcastCard(v: List<Pair<Instant, Double>>) {
    val wetFrom = v.indexOfFirst { it.second >= 0.1 }
    val dryFrom = if (wetFrom < 0) -1 else (wetFrom until v.size).firstOrNull { v[it].second < 0.1 } ?: -1
    Panel(title = stringResource(R.string.next2h)) {
        Text(when {
            wetFrom < 0 -> stringResource(R.string.dry2h)
            wetFrom > 1 -> stringResource(R.string.precip_from, Fmt.time(v[wetFrom].first))
            dryFrom > 0 -> stringResource(R.string.precip_until, Fmt.time(v[dryFrom].first))
            else -> stringResource(R.string.precip_now)
        }, fontWeight = FontWeight.Medium)
        if (wetFrom >= 0) {
            Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                v.forEach { (_, r) ->
                    val f = if (r < 0.1) 0.03f else (0.15f + 0.85f * (r / 10).coerceAtMost(1.0).let { kotlin.math.sqrt(it) }.toFloat())
                    Box(Modifier.weight(1f).fillMaxHeight(f).clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)).background(MaterialTheme.colorScheme.primary))
                }
            }
            Row { Muted(Fmt.time(v.first().first), Modifier.weight(1f)); Muted(Fmt.time(v.last().first)) }
        }
    }
}

@Composable
private fun DayRow(d: Day, lo: Double, hi: Double, today: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 44.dp)) {
        Text(if (today) stringResource(R.string.today) else Fmt.day(d.date), Modifier.width(78.dp), maxLines = 1)
        Image(painterResource(Fmt.icon(d.icon)), stringResource(Fmt.iconText(d.icon)), Modifier.size(30.dp))
        Column(Modifier.width(72.dp).padding(start = 8.dp)) {
            val c = MaterialTheme.colorScheme.primary
            if (d.snow >= 0.5) Text(stringResource(R.string.snow_cm, Fmt.cm(d.snow)), fontSize = 12.sp, color = c)
            else if (d.precip >= 0.1) Text(stringResource(R.string.precip_mm, Fmt.mm(d.precip)), fontSize = 12.sp, color = c)
        }
        Text(Fmt.temp(d.min), Modifier.width(38.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        val span = (hi - lo).coerceAtLeast(1.0)
        BoxWithConstraints(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))) {
            Box(Modifier.offset(x = maxWidth * ((d.min - lo) / span).toFloat()).width((maxWidth * ((d.max - d.min) / span).toFloat()).coerceAtLeast(6.dp)).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.primary))
        }
        Text(Fmt.temp(d.max), Modifier.width(44.dp).padding(start = 8.dp), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SettingsScreen(place: Place, onPlace: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var officialOn by remember { mutableStateOf(prefs.officialOn) }
    var level by remember { mutableIntStateOf(prefs.alertLevel) }
    var snowOn by remember { mutableStateOf(prefs.snowOn) }
    var cm by remember { mutableIntStateOf(prefs.snowCm) }
    var enabled by remember { mutableStateOf(Notifier.enabled(ctx)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { enabled = Notifier.enabled(ctx); onPauseOrDispose {} }
    val openNotif = { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(title = stringResource(R.string.place)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(place.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onPlace) { Text(stringResource(R.string.change_place)) }
            }
        }
        if (!enabled) Panel(color = MaterialTheme.colorScheme.errorContainer) {
            Text(stringResource(R.string.notif_off), color = MaterialTheme.colorScheme.onErrorContainer)
            Button(openNotif) { Text(stringResource(R.string.allow)) }
        }
        Panel(title = stringResource(R.string.notifications)) {
            Toggle(R.string.snow_alert, R.string.snow_alert_sub, snowOn) { snowOn = it; prefs.snowOn = it }
            if (snowOn) Chips(listOf(1, 3, 5, 10, 20), cm, { stringResource(R.string.cm, it) }) { cm = it; prefs.snowCm = it; prefs.lastSnowAt = 0 }
            HorizontalDivider()
            Toggle(R.string.official, R.string.official_sub, officialOn) { officialOn = it; prefs.officialOn = it }
            if (officialOn) Chips(listOf(0, 1, 2), level, { stringResource(listOf(R.string.lvl_minor, R.string.lvl_moderate, R.string.lvl_severe)[it]) }) { level = it; prefs.alertLevel = it }
            HorizontalDivider()
            OutlinedButton({ Notifier.test(ctx) }, enabled = enabled) { Text(stringResource(R.string.test_notif)) }
        }
        Panel {
            Text(stringResource(R.string.last_check, prefs.lastCheck.takeIf { it > 0 }?.let { Fmt.dayTime(Instant.ofEpochMilli(it)) } ?: stringResource(R.string.never)))
            Muted(stringResource(R.string.battery))
            OutlinedButton({ ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))) }) { Text(stringResource(R.string.open_app_settings)) }
            Muted(stringResource(R.string.not_sole))
        }
        Muted(stringResource(R.string.source) + "\n" + BuildConfig.VERSION_NAME)
    }
}

@Composable
private fun Toggle(title: Int, sub: Int, on: Boolean, set: (Boolean) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f).padding(end = 12.dp)) { Text(stringResource(title), style = MaterialTheme.typography.titleMedium); Muted(stringResource(sub)) }
    Switch(on, set)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(options: List<Int>, selected: Int, label: @Composable (Int) -> String, pick: (Int) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { options.forEach { o -> FilterChip(o == selected, { pick(o) }, { Text(label(o)) }) } }
