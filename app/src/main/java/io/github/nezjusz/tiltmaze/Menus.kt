@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.nezjusz.tiltmaze

import android.os.Build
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
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import java.util.Locale

@Composable
fun HomeScreen(mode: Mode, chooseMode: (Mode) -> Unit, progress: Stats, canContinue: Boolean, play: () -> Unit, settings: () -> Unit, stats: () -> Unit) {
    val turn = rememberInfiniteTransition(label = "logo").animateFloat(
        0f, 360f, infiniteRepeatable(tween(16_000, easing = LinearEasing)), label = "turn")
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Surface(Modifier.size(100.dp).graphicsLayer { rotationZ = turn.value },
                shape = MaterialShapes.Cookie9Sided.toShape(), color = MaterialTheme.colorScheme.tertiaryContainer) {}
            Surface(Modifier.size(37.dp), shape = MaterialShapes.Circle.toShape(), color = MaterialTheme.colorScheme.primary) {}
        }
        Text("Tilt Maze", style = MaterialTheme.typography.displayLargeEmphasized)
        var calendar by remember { mutableStateOf(false) }
        StreakPill(progress) { calendar = true }
        if (calendar) StreakSheet(progress) { calendar = false }
        val large = ButtonDefaults.LargeContainerHeight
        Button(play, ButtonDefaults.shapesFor(large), Modifier.widthIn(max = 360.dp).fillMaxWidth().heightIn(min = large),
            contentPadding = ButtonDefaults.contentPaddingFor(large)) {
            Text(if (canContinue) t("continue") else t("play"), style = ButtonDefaults.textStyleFor(large))
        }
        val medium = ButtonDefaults.MediumContainerHeight
        var choosing by remember { mutableStateOf(false) }
        SecondButton(t("mode", "mode" to mode.label), Modifier.widthIn(max = 360.dp).fillMaxWidth(), medium) { choosing = true }
        Row(Modifier.widthIn(max = 360.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondButton(t("settings"), Modifier.weight(1f), medium, settings)
            SecondButton(t("stats"), Modifier.weight(1f), medium, stats)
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
            Text(t("game_mode"), Modifier.padding(8.dp), style = MaterialTheme.typography.headlineSmallEmphasized)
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
        TopIcon(R.drawable.ic_back, t("back"), back)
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
            ) { Text(label(option), maxLines = 1, autoSize = TextAutoSize.StepBased(9.sp, 14.sp)) } // Shrinks long words to fit.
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
    title = { Text(t("reminder_question")) },
    text = { Text(t("reminder_question_about")) },
    confirmButton = { TextButton({ answer(true) }) { Text(t("reminder_yes")) } },
    dismissButton = { TextButton({ answer(false) }) { Text(t("reminder_no")) } },
)

@Composable
fun PowerTip(answer: (Boolean) -> Unit) = AlertDialog(
    onDismissRequest = { answer(false) },
    title = { Text(t("power_title")) },
    text = { Text(t("power_about", "brand" to Build.MANUFACTURER.replaceFirstChar { it.uppercase() })) },
    confirmButton = { TextButton({ answer(true) }) { Text(t("power_yes")) } },
    dismissButton = { TextButton({ answer(false) }) { Text(t("power_no")) } },
)

@Composable
fun SettingsScreen(store: Store, vibrate: (Long, Int) -> Unit, setReminders: (Boolean) -> Unit, back: () -> Unit) = Page(t("settings"), back) {
    Panel {
        Text(t("difficulty"), style = MaterialTheme.typography.titleLargeEmphasized)
        Choice(Difficulty.entries, store.difficulty, { it.label }) { i, difficulty ->
            store.chooseDifficulty(difficulty)
            // A harder choice gives a longer, stronger buzz.
            vibrate(15L + 10L * i, 70 + 60 * i)
        }
        Text(store.difficulty.about, style = MaterialTheme.typography.bodyMedium)
    }
    Panel {
        Text(t("sensitivity"), style = MaterialTheme.typography.titleLargeEmphasized)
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
    SwitchPanel(t("vibration"), store.vibration) {
        store.chooseVibration(it)
        vibrate(30, 160) // Felt only when switching it on.
    }
    SwitchPanel(t("reminders"), store.reminders, t("reminders_about")) {
        setReminders(it)
        vibrate(20, 120)
    }
}

@Composable
fun StatsScreen(store: Store, back: () -> Unit) = Page(t("stats"), back) {
    val stats = store.stats
    var asking by remember { mutableStateOf(false) }
    Panel {
        Line(t("daily_streak"), days(stats.streakOn(today())))
        Line(t("longest_streak"), days(stats.longestStreak))
        Line(t("streak_freezes"), "${stats.settle(today()).freezes}")
        Line(t("mazes_finished"), "${stats.finished}")
        Line(t("falls"), "${stats.falls}")
        Line(t("total_time"), duration(stats.tenths))
    }
    Panel {
        Text(t("levels_beaten"), style = MaterialTheme.typography.titleLargeEmphasized)
        for (it in Difficulty.entries) Line(it.label, "${stats.beaten(it)}")
    }
    Panel {
        val level = stats.beaten(Difficulty.DYNAMIC) + 1
        val (cols, rows) = mazeSize(Difficulty.DYNAMIC, level, stats.ease)
        Text(t("dynamic_title"), style = MaterialTheme.typography.titleLargeEmphasized)
        Line(t("current_level"), "$level")
        Line(t("steps_easier"), "${stats.ease}")
        Line(t("next_size"), "$cols × $rows")
        Line(t("next_holes"), smallHolesText(level, stats.ease, cols * rows))
        Line(t("until_easier"), stats.lossesUntilEasier?.toString() ?: t("easiest"))
    }
    Panel {
        Text(t("best_times"), style = MaterialTheme.typography.titleLargeEmphasized)
        // Dynamic mazes differ too much for their times to be compared.
        for (it in Difficulty.entries - Difficulty.DYNAMIC) Line(it.label, stats.best[it]?.let(::clock) ?: t("no_time"))
    }
    TextButton({ asking = true }, enabled = stats != Stats()) { Text(t("reset_stats")) }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(t("reset_question")) },
        text = { Text(t("reset_about")) },
        confirmButton = { TextButton({ store.saveStats(Stats()); asking = false }) { Text(t("reset")) } },
        dismissButton = { TextButton({ asking = false }) { Text(t("cancel")) } },
    )
}

/** Exact until a maze is nearly full of holes. After that it depends on the maze, so it is an estimate. */
fun smallHolesText(level: Int, ease: Int, cells: Int): String {
    val planned = Difficulty.DYNAMIC.steps(level) * 2
    val room = (cells * SURE_TO_FIT).toInt()
    return if (planned <= room) "${easedHoles(planned, ease)}" else "~${easedHoles(minOf(planned, (cells * USUALLY_FITS).toInt()), ease)}"
}

@Composable
private fun Line(label: String, value: String) = Row(Modifier.fillMaxWidth()) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    Text(value, style = MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.primary)
}

// Shares of the squares that can hold a small hole, measured on many mazes.
private const val SURE_TO_FIT = 0.8f
private const val USUALLY_FITS = 0.93f

fun clock(tenths: Int): String = t("time_seconds", "s" to String.format(Locale.getDefault(), "%.1f", tenths / 10f))

private fun duration(tenths: Long): String {
    val s = tenths / 10
    return when {
        s >= 3600 -> t("time_hours", "h" to s / 3600, "m" to s / 60 % 60)
        s >= 60 -> t("time_minutes", "m" to s / 60, "s" to s % 60)
        else -> t("time_seconds", "s" to s)
    }
}
