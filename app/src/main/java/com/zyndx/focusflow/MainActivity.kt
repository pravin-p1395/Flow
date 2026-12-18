package com.zyndx.focusflow

import android.Manifest
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.provider.Settings
import android.provider.CalendarContract
import android.speech.RecognizerIntent
import java.net.HttpURLConnection
import java.net.URL
import android.view.Gravity
import android.view.View
import android.widget.*
import android.app.AlertDialog
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

data class TaskItem(
    val id: Long, var title: String, var category: String, var priority: String,
    var due: String, var note: String, var done: Boolean = false
)

class MainActivity : Activity() {
    private val tasks = mutableListOf<TaskItem>()
    private lateinit var content: LinearLayout
    private lateinit var summary: TextView
    private var selectedTab = "Today"
    private var timer: CountDownTimer? = null
    private var secondsLeft = 25 * 60
    private var running = false
    private val prefs by lazy { getSharedPreferences("focusflow", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadTasks()
        requestNotificationPermission()
        buildUi()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 12)
            setBackgroundColor(Color.rgb(12, 17, 30))
        }
        val header = TextView(this).apply {
            text = "FOCUSFLOW  ✦"
            textSize = 22f; setTextColor(Color.WHITE); setPadding(2, 8, 2, 4)
        }
        root.addView(header)
        val sub = TextView(this).apply {
            text = "Plan less. Focus better."; textSize = 13f
            setTextColor(Color.LTGRAY); setPadding(2, 0, 2, 16)
        }
        root.addView(sub)
        summary = TextView(this).apply {
            textSize = 15f; setTextColor(Color.WHITE); setPadding(16, 16, 16, 16)
            setBackgroundColor(Color.rgb(29, 40, 62))
        }
        root.addView(summary, LinearLayout.LayoutParams(-1, -2))
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 12, 0, 12) }
        listOf("Today", "All Tasks", "Focus", "Habits", "Insights", "Weather").forEach { tab ->
            val b = Button(this).apply {
                text = tab; textSize = 10f; isAllCaps = false
                setOnClickListener { selectedTab = tab; render() }
            }
            nav.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
        }
        root.addView(nav)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(content) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val add = Button(this).apply {
            text = "+  Add New Task"; isAllCaps = false
            setOnClickListener { showAddTaskDialog() }
        }
        root.addView(add, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
        render()
    }

    private fun render() {
        content.removeAllViews()
        val done = tasks.count { it.done }
        summary.text = "Today's progress   $done / ${tasks.size} completed   •   ${if (tasks.isEmpty()) 0 else done * 100 / tasks.size}%"
        when (selectedTab) {
            "Focus" -> renderFocus()
            "Habits" -> renderHabits()
            "Insights" -> renderInsights()
            "Weather" -> renderWeather()
            else -> {
                val visible = if (selectedTab == "Today") tasks.filter { it.due.isBlank() || it.due == today() } else tasks
                if (visible.isEmpty()) addText("No tasks yet. Tap + Add New Task to begin.")
                visible.forEach { task -> renderTask(task) }
                addText("Quick tools: Search, categories, priorities, deadlines, recurring plans and review are listed in the roadmap.")
            }
        }
    }

    private fun renderTask(t: TaskItem) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(14, 12, 14, 12)
            setBackgroundColor(Color.rgb(27, 36, 54))
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val check = CheckBox(this).apply {
            isChecked = t.done; buttonTintList = android.content.res.ColorStateList.valueOf(Color.CYAN)
            setOnCheckedChangeListener { _, checked -> t.done = checked; saveTasks(); render() }
        }
        row.addView(check)
        val title = TextView(this).apply {
            text = t.title; textSize = 16f; setTextColor(if (t.done) Color.GRAY else Color.WHITE)
            paintFlags = if (t.done) paintFlags or 16 else paintFlags and 16.inv()
        }
        row.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        val alarm = Button(this).apply { text = "⏰"; textSize = 12f; setOnClickListener { scheduleReminder(t) } }
        row.addView(alarm)
        val edit = Button(this).apply { text = "⋮"; setOnClickListener { showTaskActions(t) } }
        row.addView(edit)
        card.addView(row)
        val meta = TextView(this).apply {
            text = "${t.category}  •  ${t.priority} priority  •  ${t.due.ifBlank { "No date" }}"
            textSize = 12f; setTextColor(Color.LTGRAY); setPadding(48, 0, 0, 4)
        }
        card.addView(meta)
        if (t.note.isNotBlank()) card.addView(TextView(this).apply {
            text = t.note; textSize = 12f; setTextColor(Color.LTGRAY); setPadding(48, 0, 0, 0)
        })
        content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 10 })
    }

    private fun showAddTaskDialog(existing: TaskItem? = null) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 8, 24, 0) }
        val name = EditText(this).apply { hint = "Task name"; setText(existing?.title ?: "") }
        val voice = Button(this).apply { text = "🎙 Speak task name"; setOnClickListener { startVoiceInput() } }
        val category = EditText(this).apply { hint = "Category (Study, Work, Personal...)"; setText(existing?.category ?: "Personal") }
        val priority = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Low", "Medium", "High", "Urgent"))
            setSelection(listOf("Low", "Medium", "High", "Urgent").indexOf(existing?.priority ?: "Medium").coerceAtLeast(0))
        }
        val date = EditText(this).apply { hint = "Date: YYYY-MM-DD (optional)"; setText(existing?.due ?: "") }
        val note = EditText(this).apply { hint = "Notes / description"; setText(existing?.note ?: "") }
        box.addView(name); box.addView(voice); listOf(category, priority, date, note).forEach { box.addView(it) }
        AlertDialog.Builder(this).setTitle(if (existing == null) "Add New Task" else "Edit Task")
            .setView(box).setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                if (name.text.toString().isBlank()) {
                    Toast.makeText(this, "Task name is required", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (existing == null) tasks.add(TaskItem(System.currentTimeMillis(), name.text.toString(),
                    category.text.toString().ifBlank { "Personal" }, priority.selectedItem.toString(),
                    date.text.toString(), note.text.toString()))
                else {
                    existing.title = name.text.toString(); existing.category = category.text.toString()
                    existing.priority = priority.selectedItem.toString(); existing.due = date.text.toString()
                    existing.note = note.text.toString()
                }
                saveTasks(); render()
            }.show()
    }

    private fun showTaskActions(t: TaskItem) {
        AlertDialog.Builder(this).setTitle(t.title).setItems(arrayOf("Edit", "Set reminder", "Add to phone calendar", "Duplicate", "Delete")) { _, which ->
            when (which) {
                0 -> showAddTaskDialog(t)
                1 -> scheduleReminder(t)
                2 -> addToCalendar(t)
                3 -> { tasks.add(t.copy(id = System.currentTimeMillis(), done = false)); saveTasks(); render() }
                4 -> { tasks.remove(t); saveTasks(); render() }
            }
        }.show()
    }

    private fun scheduleReminder(t: TaskItem) {
        val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, 1) }
        val time = TimePickerDialog(this, { _, h, m ->
            cal.set(Calendar.HOUR_OF_DAY, h); cal.set(Calendar.MINUTE, m); cal.set(Calendar.SECOND, 0)
            if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1)
            val intent = Intent(this, ReminderReceiver::class.java).putExtra("title", t.title)
            val pi = PendingIntent.getBroadcast(this, t.id.toInt(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val am = getSystemService(ALARM_SERVICE) as AlarmManager
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                Toast.makeText(this, "Allow exact alarms, then set the reminder again.", Toast.LENGTH_LONG).show()
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                Toast.makeText(this, "Reminder set for ${String.format("%02d:%02d", h, m)}", Toast.LENGTH_SHORT).show()
            }
        }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false)
        time.setTitle("Choose reminder time"); time.show()
    }

    private fun renderFocus() {
        addText("POMODORO FOCUS")
        val clock = TextView(this).apply {
            text = String.format("%02d:%02d", secondsLeft / 60, secondsLeft % 60)
            textSize = 48f; gravity = Gravity.CENTER; setTextColor(Color.CYAN); setPadding(0, 30, 0, 20)
        }
        content.addView(clock)
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER }
        val start = Button(this).apply { text = if (running) "Pause" else "Start 25 min"; setOnClickListener {
            if (running) { timer?.cancel(); running = false; text = "Start 25 min" }
            else {
                running = true; text = "Pause"
                timer = object : CountDownTimer(secondsLeft * 1000L, 1000) {
                    override fun onTick(ms: Long) { secondsLeft = (ms / 1000).toInt(); clock.text = String.format("%02d:%02d", secondsLeft / 60, secondsLeft % 60) }
                    override fun onFinish() { running = false; secondsLeft = 25 * 60; clock.text = "Session complete!"; Toast.makeText(this@MainActivity, "Focus session complete. Take a short break.", Toast.LENGTH_LONG).show(); render() }
                }.start()
            }
        } }
        val reset = Button(this).apply { text = "Reset"; setOnClickListener { timer?.cancel(); running = false; secondsLeft = 25 * 60; render() } }
        controls.addView(start); controls.addView(reset); content.addView(controls)
        addText("Use this screen for distraction-free work. Session history and custom intervals are planned extensions.")
    }

    private fun renderHabits() {
        addText("HABIT TRACKER")
        val habits = prefs.getStringSet("habits", emptySet())?.toMutableSet() ?: mutableSetOf()
        habits.forEach { habit ->
            val cb = CheckBox(this).apply { text = habit; setTextColor(Color.WHITE); setOnCheckedChangeListener { _, checked ->
                prefs.edit().putString("habit_done_$habit", today()).apply()
            } }
            cb.isChecked = prefs.getString("habit_done_$habit", "") == today()
            content.addView(cb)
        }
        val add = Button(this).apply { text = "+ Add habit"; setOnClickListener {
            val input = EditText(this@MainActivity).apply { hint = "e.g. Read 20 minutes" }
            AlertDialog.Builder(this@MainActivity).setTitle("New habit").setView(input)
                .setNegativeButton("Cancel", null).setPositiveButton("Add") { _, _ ->
                    if (input.text.isNotBlank()) { habits.add(input.text.toString()); prefs.edit().putStringSet("habits", habits).apply(); render() }
                }.show()
        } }
        content.addView(add)
    }


    private fun startVoiceInput() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your task")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            }
            startActivityForResult(intent, 204)
        } catch (_: Exception) {
            Toast.makeText(this, "Voice input is not available on this device.", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Deprecated by Android, retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 204 && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                // The voice result is saved as a quick task so no dialog state is lost.
                tasks.add(TaskItem(System.currentTimeMillis(), spoken, "Personal", "Medium", today(), "Added by voice"))
                saveTasks(); selectedTab = "Today"; render()
                Toast.makeText(this, "Voice task added", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun addToCalendar(t: TaskItem) {
        val intent = Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI).apply {
            putExtra(CalendarContract.Events.TITLE, t.title)
            putExtra(CalendarContract.Events.DESCRIPTION, t.note)
            putExtra(CalendarContract.Events.ALL_DAY, true)
            if (t.due.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
                val parts = t.due.split("-").map { it.toInt() }
                val cal = Calendar.getInstance().apply { set(parts[0], parts[1] - 1, parts[2], 9, 0, 0); set(Calendar.MILLISECOND, 0) }
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, cal.timeInMillis)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, cal.timeInMillis + 60 * 60 * 1000L)
            }
        }
        try { startActivity(intent) } catch (_: Exception) {
            Toast.makeText(this, "No calendar app is available.", Toast.LENGTH_LONG).show()
        }
    }

    private fun renderWeather() {
        addText("WEATHER · OPEN-METEO")
        addText("Weather lookup needs internet, but no API key. Enter a city name.")
        val city = EditText(this).apply { hint = "City name (e.g. Patna)"; setText(prefs.getString("weather_city", "") ?: "") }
        content.addView(city)
        val result = TextView(this).apply { textSize = 15f; setTextColor(Color.WHITE); setPadding(8, 12, 8, 12) }
        content.addView(result)
        val button = Button(this)
        button.text = "Get weather"
        button.setOnClickListener {
                val place = city.text.toString().trim()
                if (place.isBlank()) { city.error = "Enter a city"; return@setOnClickListener }
                prefs.edit().putString("weather_city", place).apply()
                result.text = "Loading weather…"; button.isEnabled = false
                Thread {
                    val message = try {
                        val encoded = java.net.URLEncoder.encode(place, "UTF-8")
                        val geo = URL("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json").readJson()
                        val first = geo.optJSONArray("results")?.optJSONObject(0) ?: throw Exception("City not found")
                        val lat = first.getDouble("latitude"); val lon = first.getDouble("longitude")
                        val forecast = URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,apparent_temperature,wind_speed_10m&daily=weather_code,temperature_2m_max,temperature_2m_min&timezone=auto").readJson()
                        val current = forecast.getJSONObject("current")
                        val daily = forecast.optJSONObject("daily")
                        "${first.optString("name", place)}, ${first.optString("country", "")}\n" +
                            "Temperature: ${current.optDouble("temperature_2m")}°C\n" +
                            "Feels like: ${current.optDouble("apparent_temperature")}°C\n" +
                            "Humidity: ${current.optInt("relative_humidity_2m")}%\n" +
                            "Wind: ${current.optDouble("wind_speed_10m")} km/h\n" +
                            "Today: ${daily?.optJSONArray("temperature_2m_min")?.optDouble(0)}°C – ${daily?.optJSONArray("temperature_2m_max")?.optDouble(0)}°C\n" +
                            "Source: Open-Meteo"
                    } catch (e: Exception) { "Weather unavailable: ${e.message ?: "Check internet and try again."}" }
                    runOnUiThread { result.text = message; button.isEnabled = true }
                }.start()
        }
        content.addView(button)
        addText("Weather data provided by Open-Meteo. Internet connection required.")
    }

    private fun URL.readJson(): JSONObject {
        val connection = openConnection() as HttpURLConnection
        connection.connectTimeout = 10000; connection.readTimeout = 10000
        connection.requestMethod = "GET"
        return try { JSONObject(connection.inputStream.bufferedReader().use { it.readText() }) }
        finally { connection.disconnect() }
    }

    private fun renderInsights() {
        addText("PRODUCTIVITY INSIGHTS")
        val completed = tasks.count { it.done }
        val pending = tasks.size - completed
        addText("Total tasks: ${tasks.size}")
        addText("Completed: $completed")
        addText("Pending: $pending")
        addText("Completion rate: ${if (tasks.isEmpty()) 0 else completed * 100 / tasks.size}%")
        addText("Category breakdown:")
        tasks.groupBy { it.category }.forEach { (k, v) -> addText("$k: ${v.count { it.done }} / ${v.size} completed") }
        addText("Tip: review your pending tasks every evening and move only the important ones forward.")
    }

    private fun addText(s: String) {
        content.addView(TextView(this).apply {
            text = s; textSize = 15f; setTextColor(Color.WHITE); setPadding(8, 14, 8, 14)
        })
    }

    private fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun saveTasks() {
        val arr = JSONArray()
        tasks.forEach { t -> arr.put(JSONObject().apply {
            put("id", t.id); put("title", t.title); put("category", t.category)
            put("priority", t.priority); put("due", t.due); put("note", t.note); put("done", t.done)
        }) }
        prefs.edit().putString("tasks", arr.toString()).apply()
    }

    private fun loadTasks() {
        tasks.clear()
        val arr = JSONArray(prefs.getString("tasks", "[]"))
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            tasks.add(TaskItem(o.optLong("id"), o.optString("title"), o.optString("category"),
                o.optString("priority"), o.optString("due"), o.optString("note"), o.optBoolean("done")))
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }
    }
}
