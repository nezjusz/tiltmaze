package io.github.nezjusz.tiltmaze

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate

/** Best times are in tenths of a second; a missing one means that difficulty was never finished. */
data class Stats(val finished: Int = 0, val falls: Int = 0, val tenths: Long = 0, val best: Map<Difficulty, Int> = emptyMap(),
    val levels: Map<Difficulty, Int> = emptyMap(),
    val streak: Int = 0,
    val longestStreak: Int = 0,
    val lastDay: Long = 0,
    val lossesInRow: Int = 0,
    val ease: Int = 0,
) {
    /** How many levels have been beaten with this difficulty. */
    fun beaten(difficulty: Difficulty) = levels[difficulty] ?: 0

    /** Days in a row with a beaten level. Yesterday's streak still stands until today is over. */
    fun streakOn(day: Long) = if (lastDay >= day - 1) streak else 0
    fun playedOn(day: Long) = lastDay >= day

    fun withDay(day: Long): Stats {
        if (playedOn(day)) return this
        val now = streakOn(day) + 1
        return copy(streak = now, longestStreak = maxOf(now, longestStreak), lastDay = day)
    }

    fun withFall() = copy(falls = falls + 1)
    /** Every third loss in a row makes the dynamic difficulty one step easier. */
    fun withLoss(game: Game): Stats {
        if (game.difficulty != Difficulty.DYNAMIC) return this
        val losses = lossesInRow + 1
        return if (losses >= 3 && ease < beaten(Difficulty.DYNAMIC)) copy(lossesInRow = 0, ease = ease + 1)
        else copy(lossesInRow = losses)
    }

    fun withWin(game: Game): Stats {
        val time = (game.time * 10).toInt()
        val d = game.difficulty
        val dynamic = d == Difficulty.DYNAMIC
        return copy(
            finished = finished + 1,
            tenths = tenths + time,
            // Collecting stars takes longer, so those times are not compared.
            best = if (game.mode == Mode.STARS) best else best + (d to minOf(time, best[d] ?: time)),
            // Beating an old level again does not count.
            levels = if (game.level == beaten(d) + 1) levels + (d to game.level) else levels,
            lossesInRow = if (dynamic) 0 else lossesInRow,
            // A win without a fall takes back one step of help.
            ease = if (dynamic && game.falls == 0) maxOf(ease - 1, 0) else ease,
        )
    }
}

/** The calendar day on this phone. */
fun today() = LocalDate.now().toEpochDay()

fun days(count: Int) = if (count == 1) "1 day" else "$count days"

/** Settings and stats, saved on the phone only. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("tiltmaze", Context.MODE_PRIVATE)

    init {
        // Up to 1.7 there were maze sizes instead; the medium one is what is now called easy.
        if (prefs.contains("best_MEDIUM")) {
            prefs.edit().putInt("fastest_EASY", prefs.getInt("best_MEDIUM", 0)).remove("best_MEDIUM").apply()
        }
    }

    var difficulty by mutableStateOf(Difficulty.entries.firstOrNull { it.name == prefs.getString("difficulty", null) } ?: Difficulty.DYNAMIC)
        private set
    var mode by mutableStateOf(Mode.entries.firstOrNull { it.name == prefs.getString("mode", null) } ?: Mode.DEFAULT)
        private set
    var sensitivity by mutableStateOf(prefs.getFloat("sensitivity", 1f))
        private set
    var reminders by mutableStateOf(prefs.getBoolean("reminders", false))
        private set
    var askedReminders by mutableStateOf(prefs.getBoolean("asked_reminders", false))
        private set
    var vibration by mutableStateOf(prefs.getBoolean("vibration", true))
        private set
    var stats by mutableStateOf(
        Stats(
            prefs.getInt("finished", 0), prefs.getInt("falls", 0), prefs.getLong("tenths", 0),
            Difficulty.entries.filter { prefs.contains("fastest_$it") }.associateWith { prefs.getInt("fastest_$it", 0) },
            Difficulty.entries.filter { prefs.contains("levels_$it") }.associateWith { prefs.getInt("levels_$it", 0) },
            prefs.getInt("streak", 0), prefs.getInt("longest_streak", 0), prefs.getLong("last_day", 0),
            prefs.getInt("losses_in_row", 0), prefs.getInt("ease", 0),
        )
    )
        private set

    fun chooseDifficulty(value: Difficulty) { difficulty = value; prefs.edit().putString("difficulty", value.name).apply() }
    fun chooseMode(value: Mode) { mode = value; prefs.edit().putString("mode", value.name).apply() }
    fun chooseSensitivity(value: Float) { sensitivity = value; prefs.edit().putFloat("sensitivity", value).apply() }
    fun chooseReminders(value: Boolean) { reminders = value; prefs.edit().putBoolean("reminders", value).apply() }
    fun rememberAsked() { askedReminders = true; prefs.edit().putBoolean("asked_reminders", true).apply() }
    fun chooseVibration(value: Boolean) { vibration = value; prefs.edit().putBoolean("vibration", value).apply() }

    fun saveStats(value: Stats) {
        stats = value
        prefs.edit().apply {
            putInt("finished", value.finished)
            putInt("falls", value.falls)
            putLong("tenths", value.tenths)
            putInt("streak", value.streak)
            putInt("longest_streak", value.longestStreak)
            putLong("last_day", value.lastDay)
            putInt("losses_in_row", value.lossesInRow)
            putInt("ease", value.ease)
            for (s in Difficulty.entries) {
                value.best[s]?.let { putInt("fastest_$s", it) } ?: remove("fastest_$s")
                value.levels[s]?.let { putInt("levels_$s", it) } ?: remove("levels_$s")
            }
        }.apply()
    }
}
