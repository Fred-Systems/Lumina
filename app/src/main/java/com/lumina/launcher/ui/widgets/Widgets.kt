package com.lumina.launcher.ui.widgets

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Paint
import android.media.AudioManager
import android.os.BatteryManager
import android.view.KeyEvent
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.launcher.data.AppRepository
import com.lumina.launcher.data.Settings
import com.lumina.launcher.data.prefs
import com.lumina.launcher.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    alpha: Float = 0.16f,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha))
            .padding(14.dp),
        content = content
    )
}

@Composable
fun AnalogClockWidget(modifier: Modifier = Modifier, showSeconds: Boolean = true) {
    var now by remember { mutableStateOf(Calendar.getInstance()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = Calendar.getInstance() } }
    val hour = now.get(Calendar.HOUR); val minute = now.get(Calendar.MINUTE); val second = now.get(Calendar.SECOND)
    val accent = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface

    Canvas(modifier = modifier.aspectRatio(1f)) {
        val r = min(size.width, size.height) / 2f
        drawCircle(color = onSurface.copy(alpha = 0.12f), radius = r, style = Stroke(3.dp.toPx()))
        for (i in 0 until 12) {
            val angle = (i * 30 - 90) * PI.toFloat() / 180f
            val inner = r * if (i % 3 == 0) 0.72f else 0.82f
            drawLine(
                color = onSurface.copy(alpha = if (i % 3 == 0) 0.9f else 0.5f),
                start = center + androidx.compose.ui.geometry.Offset(cos(angle) * inner, sin(angle) * inner),
                end = center + androidx.compose.ui.geometry.Offset(cos(angle) * r * 0.92f, sin(angle) * r * 0.92f),
                strokeWidth = if (i % 3 == 0) 3.dp.toPx() else 1.5.dp.toPx()
            )
        }
        val hourAngle = ((hour + minute / 60f) * 30 - 90) * PI.toFloat() / 180f
        val minAngle = ((minute + second / 60f) * 6 - 90) * PI.toFloat() / 180f
        drawLine(accent, center, center + androidx.compose.ui.geometry.Offset(cos(hourAngle) * r * 0.5f, sin(hourAngle) * r * 0.5f), 6.dp.toPx(), StrokeCap.Round)
        drawLine(onSurface, center, center + androidx.compose.ui.geometry.Offset(cos(minAngle) * r * 0.72f, sin(minAngle) * r * 0.72f), 4.dp.toPx(), StrokeCap.Round)
        if (showSeconds) {
            val secAngle = (second * 6 - 90) * PI.toFloat() / 180f
            drawLine(Color(0xFFFF5252), center + androidx.compose.ui.geometry.Offset(cos(secAngle) * -r * 0.15f, sin(secAngle) * -r * 0.15f),
                center + androidx.compose.ui.geometry.Offset(cos(secAngle) * r * 0.8f, sin(secAngle) * r * 0.8f), 2.dp.toPx())
        }
        drawCircle(accent, 6.dp.toPx())
        drawCircle(onSurface, 2.dp.toPx())
    }
}

@Composable
fun DigitalClockWidget(modifier: Modifier = Modifier, use24: Boolean = true, seconds: Boolean = true) {
    var now by remember { mutableStateOf(Calendar.getInstance()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = Calendar.getInstance() } }
    val pattern = if (use24) "HH:mm" else "h:mm a"
    val time = remember(now) { SimpleDateFormat(pattern, Locale.getDefault()).format(now.time) }
    val date = remember(now) { SimpleDateFormat("EEEE · d MMMM", Locale.getDefault()).format(now.time) }
    Column(modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(time, fontSize = 56.sp, fontWeight = FontWeight.Light, letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(2.dp))
        Text(date.uppercase(), fontSize = 11.sp, letterSpacing = 3.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(0.55f))
    }
}

@Composable
fun WeatherWidget(modifier: Modifier = Modifier, city: String, metric: Boolean) {
    val context = LocalContext.current
    var data by remember { mutableStateOf<WeatherData?>(null) }
    LaunchedEffect(city, metric) {
        data = if (city.isBlank() || city == "My location") {
            val coords = deviceCoordinates(context)
            if (coords != null) WeatherRepository.loadAt(coords.first, coords.second, metric)
            else WeatherRepository.load("Jerusalem", metric)
        } else WeatherRepository.load(city, metric)
        data?.let { Settings(context).setFlowString("last_weather", it.condition) }
    }
    val unit = if (metric) "°C" else "°F"
    GlassCard(modifier) {
        if (data == null) {
            Text("Loading weather…", color = MaterialTheme.colorScheme.onSurface.copy(0.7f))
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(data!!.emoji, fontSize = 40.sp)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("${data!!.temp.roundToInt()}$unit", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text(data!!.description, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.75f))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("${data!!.city}  •  H ${data!!.high.roundToInt()}°  L ${data!!.low.roundToInt()}°", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.7f))
            Text("Feels ${data!!.feelsLike.roundToInt()}$unit  •  Humidity ${data!!.humidity}%  •  Wind ${data!!.wind.roundToInt()} km/h", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
        }
    }
}

@Composable
fun ZmanimWidget(modifier: Modifier = Modifier, data: ZmanimData, location: String) {
    val z = data
    GlassCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🕊️", fontSize = 22.sp)
            Text("Zmanim · ${location.replaceFirstChar { it.uppercase() }}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.height(8.dp))
        val rows = listOf("Sunrise" to z.sunrise, "Sunset" to z.sunset, "Candle lighting" to z.candleLighting, "Shacharit" to z.shacharit, "Mincha" to z.mincha, "Havdalah" to z.havdalah)
        rows.forEach { (label, time) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.75f))
                Text(time, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun NotificationsWidget(modifier: Modifier = Modifier) {
    val items by NotificationStore.items.collectAsState()
    val context = LocalContext.current
    GlassCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Notifications", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.weight(1f))
            Text("${items.size}", color = MaterialTheme.colorScheme.primary)
        }
        if (items.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("No new notifications. Open Lumina Settings → Widgets to enable notification access.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
        } else {
            LazyColumn(Modifier.heightIn(max = 180.dp)) {
                items(items.take(8)) { n ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(n.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                        Text(n.text, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.7f), maxLines = 2)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(0.08f))
                }
            }
        }
    }
}

@Composable
fun StatusBarWidget(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var battery by remember { mutableStateOf(-1) }
    var charging by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                battery = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                charging = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_CHARGING
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    var time by remember { mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) } }
    GlassCard(modifier) {
        Text("⚡ ${if (battery >= 0) "$battery%" else "--"}  ${if (charging) "charging" else ""}   📶   $time",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun BatteryWidget(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var level by remember { mutableStateOf(0) }
    var charging by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        level = (i?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0) * 100 / (i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100)
        charging = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_CHARGING
    }
    GlassCard(modifier) {
        Text("Battery", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(progress = { level / 100f }, modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(6.dp)),
            color = if (level < 20) Color(0xFFFF5252) else MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(6.dp))
        Text("$level% ${if (charging) "· charging" else ""}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.75f))
    }
}

@Composable
fun CalendarWidget(modifier: Modifier = Modifier) {
    val cal = Calendar.getInstance()
    val today = cal.get(Calendar.DAY_OF_MONTH)
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDay = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY)
    val monthName = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    GlassCard(modifier) {
        Text(monthName, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(8.dp))
        val cells = (1..daysInMonth).map { it.toString() }
        Column {
            for (row in 0 until ceil((firstDay + daysInMonth) / 7f).toInt()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (col in 0 until 7) {
                        val day = row * 7 + col - firstDay + 1
                        val text = if (day in 1..daysInMonth) cells[day - 1] else ""
                        Box(Modifier.size(26.dp).clip(RoundedCornerShape(8.dp))
                            .background(if (day == today) MaterialTheme.colorScheme.primary else Color.Transparent),
                            contentAlignment = Alignment.Center) {
                            Text(text, fontSize = 11.sp, color = if (day == today) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotesWidget(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("lumina_widgets", Context.MODE_PRIVATE)
    var text by remember { mutableStateOf(prefs.getString("note", "") ?: "") }
    GlassCard(modifier) {
        Text("Quick note", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        OutlinedTextField(value = text, onValueChange = { text = it; prefs.edit().putString("note", it).apply() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 70.dp), textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
            colors = OutlinedTextFieldDefaults.colors())
    }
}

@Composable
fun TodoWidget(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("lumina_widgets", Context.MODE_PRIVATE)
    var tasks by remember { mutableStateOf(prefs.getStringSet("todos", emptySet())?.toList() ?: emptyList()) }
    var input by remember { mutableStateOf("") }
    fun save() { prefs.edit().putStringSet("todos", tasks.toSet()).apply() }
    GlassCard(modifier) {
        Text("To-do", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        tasks.take(5).forEach { task ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = false, onCheckedChange = { tasks = tasks - task; save() }, modifier = Modifier.size(28.dp))
                Text(task, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                IconButton(onClick = { tasks = tasks - task; save() }, Modifier.size(24.dp)) { Icon(Icons.Default.Close, null, Modifier.size(14.dp)) }
            }
        }
        OutlinedTextField(value = input, onValueChange = { input = it }, placeholder = { Text("Add task", fontSize = 11.sp) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (input.isNotBlank()) { tasks = tasks + input; input = ""; save() } }),
            modifier = Modifier.fillMaxWidth(), textStyle = LocalTextStyle.current.copy(fontSize = 12.sp))
    }
}

@Composable
fun MusicWidget(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    GlassCard(modifier) {
        Text("Now playing", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(8.dp))
        Row {
            IconButton(onClick = { am.dispatchMediaKeyEvent(KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS)) }) { Icon(Icons.Default.SkipPrevious, null) }
            IconButton(onClick = { am.dispatchMediaKeyEvent(KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)) }) { Icon(Icons.Default.PlayArrow, null) }
            IconButton(onClick = { am.dispatchMediaKeyEvent(KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_MEDIA_NEXT)) }) { Icon(Icons.Default.SkipNext, null) }
        }
    }
}

@Composable
fun CountdownWidget(modifier: Modifier = Modifier, targetMillis: Long) {
    var left by remember { mutableLongStateOf(targetMillis - System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { left = targetMillis - System.currentTimeMillis(); delay(1000) } }
    val totalSec = max(0, left / 1000)
    GlassCard(modifier) {
        Text("Countdown", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Text("%02d:%02d:%02d".format(totalSec / 3600, (totalSec / 60) % 60, totalSec % 60),
            fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun QuoteWidget(modifier: Modifier = Modifier) {
    val quotes = listOf(
        "The best time to plant a tree was 20 years ago. The second best time is now.",
        "Simplicity is the ultimate sophistication.",
        "Small steps every day add up to big results.",
        "Focus on being productive instead of busy.",
        "Every moment is a fresh beginning."
    )
    val q = remember { quotes[Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % quotes.size] }
    GlassCard(modifier) {
        Text("“$q”", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(6.dp))
        Text("Daily inspiration", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun StepsWidget(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val sensor = remember { context.getSystemService(Context.SENSOR_SERVICE) as android.hardware.SensorManager }
    var steps by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        val s = sensor.getDefaultSensor(android.hardware.Sensor.TYPE_STEP_COUNTER)
        val listener = object : android.hardware.SensorEventListener {
            override fun onSensorChanged(e: android.hardware.SensorEvent) { steps = e.values[0].toInt() }
            override fun onAccuracyChanged(s: android.hardware.Sensor?, a: Int) = Unit
        }
        if (s != null) sensor.registerListener(listener, s, android.hardware.SensorManager.SENSOR_DELAY_UI)
        onDispose { sensor.unregisterListener(listener) }
    }
    GlassCard(modifier) {
        Text("Steps today", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Text("$steps", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun WorldClockWidget(modifier: Modifier = Modifier, zones: List<String> = listOf("GMT", "America/New_York", "Asia/Jerusalem", "Asia/Tokyo")) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    GlassCard(modifier) {
        Text("World clock", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        zones.forEach { zone ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(zone.substringAfter('/'), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.75f))
                Text(fmt.format(Date(now)).also { fmt.timeZone = TimeZone.getTimeZone(zone) }, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun AiWidget(modifier: Modifier = Modifier, onOpen: () -> Unit) {
    GlassCard(modifier.clickable { onOpen() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("✨", fontSize = 22.sp)
            Column {
                Text("Ask AI", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text("Temporary chats, memory & assistant", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.65f))
            }
        }
    }
}

@Composable
fun SearchWidget(modifier: Modifier = Modifier, onOpen: () -> Unit) {
    GlassCard(modifier.clickable { onOpen() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurface.copy(0.7f))
            Spacer(Modifier.width(8.dp))
            Text("Search apps, contacts, files…", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.7f))
        }
    }
}

@Composable
fun WidgetHost(
    type: WidgetType,
    modifier: Modifier = Modifier,
    settings: Settings,
    onOpenSearch: () -> Unit = {},
    onOpenAi: () -> Unit = {},
    onClockClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val city by settings.weatherCity.collectAsState("")
    val metric by settings.flow.collectAsState(null)
    val location by settings.zmanimLocation.collectAsState("Jerusalem")
    val use24 by settings.clock24h.collectAsState(true)
    val secs by settings.showSeconds.collectAsState(true)
    val units = metric?.get(stringPreferencesKey("weather_units")) ?: "metric"

    when (type) {
        WidgetType.ANALOG_CLOCK -> AnalogClockWidget(modifier, secs)
        WidgetType.DIGITAL_CLOCK -> DigitalClockWidget(modifier.clickable { onClockClick() }, use24, secs)
        WidgetType.WEATHER -> WeatherWidget(modifier, city, units == "metric")
        WidgetType.ZMANIM -> {
            val zdata = remember(location) {
                if (location == "My location") {
                    val coords = deviceCoordinates(context)
                    if (coords != null) ZmanimCalculator.calculateAt(coords.first, coords.second)
                    else ZmanimCalculator.calculate("Jerusalem")
                } else ZmanimCalculator.calculate(location)
            }
            ZmanimWidget(modifier, zdata, location)
        }
        WidgetType.NOTIFICATIONS -> NotificationsWidget(modifier)
        WidgetType.STATUS_BAR -> StatusBarWidget(modifier)
        WidgetType.BATTERY -> BatteryWidget(modifier)
        WidgetType.CALENDAR -> CalendarWidget(modifier)
        WidgetType.AGENDA, WidgetType.NOTES -> NotesWidget(modifier)
        WidgetType.TODO -> TodoWidget(modifier)
        WidgetType.MUSIC -> MusicWidget(modifier)
        WidgetType.STEPS -> StepsWidget(modifier)
        WidgetType.AI_ASSISTANT -> AiWidget(modifier, onOpenAi)
        WidgetType.SEARCH -> SearchWidget(modifier, onOpenSearch)
        WidgetType.COUNTDOWN -> CountdownWidget(modifier, System.currentTimeMillis() + 86_400_000L)
        WidgetType.QUOTE -> QuoteWidget(modifier)
        WidgetType.NETWORK -> StatusBarWidget(modifier)
        WidgetType.CPU, WidgetType.PRAYER -> BatteryWidget(modifier)
        WidgetType.WORLD_CLOCK -> WorldClockWidget(modifier)
        WidgetType.SHORTCUTS -> AiWidget(modifier, onOpenAi)
        WidgetType.PHOTO -> GlassCard(modifier) { Text("📷 Photo frame", color = MaterialTheme.colorScheme.onSurface) }
    }
}
