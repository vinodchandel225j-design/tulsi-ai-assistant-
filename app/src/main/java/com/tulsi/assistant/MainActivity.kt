package com.tulsi.assistant
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject

private val Navy = Color(0xFF0B1220)
private val Panel = Color(0xFF162842)
private val Panel2 = Color(0xFF1C304D)
private val Accent = Color(0xFF79B8FF)
private val Muted = Color(0xFFB3C4DA)
private val White = Color(0xFFF5F8FC)
private val Green = Color(0xFF55C98A)

data class TaskItem(val id: Long, val title: String, val done: Boolean = false)

class MainActivity : ComponentActivity() {
    private val requestPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createNotificationChannel()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
            requestPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { TulsiApp(this) }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: "Your Tulsi reminder"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, "tulsi_reminders")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Tulsi reminder")
            .setContentText(title)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        manager.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
    }
}

private fun Context.createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            "tulsi_reminders", "Tulsi reminders", NotificationManager.IMPORTANCE_HIGH
        )
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
    }
}

private fun scheduleReminder(context: Context, title: String) {
    val intent = Intent(context, ReminderReceiver::class.java).putExtra("title", title)
    val pending = PendingIntent.getBroadcast(
        context, (System.currentTimeMillis() % Int.MAX_VALUE).toInt(), intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val trigger = System.currentTimeMillis() + 60_000L
    try {
        if (Build.VERSION.SDK_INT >= 23) alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
        else alarm.set(AlarmManager.RTC_WAKEUP, trigger, pending)
    } catch (_: SecurityException) {
        alarm.set(AlarmManager.RTC_WAKEUP, trigger, pending)
    }
}

@Composable
fun TulsiApp(context: Context) {
    var selected by remember { mutableStateOf(0) }
    var tasks by remember { mutableStateOf(loadTasks(context)) }
    var showAdd by remember { mutableStateOf(false) }
    var newTask by remember { mutableStateOf("") }
    var chatInput by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf(listOf("Tulsi" to "Hey! I'm here with you. What would you like to do today?")) }
    val completed = tasks.count { it.done }
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent, background = Navy, surface = Panel,
            onPrimary = Navy, onBackground = White, onSurface = White
        )
    ) {
        Scaffold(
            containerColor = Navy,
            bottomBar = {
                NavigationBar(containerColor = Panel) {
                    val labels = listOf("Home", "Companion", "Tasks", "Settings")
                    val icons = listOf(Icons.Default.Home, Icons.Default.Favorite, Icons.Default.CheckCircle, Icons.Default.Settings)
                    labels.forEachIndexed { index, label ->
                        NavigationBarItem(
                            selected = selected == index,
                            onClick = { selected = index },
                            icon = { Icon(icons[index], contentDescription = label) },
                            label = { Text(label, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Accent, selectedTextColor = Accent,
                                indicatorColor = Panel2, unselectedIconColor = Muted,
                                unselectedTextColor = Muted
                            )
                        )
                    }
                }
            },
            floatingActionButton = {
                if (selected == 0 || selected == 2) {
                    FloatingActionButton(
                        onClick = { showAdd = true },
                        containerColor = Accent, contentColor = Navy
                    ) { Icon(Icons.Default.Add, contentDescription = "Add task") }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)) {
                when (selected) {
                    0 -> HomeScreen(tasks, completed) { selected = 2 }
                    1 -> CompanionScreen(messages, chatInput, { chatInput = it }) {
                        val user = chatInput.trim()
                        if (user.isNotEmpty()) {
                            messages = messages + ("You" to user) + ("Tulsi" to offlineReply(user, tasks))
                            chatInput = ""
                        }
                    }
                    2 -> TasksScreen(tasks, onToggle = { item ->
                        tasks = tasks.map { if (it.id == item.id) it.copy(done = !it.done) else it }
                        saveTasks(context, tasks)
                    }, onDelete = { item ->
                        tasks = tasks.filterNot { it.id == item.id }; saveTasks(context, tasks)
                    }, onRemind = { item ->
                        scheduleReminder(context, item.title)
                    })
                    else -> SettingsScreen()
                }
            }
        }
        if (showAdd) {
            AlertDialog(
                onDismissRequest = { showAdd = false },
                containerColor = Panel,
                title = { Text("Add a task", color = White) },
                text = {
                    OutlinedTextField(
                        value = newTask, onValueChange = { newTask = it },
                        label = { Text("What do you need to do?") },
                        singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (newTask.isNotBlank()) {
                            tasks = tasks + TaskItem(System.currentTimeMillis(), newTask.trim())
                            saveTasks(context, tasks); newTask = ""; showAdd = false
                        }
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
            )
        }
    }
}

@Composable
private fun Header(kicker: String, title: String, subtitle: String? = null) {
    Spacer(Modifier.height(22.dp))
    Text(kicker.uppercase(), color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
    Spacer(Modifier.height(7.dp))
    Text(title, color = White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
    if (subtitle != null) {
        Spacer(Modifier.height(5.dp))
        Text(subtitle, color = Muted, fontSize = 13.sp)
    }
    Spacer(Modifier.height(20.dp))
}

@Composable
private fun HomeScreen(tasks: List<TaskItem>, completed: Int, onTasks: () -> Unit) {
    val pending = tasks.count { !it.done }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Header("Your personal companion", "Good evening.", "I'm glad you're here. Let's make today count.") }
                item {
            Image(
                painter = painterResource(id = R.drawable.tulsi_logo),
                contentDescription = "Tulsi AI companion",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                contentScale = ContentScale.Fit
            )
                }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("TODAY'S PROGRESS", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("${if (tasks.isEmpty()) 0 else completed * 100 / tasks.size}%", color = Accent, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { if (tasks.isEmpty()) 0f else completed.toFloat() / tasks.size },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = Accent, trackColor = Panel2
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("$completed completed  •  $pending remaining", color = Muted, fontSize = 12.sp)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel2), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Favorite, tint = Accent, contentDescription = null)
                        Spacer(Modifier.width(9.dp))
                        Text("A moment with Tulsi", color = White, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("You don't have to figure everything out at once. What's one small thing we can do together?", color = White)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Pending", pending.toString(), Modifier.weight(1f))
                StatCard("Completed", completed.toString(), Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Your tasks", color = White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("View all  →", color = Accent, modifier = Modifier.clickable { onTasks() })
            }
        }
        if (tasks.isEmpty()) item { Text("Your task list is clear. Add your first task using +.", color = Muted) }
        items(tasks.take(4)) { TaskRow(it, {}, {}, compact = true) }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(value, color = Accent, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text(label, color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun TasksScreen(
    tasks: List<TaskItem>, onToggle: (TaskItem) -> Unit,
    onDelete: (TaskItem) -> Unit, onRemind: (TaskItem) -> Unit
) {
    Column {
        Header("Stay organised", "Your tasks", "${tasks.count { !it.done }} tasks remaining")
        if (tasks.isEmpty()) {
            Text("No tasks yet. Tap + to add your first task.", color = Muted)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(tasks, key = { it.id }) { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = item.done, onCheckedChange = { onToggle(item) })
                            Text(item.title, Modifier.weight(1f), color = if (item.done) Muted else White)
                            IconButton(onClick = { onRemind(item) }) { Icon(Icons.Default.Notifications, contentDescription = "Remind in one minute", tint = Accent) }
                            IconButton(onClick = { onDelete(item) }) { Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = Muted) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Tip: Tap the bell to receive a test reminder in about one minute.", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun TaskRow(item: TaskItem, onToggle: () -> Unit, onDelete: () -> Unit, compact: Boolean) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (item.done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = null, tint = if (item.done) Green else Accent)
            Spacer(Modifier.width(10.dp))
            Text(item.title, color = if (item.done) Muted else White)
        }
    }
}

@Composable
private fun CompanionScreen(
    messages: List<Pair<String, String>>, input: String,
    onInput: (String) -> Unit, onSend: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Header("Your companion", "Talk to Tulsi", "Offline starter companion")
        Image(
    painter = painterResource(id = R.drawable.tulsi_logo),
    contentDescription = "Tulsi official logo",
    modifier = Modifier
        .fillMaxWidth()
        .height(210.dp),
    contentScale = ContentScale.Fit
)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(messages) { (sender, message) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (sender == "You") Arrangement.End else Arrangement.Start) {
                    Surface(color = if (sender == "You") Panel2 else Panel, shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.widthIn(max = 290.dp).padding(13.dp)) {
                            Text(sender, color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(message, color = White)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input, onValueChange = onInput, modifier = Modifier.weight(1f),
                placeholder = { Text("Message Tulsi…") }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() })
            )
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = onSend, modifier = Modifier.background(Accent, CircleShape)) {
                Icon(Icons.Default.Send, contentDescription = "Send", tint = Navy)
            }
        }
    }
}

private fun offlineReply(message: String, tasks: List<TaskItem>): String {
    val text = message.lowercase()
    return when {
        listOf("sad", "lonely", "upset", "stress", "tired").any { it in text } ->
            "I'm sorry things feel difficult right now. I'm here to listen. Would you like to tell me a little more?"
        listOf("study", "work", "lazy", "procrastinating").any { it in text } ->
            "Let's make it manageable. Choose one small task and give it just 20 focused minutes. You can build from there."
        listOf("task", "todo", "pending").any { it in text } ->
            "You currently have ${tasks.count { !it.done }} pending tasks and ${tasks.count { it.done }} completed tasks. Open the Tasks tab to manage them."
        listOf("hello", "hi", "hey").any { text.startsWith(it) } ->
            "Hey! It's lovely to hear from you. How has your day been?"
        "thank" in text -> "You're welcome. I'm glad I could help. What shall we do next?"
        else -> "I'm listening. Tell me more about that. This first version works offline; advanced AI conversations will be a later upgrade."
    }
}

@Composable
private fun SettingsScreen() {
    Column {
        Header("Make it yours", "Settings", "Tulsi application preferences")
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingLine("Appearance", "Premium dark navy")
                HorizontalDivider(color = Panel2)
                SettingLine("Companion", "Offline starter mode")
                HorizontalDivider(color = Panel2)
                SettingLine("Privacy", "Tasks stored on this device")
                HorizontalDivider(color = Panel2)
                SettingLine("Version", "1.0 • Initial foundation")
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Tulsi is an independent AI companion project. This starter version does not send your task data to a server.", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun SettingLine(title: String, value: String) {
    Column {
        Text(title, color = White, fontWeight = FontWeight.SemiBold)
        Text(value, color = Muted, fontSize = 12.sp)
    }
}

private fun loadTasks(context: Context): List<TaskItem> {
    return try {
        val raw = context.getSharedPreferences("tulsi", Context.MODE_PRIVATE).getString("tasks", "[]") ?: "[]"
        val array = JSONArray(raw)
        (0 until array.length()).map { i ->
            val obj = array.getJSONObject(i)
            TaskItem(obj.getLong("id"), obj.getString("title"), obj.getBoolean("done"))
        }
    } catch (_: Exception) { emptyList() }
}

private fun saveTasks(context: Context, tasks: List<TaskItem>) {
    val array = JSONArray()
    tasks.forEach { task ->
        array.put(JSONObject().put("id", task.id).put("title", task.title).put("done", task.done))
    }
    context.getSharedPreferences("tulsi", Context.MODE_PRIVATE).edit()
        .putString("tasks", array.toString()).apply()
}
