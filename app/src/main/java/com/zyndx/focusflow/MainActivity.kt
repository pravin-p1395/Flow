package com.zyndx.focusflow

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

private val Bg = Color(0xFF090D18)
private val Panel = Color(0xFF141B2D)
private val Panel2 = Color(0xFF1B2540)
private val Muted = Color(0xFF9AA7C2)
private val Purple = Color(0xFF9B8CFF)
private val Cyan = Color(0xFF53D6D0)
private val Green = Color(0xFF7BE0A3)
private val Orange = Color(0xFFFFB86B)

data class TaskItem(val id: Long, val title: String, val category: String, val priority: String, val done: Boolean, val due: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FocusFlowApp(this) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusFlowApp(activity: Activity) {
    val prefs = remember { activity.getSharedPreferences("focusflow", 0) }
    var tasks by remember {
        mutableStateOf(loadTasks(prefs.getString("tasks", null)))
    }
    var habits by remember { mutableStateOf(listOf("Read 10 pages", "Morning planning", "Drink water", "Walk / stretch", "Review today's work")) }
    var habitDone by remember { mutableStateOf(setOf<Int>()) }
    var selected by remember { mutableStateOf("Home") }
    var showAdd by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Personal") }
    var priority by remember { mutableStateOf("Medium") }
    var due by remember { mutableStateOf("Today") }
    var search by remember { mutableStateOf("") }
    var seconds by remember { mutableIntStateOf(25 * 60) }
    var running by remember { mutableStateOf(false) }
    var focusMinutes by remember { mutableIntStateOf(0) }
    var weather by remember { mutableStateOf("Tap refresh for local weather") }
    var city by remember { mutableStateOf("Patna") }
    var showCity by remember { mutableStateOf(false) }
    var darkMode by remember { mutableStateOf(true) }

    LaunchedEffect(running) {
        while (running && seconds > 0) {
            delay(1000)
            seconds--
            if (seconds % 60 == 0) focusMinutes++
        }
        if (seconds == 0) running = false
    }
    fun persist(newTasks: List<TaskItem>) {
        tasks = newTasks
        prefs.edit().putString("tasks", JSONArray().apply {
            newTasks.forEach { t -> put(JSONObject().apply {
                put("id", t.id); put("title", t.title); put("category", t.category)
                put("priority", t.priority); put("done", t.done); put("due", t.due)
            }) }
        }.toString()).apply()
    }
    val completed = tasks.count { it.done }
    val progress = if (tasks.isEmpty()) 0f else completed.toFloat() / tasks.size
    val visibleTasks = tasks.filter { it.title.contains(search, true) }

    MaterialTheme(colorScheme = darkColors()) {
        Scaffold(
            containerColor = Bg,
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF101729), tonalElevation = 0.dp) {
                    val tabs = listOf("Home", "Tasks", "Focus", "Habits", "Insights")
                    val icons = listOf(Icons.Default.Home, Icons.Default.CheckCircle, Icons.Default.Timer, Icons.Default.Favorite, Icons.Default.BarChart)
                    tabs.forEachIndexed { i, tab ->
                        NavigationBarItem(
                            selected = selected == tab,
                            onClick = { selected = tab },
                            icon = { Icon(icons[i], null) },
                            label = { Text(tab, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = Purple, selectedTextColor = Purple, indicatorColor = Panel2, unselectedIconColor = Muted, unselectedTextColor = Muted)
                        )
                    }
                }
            },
            floatingActionButton = {
                if (selected == "Home" || selected == "Tasks") {
                    FloatingActionButton(onClick = { title = ""; category = "Personal"; priority = "Medium"; due = "Today"; showAdd = true }, containerColor = Purple, contentColor = Bg) {
                        Icon(Icons.Default.Add, "Add task")
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (selected) {
                    "Home" -> HomeScreen(tasks, progress, completed, focusMinutes, weather, city,
                        onTasks = { selected = "Tasks" }, onAdd = { showAdd = true },
                        onRefreshWeather = { fetchWeather(city) { weather = it } },
                        onCity = { showCity = true },
                        onToggle = { id -> persist(tasks.map { if (it.id == id) it.copy(done = !it.done) else it }) })
                    "Tasks" -> TasksScreen(visibleTasks, search, { search = it },
                        onToggle = { id -> persist(tasks.map { if (it.id == id) it.copy(done = !it.done) else it }) },
                        onDelete = { id -> persist(tasks.filterNot { it.id == id }) },
                        onAdd = { showAdd = true })
                    "Focus" -> FocusScreen(seconds, running, focusMinutes,
                        onToggle = { running = !running },
                        onReset = { running = false; seconds = 25 * 60 },
                        onMode = { mins -> running = false; seconds = mins * 60 })
                    "Habits" -> HabitsScreen(habits, habitDone, onToggle = { i -> habitDone = if (i in habitDone) habitDone - i else habitDone + i }, onAdd = { habits = habits + it })
                    "Insights" -> InsightsScreen(tasks, focusMinutes, habitDone.size)
                    else -> HomeScreen(tasks, progress, completed, focusMinutes, weather, city, {}, {}, {}, {}, {})
                }
            }
        }
        if (showAdd) {
            AlertDialog(
                onDismissRequest = { showAdd = false },
                containerColor = Panel,
                title = { Text("Create a task", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(title, { title = it }, label = { Text("Task title") }, singleLine = true)
                        Text("Category", color = Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Personal", "Study", "Work").forEach { c ->
                                FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                            }
                        }
                        Text("Priority", color = Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Low", "Medium", "High").forEach { p ->
                                FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p) })
                            }
                        }
                        Text("Due", color = Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Today", "Tomorrow", "Later").forEach { d ->
                                FilterChip(selected = due == d, onClick = { due = d }, label = { Text(d) })
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (title.isNotBlank()) persist(listOf(TaskItem(System.currentTimeMillis(), title.trim(), category, priority, false, due)) + tasks)
                        showAdd = false
                    }) { Text("Save task", color = Purple) }
                },
                dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel", color = Muted) } }
            )
        }
        if (showCity) {
            AlertDialog(onDismissRequest = { showCity = false }, containerColor = Panel,
                title = { Text("Weather location", color = Color.White) },
                text = { OutlinedTextField(city, { city = it }, label = { Text("City name") }) },
                confirmButton = { TextButton(onClick = { showCity = false; fetchWeather(city) { weather = it } }) { Text("Save", color = Purple) } })
        }
    }
}

@Composable
fun HomeScreen(tasks: List<TaskItem>, progress: Float, completed: Int, focusMinutes: Int, weather: String, city: String,
               onTasks: () -> Unit, onAdd: () -> Unit, onRefreshWeather: () -> Unit, onCity: () -> Unit, onToggle: (Long) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(top = 22.dp, bottom = 24.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("FOCUSFLOW", color = Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("Good day 👋", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Make today count.", color = Muted, fontSize = 14.sp)
                }
                Box(Modifier.size(46.dp).clip(CircleShape).background(Panel2), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Person, null, tint = Purple, modifier = Modifier.size(24.dp))
                }
            }
        }
        item {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Color(0xFF6558D3), Color(0xFF273C77)))).padding(20.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("DAILY PROGRESS", color = Color.White.copy(alpha = .75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                            Text("$completed of ${tasks.size} tasks done", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(progress = { progress }, modifier = Modifier.size(62.dp), color = Cyan, trackColor = Color.White.copy(alpha = .2f), strokeWidth = 6.dp)
                            Text("${(progress * 100).toInt()}%", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape), color = Cyan, trackColor = Color.White.copy(alpha = .2f))
                    Text("Small steps. Big momentum.", color = Color.White.copy(alpha = .8f), fontSize = 12.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("FOCUS TIME", "${focusMinutes}m", "Today", Icons.Default.Timer, Purple, Modifier.weight(1f))
                StatCard("TASKS LEFT", "${tasks.count { !it.done }}", "To complete", Icons.Default.CheckCircle, Cyan, Modifier.weight(1f))
                StatCard("STREAK", "0 days", "Keep going", Icons.Default.LocalFireDepartment, Orange, Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Today's priorities", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = onTasks) { Text("See all", color = Purple) }
            }
        }
        if (tasks.isEmpty()) item { EmptyCard("Your day is wide open", "Add your first task and start building momentum.") }
        items(tasks.filter { !it.done }.take(4), key = { it.id }) { task ->
            TaskRow(task, onToggle, {})
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Weather", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(city, color = Muted, fontSize = 12.sp)
                }
                Row {
                    IconButton(onClick = onCity) { Icon(Icons.Default.LocationOn, null, tint = Muted) }
                    IconButton(onClick = onRefreshWeather) { Icon(Icons.Default.Refresh, null, tint = Purple) }
                }
            }
            Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.WbCloudy, null, tint = Cyan, modifier = Modifier.size(34.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(weather, color = Color.White, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun StatCard(label: String, value: String, sub: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, modifier: Modifier = Modifier) {
    Surface(modifier, color = Panel, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
            Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(label, color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(sub, color = Muted, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
fun TaskRow(task: TaskItem, onToggle: (Long) -> Unit, onDelete: (Long) -> Unit) {
    Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = task.done, onCheckedChange = { onToggle(task.id) }, colors = CheckboxDefaults.colors(checkedColor = Green, uncheckedColor = Muted))
            Column(Modifier.weight(1f)) {
                Text(task.title, color = if (task.done) Muted else Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text("${task.category}  •  ${task.due}", color = Muted, fontSize = 11.sp)
            }
            Surface(color = when(task.priority) { "High" -> Color(0xFF572D3B); "Low" -> Color(0xFF24463E); else -> Color(0xFF403A61) }, shape = CircleShape) {
                Text(task.priority, color = Color.White, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
            }
        }
    }
}

@Composable
fun TasksScreen(tasks: List<TaskItem>, search: String, onSearch: (String) -> Unit, onToggle: (Long) -> Unit, onDelete: (Long) -> Unit, onAdd: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(24.dp))
        Text("My Tasks", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Text("Plan it. Prioritize it. Finish it.", color = Muted)
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(search, onSearch, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Search tasks") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${tasks.size} tasks", color = Muted)
            TextButton(onClick = onAdd) { Icon(Icons.Default.Add, null); Text("Add new", color = Purple) }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
            items(tasks, key = { it.id }) { task ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { TaskRow(task, onToggle, onDelete) }
                    IconButton(onClick = { onDelete(task.id) }) { Icon(Icons.Default.DeleteOutline, null, tint = Muted) }
                }
            }
            if (tasks.isEmpty()) item { EmptyCard("No matching tasks", "Tap + to add a task.") }
        }
    }
}

@Composable
fun FocusScreen(seconds: Int, running: Boolean, focusMinutes: Int, onToggle: () -> Unit, onReset: () -> Unit, onMode: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("DEEP WORK", color = Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("Focus session", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(32.dp))
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(250.dp)) {
            CircularProgressIndicator(progress = { seconds / (25f * 60f) }, modifier = Modifier.fillMaxSize(), strokeWidth = 12.dp, color = Purple, trackColor = Panel2)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Bolt, null, tint = Cyan, modifier = Modifier.size(30.dp))
                Text("%02d:%02d".format(seconds / 60, seconds % 60), color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Bold)
                Text(if (running) "STAY IN THE ZONE" else "READY WHEN YOU ARE", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp)
            }
        }
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 25, 45, 60).forEach { m ->
                FilterChip(selected = seconds / 60 == m, onClick = { onMode(m) }, label = { Text("${m}m") })
            }
        }
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onToggle, colors = ButtonDefaults.buttonColors(containerColor = Purple), modifier = Modifier.height(52.dp)) {
                Icon(if (running) Icons.Default.Pause else Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(if (running) "Pause" else "Start focus")
            }
            OutlinedButton(onClick = onReset, modifier = Modifier.height(52.dp)) { Icon(Icons.Default.Refresh, null); Text("Reset") }
        }
        Spacer(Modifier.height(18.dp))
        Text("Focus minutes tracked today: $focusMinutes", color = Muted)
    }
}

@Composable
fun HabitsScreen(habits: List<String>, done: Set<Int>, onToggle: (Int) -> Unit, onAdd: (String) -> Unit) {
    var newHabit by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("Daily Habits", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Text("Consistency beats intensity.", color = Muted)
        Spacer(Modifier.height(18.dp))
        Surface(color = Panel, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text("TODAY'S PROGRESS", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("${done.size} / ${habits.size} completed", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                LinearProgressIndicator(progress = { if (habits.isEmpty()) 0f else done.size.toFloat() / habits.size }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(8.dp).clip(CircleShape), color = Green)
            }
        }
        Spacer(Modifier.height(16.dp))
        habits.forEachIndexed { i, habit ->
            Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp).clickable { onToggle(i) }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(done.contains(i), { onToggle(i) }, colors = CheckboxDefaults.colors(checkedColor = Green))
                    Text(habit, color = Color.White, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Icon(if (done.contains(i)) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null, tint = if (done.contains(i)) Green else Muted)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(newHabit, { newHabit = it }, modifier = Modifier.fillMaxWidth(), label = { Text("New habit") }, trailingIcon = {
            IconButton(onClick = { if (newHabit.isNotBlank()) { onAdd(newHabit.trim()); newHabit = "" } }) { Icon(Icons.Default.Add, null, tint = Purple) }
        }, singleLine = true)
    }
}

@Composable
fun InsightsScreen(tasks: List<TaskItem>, focusMinutes: Int, habits: Int) {
    val done = tasks.count { it.done }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("Your Insights", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Text("A clearer picture of your progress.", color = Muted)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("COMPLETED", "$done", "Tasks", Icons.Default.CheckCircle, Green, Modifier.weight(1f))
            StatCard("FOCUS TIME", "${focusMinutes}m", "Tracked", Icons.Default.Timer, Purple, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("PENDING", "${tasks.size - done}", "Tasks", Icons.Default.PendingActions, Orange, Modifier.weight(1f))
            StatCard("HABITS", "$habits", "Done today", Icons.Default.Favorite, Cyan, Modifier.weight(1f))
        }
        Spacer(Modifier.height(20.dp))
        Surface(color = Panel, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text("TASK COMPLETION", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(progress = { if (tasks.isEmpty()) 0f else done.toFloat() / tasks.size }, modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape), color = Green)
                Text(if (tasks.isEmpty()) "Add tasks to see your progress." else "${(done * 100 / tasks.size)}% completed", color = Color.White, modifier = Modifier.padding(top = 10.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        EmptyCard("Keep your momentum", "Your statistics update as you complete tasks and focus sessions.")
    }
}

@Composable
fun EmptyCard(title: String, subtitle: String) {
    Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.AutoAwesome, null, tint = Purple)
            Text(title, color = Color.White, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 12.sp)
        }
    }
}

private fun loadTasks(raw: String?): List<TaskItem> {
    if (raw.isNullOrBlank()) return listOf(
        TaskItem(1, "Plan my top 3 priorities", "Personal", "High", false, "Today"),
        TaskItem(2, "Study for 25 minutes", "Study", "Medium", false, "Today"),
        TaskItem(3, "Review yesterday's notes", "Study", "Low", true, "Today")
    )
    return try {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            TaskItem(o.getLong("id"), o.getString("title"), o.optString("category"), o.optString("priority"), o.optBoolean("done"), o.optString("due"))
        }
    } catch (_: Exception) { emptyList() }
}

private fun fetchWeather(city: String, onResult: (String) -> Unit) {
    Thread {
        try {
            val encoded = java.net.URLEncoder.encode(city, "UTF-8")
            val geo = java.net.URL("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json").readText()
            val results = JSONObject(geo).optJSONArray("results")
            if (results == null || results.length() == 0) { onResult("City not found. Check the spelling."); return@Thread }
            val place = results.getJSONObject(0)
            val lat = place.getDouble("latitude")
            val lon = place.getDouble("longitude")
            val data = JSONObject(java.net.URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,wind_speed_10m").readText())
            val current = data.getJSONObject("current")
            onResult("${current.getDouble("temperature_2m")}°C  •  Humidity ${current.getInt("relative_humidity_2m")}%  •  Wind ${current.getDouble("wind_speed_10m")} km/h")
        } catch (_: Exception) { onResult("Weather unavailable. Check your internet connection.") }
    }.start()
}

private fun darkColors() = darkColorScheme(
    primary = Purple, secondary = Cyan, background = Bg, surface = Panel,
    onPrimary = Bg, onSecondary = Bg, onBackground = Color.White, onSurface = Color.White
)
