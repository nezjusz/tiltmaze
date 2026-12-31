@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.nezjusz.tiltmaze

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
fun HomeScreen(mode: Mode, chooseMode: (Mode) -> Unit, streak: Int, playedToday: Boolean, canContinue: Boolean, play: () -> Unit, settings: () -> Unit, stats: () -> Unit) {
    val turn = rememberInfiniteTransition(label = "logo").animateFloat(
        0f, 360f, infiniteRepeatable(tween(16_000, easing = LinearEasing)), label = "turn")
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Surface(Modifier.size(128.dp).graphicsLayer { rotationZ = turn.value },
                shape = MaterialShapes.Cookie9Sided.toShape(), color = MaterialTheme.colorScheme.tertiaryContainer) {}
            Surface(Modifier.size(48.dp), shape = MaterialShapes.Circle.toShape(), color = MaterialTheme.colorScheme.primary) {}
        }
        Text("Tilt Maze", style = MaterialTheme.typography.displayLargeEmphasized)
        if (streak > 0) Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.tertiaryContainer) {
            Text("Streak: ${days(streak)}" + if (playedToday) "" else ". Beat a level to keep it!",
                Modifier.padding(horizontal = 20.dp, vertical = 10.dp), style = MaterialTheme.typography.titleMediumEmphasized)
        }
        val large = ButtonDefaults.LargeContainerHeight
        Button(play, ButtonDefaults.shapesFor(large), Modifier.widthIn(max = 360.dp).fillMaxWidth().heightIn(min = large),
            contentPadding = ButtonDefaults.contentPaddingFor(large)) {
            Text(if (canContinue) "Continue" else "Play", style = ButtonDefaults.textStyleFor(large))
        }
        val medium = ButtonDefaults.MediumContainerHeight
        var choosing by remember { mutableStateOf(false) }
        SecondButton("Mode: ${mode.label}", Modifier.widthIn(max = 360.dp).fillMaxWidth(), medium) { choosing = true }
        Row(Modifier.widthIn(max = 360.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondButton("Settings", Modifier.weight(1f), medium, settings)
            SecondButton("Stats", Modifier.weight(1f), medium, stats)
        }
        if (choosing) ModeSheet(mode, { choosing = false }) { chooseMode(it); choosing = false }
    }
}

@Composable
private fun SecondButton(label: String, modifier: Modifier, height: Dp, onClick: () -> Unit) {
    FilledTonalButton(onClick, ButtonDefaults.shapesFor(height), modifier.heightIn(min = height),
        contentPadding = PaddingValues(horizontal = 16.dp)) {
        Text(label, style = ButtonDefaults.textStyleFor(height), maxLines = 1)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModeSheet(mode: Mode, close: () -> Unit, choose: (Mode) -> Unit) {
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Game mode", Modifier.padding(8.dp), style = MaterialTheme.typography.headlineSmallEmphasized)
            for (option in Mode.entries) {
                val chosen = option == mode
                val colors = MaterialTheme.colorScheme
                Surface(
                    Modifier.fillMaxWidth().selectable(chosen, role = Role.RadioButton) { choose(option) },
                    shape = if (chosen) MaterialTheme.shapes.extraLarge else MaterialTheme.shapes.medium,
                    color = if (chosen) colors.primary else colors.surfaceContainerHighest,
                ) {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                        Text(option.label, style = MaterialTheme.typography.titleLargeEmphasized)
                        Text(option.about, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun TopIcon(icon: Int, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) {
        Icon(painterResource(icon), contentDescription = description)
    }
}

@Composable
private fun Page(title: String, back: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
        TopIcon(R.drawable.ic_back, "Back", back)
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, Modifier.padding(8.dp), style = MaterialTheme.typography.displaySmallEmphasized)
            content()
        }
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceBright) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun <T> Choice(options: List<T>, chosen: T, label: (T) -> String, choose: (Int, T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { i, option ->
            ToggleButton(
                checked = option == chosen,
                onCheckedChange = { choose(i, option) },
                modifier = Modifier.weight(1f),
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = 4.dp),
            ) { Text(label(option), maxLines = 1) }
        }
    }
}

@Composable
private fun SwitchPanel(label: String, on: Boolean, about: String? = null, change: (Boolean) -> Unit) {
    Panel(Modifier.toggleable(on, role = Role.Switch, onValueChange = change)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleLargeEmphasized)
            Switch(on, onCheckedChange = null)
        }
        if (about != null) Text(about, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun ReminderQuestion(answer: (Boolean) -> Unit) = AlertDialog(
    onDismissRequest = { answer(false) },
    title = { Text("Keep your streak going?") },
    text = { Text("Get one reminder in the evening on days when you have not beaten a level yet.") },
    confirmButton = { TextButton({ answer(true) }) { Text("Yes, remind me") } },
    dismissButton = { TextButton({ answer(false) }) { Text("No thanks") } },
)

@Composable
fun SettingsScreen(store: Store, vibrate: (Long, Int) -> Unit, setReminders: (Boolean) -> Unit, back: () -> Unit) = Page("Settings", back) {
    Panel {
        Text("Difficulty", style = MaterialTheme.typography.titleLargeEmphasized)
        Choice(Difficulty.entries, store.difficulty, { it.label }) { i, difficulty ->
            store.chooseDifficulty(difficulty)
            // A harder choice gives a longer, stronger buzz.
            vibrate(15L + 10L * i, 70 + 60 * i)
        }
        Text(store.difficulty.about, style = MaterialTheme.typography.bodyMedium)
    }
    Panel {
        Text("Tilt sensitivity", style = MaterialTheme.typography.titleLargeEmphasized)
        var value by remember { mutableFloatStateOf(store.sensitivity) }
        Slider(value, {
            if (it != value) {
                value = it
                // From a faint tick at 50% to full strength at 150%.
                val level = (it - 0.5f).coerceIn(0f, 1f)
                vibrate((10 + 25 * level).toLong(), (35 + 220 * level).toInt())
            }
        }, onValueChangeFinished = { store.chooseSensitivity(value) }, valueRange = 0.5f..1.5f, steps = 9)
        Text("${(value * 100 + 0.5f).toInt()}%", style = MaterialTheme.typography.bodyMedium)
    }
    SwitchPanel("Vibration", store.vibration) {
        store.chooseVibration(it)
        vibrate(30, 160) // Felt only when switching it on.
    }
    SwitchPanel("Streak reminders", store.reminders, "One in the evening, if you have not beaten a level that day.") {
        setReminders(it)
        vibrate(20, 120)
    }
}

@Composable
fun StatsScreen(store: Store, back: () -> Unit) = Page("Stats", back) {
    val stats = store.stats
    var asking by remember { mutableStateOf(false) }
    Panel {
        Line("Daily streak", days(stats.streakOn(today())))
        Line("Longest streak", days(stats.longestStreak))
        Line("Mazes finished", "${stats.finished}")
        Line("Falls", "${stats.falls}")
        Line("Time in finished mazes", duration(stats.tenths))
    }
    Panel {
        Text("Levels beaten", style = MaterialTheme.typography.titleLargeEmphasized)
        for (it in Difficulty.entries) Line(it.label, "${stats.beaten(it)}")
    }
    Panel {
        Text("Best times", style = MaterialTheme.typography.titleLargeEmphasized)
        // Dynamic mazes differ too much for their times to be compared.
        for (it in Difficulty.entries - Difficulty.DYNAMIC) Line(it.label, stats.best[it]?.let(::clock) ?: "None yet")
    }
    TextButton({ asking = true }, enabled = stats != Stats()) { Text("Reset stats") }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text("Reset stats?") },
        text = { Text("Your levels, streaks, best times and totals will be deleted.") },
        confirmButton = { TextButton({ store.saveStats(Stats()); asking = false }) { Text("Reset") } },
        dismissButton = { TextButton({ asking = false }) { Text("Cancel") } },
    )
}

@Composable
private fun Line(label: String, value: String) = Row(Modifier.fillMaxWidth()) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    Text(value, style = MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.primary)
}

fun clock(tenths: Int): String = String.format(Locale.getDefault(), "%.1f s", tenths / 10f)

private fun duration(tenths: Long): String {
    val s = tenths / 10
    return if (s >= 3600) "${s / 3600} h ${s / 60 % 60} min" else if (s >= 60) "${s / 60} min ${s % 60} s" else "$s s"
}
