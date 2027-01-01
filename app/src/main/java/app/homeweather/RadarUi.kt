package app.homeweather

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Instant
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private fun List<FloatArray>.toPath() = Path().also { p ->
    forEach { l -> p.moveTo(l[0], l[1]); for (i in 2 until l.size step 2) p.lineTo(l[i], l[i + 1]) }
}

@Composable
fun RadarScreen(place: Place) {
    val covered = remember(place) { Grid.covers(place.lat, place.lon) }
    var near by rememberSaveable(place.name) { mutableStateOf(covered) }
    var data by remember(near, place) { mutableStateOf<RadarData?>(null) }
    var failed by remember(near, place) { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    val life = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(near, place, attempt) {
        // All of Germany is about 4.5 MB per load, the surroundings about 0.5 MB. Nothing loads while the app is hidden.
        val every = if (near) 5 * 60_000L else 15 * 60_000L
        var loadedAt = 0L
        life.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val wait = loadedAt + every - System.currentTimeMillis()
                if (wait > 0) delay(wait)
                failed = false
                val r = withContext(Dispatchers.IO) { runCatching { RadarData.load(if (near) place else null).also { check(it.frames.isNotEmpty()) } } }
                r.onSuccess { data = it; loadedAt = System.currentTimeMillis() }.onFailure { failed = true; delay(60_000) }
            }
        }
    }
    RadarContent(place, covered, near, { near = it }, data, failed) { attempt++ }
}

@Composable
fun RadarContent(place: Place, covered: Boolean, near: Boolean, setNear: (Boolean) -> Unit, data: RadarData?, failed: Boolean, retry: () -> Unit) {
    val ctx = LocalContext.current
    val map by produceState<MapData?>(null) { value = withContext(Dispatchers.IO) { MapData.get(ctx) } }
    var index by remember(near) { mutableIntStateOf(-1) }
    var playing by remember { mutableStateOf(false) }
    val frames = data?.frames.orEmpty()
    LaunchedEffect(data) { if (frames.isNotEmpty() && index !in frames.indices) index = frames.indexOfLast { !it.forecast }.coerceAtLeast(0) }
    val life = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(playing, data) { if (playing && frames.isNotEmpty()) life.repeatOnLifecycle(Lifecycle.State.STARTED) { while (true) { delay(if (index == frames.lastIndex) 1200 else 300); index = (index + 1) % frames.size } } }
    val frame = frames.getOrNull(index)
    var image by remember(near) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(frame) { if (frame != null) image = withContext(Dispatchers.Default) { frame.bitmap().asImageBitmap() } }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (covered) FilterChip(near, { setNear(true) }, { Text(stringResource(R.string.near_me)) })
            FilterChip(!near, { setNear(false) }, { Text(stringResource(R.string.germany)) })
            Spacer(Modifier.weight(1f))
            if (data == null && !failed) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        }
        if (!covered) Muted(stringResource(R.string.radar_uncovered))
        if (failed) Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.radar_failed), Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
            TextButton(retry) { Text(stringResource(R.string.refresh)) }
        }
        RadarMap(map, image, data, place, near, Modifier.weight(1f).fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ playing = !playing }, enabled = frames.isNotEmpty()) {
                Icon(painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play), stringResource(if (playing) R.string.pause else R.string.play))
            }
            Slider(index.coerceAtLeast(0).toFloat(), { index = it.roundToInt(); playing = false }, Modifier.weight(1f), enabled = frames.size > 1, valueRange = 0f..max(1, frames.lastIndex).toFloat())
            Column(Modifier.width(92.dp).padding(start = 10.dp)) {
                Text(frame?.let { Fmt.time(it.time) } ?: "–", fontWeight = FontWeight.SemiBold)
                Text(frame?.let { stringResource(if (it.forecast) R.string.radar_forecast else R.string.radar_measured) } ?: "", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Muted(stringResource(R.string.light), Modifier.padding(end = 6.dp))
            RadarFrame.SCALE.forEach { Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(2.dp)).background(Color(it.second.toInt()).copy(alpha = 1f))) }
            Muted(stringResource(R.string.heavy), Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
private fun RadarMap(map: MapData?, image: ImageBitmap?, data: RadarData?, place: Place, near: Boolean, modifier: Modifier) {
    val dark = isSystemInDarkTheme()
    val land = if (dark) Color(0xFF1A2530) else Color(0xFFE9EEF2)
    val line = if (dark) Color(0xFF90A4B5) else Color(0xFF54687A)
    val ink = if (dark) Color(0xFFE6EDF4) else Color(0xFF1B2B38)
    val measurer = rememberTextMeasurer(cacheSize = 128)
    val borders = remember(map) { map?.borders?.toPath() }
    val states = remember(map) { map?.states?.toPath() }
    val lakes = remember(map) { map?.lakes?.toPath() }
    val (px, py) = remember(place) { Grid.xy(place.lat, place.lon) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    // km per screen: center in grid coordinates and pixels per km
    var center by remember(near, place) { mutableStateOf(if (near) Offset(px.toFloat(), py.toFloat()) else Offset(545f, 640f)) }
    var zoom by remember(near, place) { mutableFloatStateOf(0f) }
    val fit = if (size.width == 0) 1f else if (near) size.width / 240f else min(size.width / 720f, size.height / 940f)
    val scale = if (zoom == 0f) fit else zoom
    val currentScale by rememberUpdatedState(scale)
    val currentFit by rememberUpdatedState(fit)
    Canvas(modifier.clip(RoundedCornerShape(16.dp)).background(land).clipToBounds().onSizeChanged { size = it }.pointerInput(near, place) {
        detectTransformGestures { c, pan, z, _ ->
            val old = currentScale
            val new = (old * z).coerceIn(currentFit * 0.5f, currentFit * 12f)
            val mid = Offset(size.width / 2f, size.height / 2f)
            val next = center + (c - mid) / old - (c - mid) / new - pan / new
            center = Offset(next.x.coerceIn(0f, Grid.W.toFloat()), next.y.coerceIn(0f, Grid.H.toFloat()))
            zoom = new
        }
    }) {
        val mid = Offset(this.size.width / 2, this.size.height / 2)
        fun screen(x: Float, y: Float) = mid + (Offset(x, y) - center) * scale
        withTransform({ translate(mid.x - center.x * scale, mid.y - center.y * scale); scale(scale, scale, Offset.Zero) }) {
            lakes?.let { drawPath(it, if (dark) Color(0xFF0F3047) else Color(0xFFB9D9EE)) }
            if (image != null && data != null) {
                // A cell is centred on its grid coordinate, so its edge lies half a kilometre before it.
                withTransform({ translate(data.left - .5f, data.top - .5f) }) {
                    drawImage(image, IntOffset.Zero, IntSize(image.width, image.height), IntOffset.Zero, IntSize(image.width, image.height), filterQuality = FilterQuality.Low)
                }
            }
            states?.let { drawPath(it, line.copy(alpha = .55f), style = Stroke(1.dp.toPx() / scale)) }
            borders?.let { drawPath(it, line, style = Stroke(1.6.dp.toPx() / scale)) }
        }
        val used = mutableListOf<Rect>()
        val here = screen(px.toFloat(), py.toFloat())
        used += Rect(here, 12.dp.toPx())
        map?.places?.forEach { c ->
            val s = screen(c.x, c.y)
            if (used.size > 26 || s.x !in 0f..this.size.width || s.y !in 0f..this.size.height) return@forEach
            val t = measurer.measure(c.name, TextStyle(fontSize = 11.sp, color = ink, fontWeight = FontWeight.Medium, shadow = Shadow(land, blurRadius = 6f)), maxLines = 1)
            val box = Rect(Offset(s.x - t.size.width / 2f, s.y + 3.dp.toPx()), Size(t.size.width.toFloat(), t.size.height.toFloat())).inflate(5.dp.toPx())
            if (box.left < 0 || box.right > this.size.width || box.bottom > this.size.height || used.any { it.overlaps(box) }) return@forEach
            used += box
            drawCircle(ink, 2.dp.toPx(), s)
            drawText(t, topLeft = box.topLeft + Offset(5.dp.toPx(), 5.dp.toPx()))
        }
        drawCircle(Color.White, 8.dp.toPx(), here)
        drawCircle(Color(0xFFD81B60), 6.dp.toPx(), here)
    }
}
