@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package io.github.nezjusz.tiltmaze

import android.icu.text.DateFormatSymbols
import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields

@Composable
fun StreakPill(stats: Stats, onClick: () -> Unit) {
    val today = today()
    val streak = stats.streakOn(today)
    val text = when {
        streak == 0 -> t("streak_none")
        stats.playedOn(today) -> t("streak", "days" to days(streak))
        today - 1 in stats.settle(today).frozen -> t("streak_frozen", "days" to days(streak))
        else -> t("streak_keep", "days" to days(streak))
    }
    Surface(onClick, shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.tertiaryContainer) {
        Text(text, Modifier.padding(horizontal = 20.dp, vertical = 12.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMediumEmphasized)
    }
}

/** A month at a time, with the days played, saved by a freeze, and missed. */
@Composable
fun StreakSheet(stats: Stats, close: () -> Unit) {
    val today = LocalDate.now()
    val settled = stats.settle(today.toEpochDay())
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    val first = settled.played.minOrNull()?.let(LocalDate::ofEpochDay)
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(days(settled.streakOn(today.toEpochDay())), style = MaterialTheme.typography.displaySmallEmphasized,
                color = MaterialTheme.colorScheme.primary)
            Text(t("longest_streak_count", "days" to days(settled.longestStreak)), style = MaterialTheme.typography.bodyLarge)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val earlier = first != null && month > YearMonth.from(first)
                IconButton({ month = month.minusMonths(1) }, IconButtonDefaults.shapes(), enabled = earlier) {
                    Icon(painterResource(R.drawable.ic_back), t("earlier_month"))
                }
                Text(month.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Texts.locale, "yLLLL"), Texts.locale)), Modifier.weight(1f),
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLargeEmphasized)
                IconButton({ month = month.plusMonths(1) }, IconButtonDefaults.shapes(), enabled = month < YearMonth.from(today)) {
                    Icon(painterResource(R.drawable.ic_back), t("later_month"), Modifier.graphicsLayer { rotationZ = 180f })
                }
            }
            Month(month, today, first, settled)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)) {
                for (kind in listOf(DayKind.PLAYED, DayKind.FROZEN, DayKind.MISSED)) Row(verticalAlignment = Alignment.CenterVertically) {
                    DayMark(kind, Modifier.size(18.dp)) {}
                    Text(kind.label, Modifier.padding(start = 6.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Text(t("freezes_count", "n" to "${settled.freezes}/$MAX_FREEZES"), style = MaterialTheme.typography.titleMediumEmphasized)
                    val left = LEVELS_PER_FREEZE - settled.totalLevels % LEVELS_PER_FREEZE
                    Text("${t("freeze_about")} ${if (settled.freezes >= MAX_FREEZES) t("freezes_full") else counted("next_freeze", left)}",
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

private enum class DayKind { PLAYED, FROZEN, MISSED, NONE;
    val label get() = if (this == NONE) "" else t(name.lowercase())
}

@Composable
private fun Month(month: YearMonth, today: LocalDate, first: LocalDate?, stats: Stats) {
    val start = WeekFields.of(LocalLocale.current.platformLocale).firstDayOfWeek
    val names = DateFormatSymbols(Texts.locale).getWeekdays(DateFormatSymbols.STANDALONE, DateFormatSymbols.SHORT) // Sunday is 1.
    val blanks = Math.floorMod(month.atDay(1).dayOfWeek.value - start.value, 7)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            for (i in 0L..6L) Text(names[start.plus(i).value % 7 + 1], Modifier.weight(1f),
                textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
        }
        for (week in 0 until (blanks + month.lengthOfMonth() + 6) / 7) Row {
            for (i in 0..6) {
                val number = week * 7 + i - blanks + 1
                Box(Modifier.weight(1f).height(38.dp), contentAlignment = Alignment.Center) {
                    if (number in 1..month.lengthOfMonth()) {
                        val date = month.atDay(number)
                        val day = date.toEpochDay()
                        val kind = when {
                            day in stats.played -> DayKind.PLAYED
                            day in stats.frozen -> DayKind.FROZEN
                            first != null && date > first && date < today -> DayKind.MISSED
                            else -> DayKind.NONE
                        }
                        val spoken = listOf("$number", if (date == today) t("today") else "", kind.label).filter { it.isNotEmpty() }.joinToString()
                        DayMark(kind, Modifier.size(36.dp).clearAndSetSemantics { contentDescription = spoken }, today = date == today) {
                            Text("$number", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

/** Every kind has its own shape as well as colour, so they can be told apart without seeing colours. */
@Composable
private fun DayMark(kind: DayKind, modifier: Modifier, today: Boolean = false, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape: Shape = when (kind) {
        DayKind.PLAYED -> MaterialShapes.Cookie9Sided.toShape()
        DayKind.FROZEN -> MaterialShapes.Gem.toShape()
        else -> CircleShape
    }
    val color = when (kind) {
        DayKind.PLAYED -> colors.primary
        DayKind.FROZEN -> FREEZE
        else -> Color.Transparent
    }
    val ink = when (kind) {
        DayKind.PLAYED -> colors.onPrimary
        DayKind.FROZEN -> Color(0xFF00344A)
        DayKind.MISSED -> colors.error
        DayKind.NONE -> colors.onSurfaceVariant
    }
    val border = when {
        kind == DayKind.MISSED -> BorderStroke(1.5.dp, colors.error)
        today && kind == DayKind.NONE -> BorderStroke(2.dp, colors.primary)
        else -> null
    }
    Surface(modifier, shape = shape, color = color, contentColor = ink, border = border) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

private val FREEZE = Color(0xFF8FD3F4) // Ice blue, with dark text in both themes.
