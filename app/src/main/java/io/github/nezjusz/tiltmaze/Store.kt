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
    val played: Set<Long> = emptySet(),
    val frozen: Set<Long> = emptySet(),
    val freezes: Int = 0,
) {
    /** How many levels have been beaten with this difficulty. */
    fun beaten(difficulty: Difficulty) = levels[difficulty] ?: 0

    /** Losses left until dynamic gets easier, or null if it is already as easy as it gets. */
    val lossesUntilEasier get() = if (ease < beaten(Difficulty.DYNAMIC)) maxOf(LOSSES_PER_STEP - lossesInRow, 1) else null

    val totalLevels get() = levels.values.sum()

    /**
     * Brings the streak up to date. [lastDay] is the last day played or frozen. The first missed day uses
     * a freeze if there is one, but never two days in a row; otherwise the streak ends.
     */
    fun settle(day: Long): Stats {
        if (streak == 0 || lastDay >= day - 1) return this
        val saved = if (freezes > 0 && lastDay !in frozen) copy(freezes = freezes - 1, frozen = frozen + (lastDay + 1), lastDay = lastDay + 1) else this
        return if (saved.lastDay >= day - 1) saved else saved.copy(streak = 0)
    }

    /** Days in a row with a beaten level. Yesterday's streak still stands until today is over. */
    fun streakOn(day: Long) = settle(day).streak
    fun playedOn(day: Long) = lastDay >= day

    fun withDay(day: Long): Stats {
        if (playedOn(day)) return this
        val settled = settle(day)
        val now = settled.streak + 1
        return settled.copy(streak = now, longestStreak = maxOf(now, longestStreak), lastDay = day, played = played + day)
    }

    fun withFall() = copy(falls = falls + 1)
    /** Every third loss in a row makes the dynamic difficulty one step easier, with fewer small holes. */
    fun withLoss(game: Game): Stats {
        if (game.difficulty != Difficulty.DYNAMIC) return this
        val losses = lossesInRow + 1
        return if (losses >= LOSSES_PER_STEP && ease < beaten(Difficulty.DYNAMIC)) copy(lossesInRow = 0, ease = ease + 1)
        else copy(lossesInRow = losses)
    }

    fun withWin(game: Game): Stats {
        val time = (game.time * 10).toInt()
        val d = game.difficulty
        val dynamic = d == Difficulty.DYNAMIC
        val newLevel = game.level == beaten(d) + 1
        return copy(
            freezes = if (newLevel && (totalLevels + 1) % LEVELS_PER_FREEZE == 0) minOf(freezes + 1, MAX_FREEZES) else freezes,
            finished = finished + 1,
            tenths = tenths + time,
            // Stars and darkness take longer, so those times are not compared.
            best = if (!game.mode.bestTimes) best else best + (d to minOf(time, best[d] ?: time)),
            // Beating an old level again does not count.
            levels = if (newLevel) levels + (d to game.level) else levels,
            lossesInRow = if (dynamic) 0 else lossesInRow,
            // A win without a fall takes back one step of help.
            ease = if (dynamic && game.falls == 0) maxOf(ease - 1, 0) else ease,
        )
    }
}

const val LOSSES_PER_STEP = 3
const val LEVELS_PER_FREEZE = 20
const val MAX_FREEZES = 2 // So that they cannot be saved up to skip every other day.

/** The calendar day on this phone. */
fun today() = LocalDate.now().toEpochDay()

/** Settings and stats, saved on the phone only. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("tiltmaze", Context.MODE_PRIVATE)

    private fun daySet(name: String) = prefs.getStringSet(name, null).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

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
            daySet("played_days"), daySet("frozen_days"), prefs.getInt("freezes", 0),
        )
    )
        private set

    init {
        val s = stats
        if (s.played.isEmpty() && s.streak > 0) saveStats(s.copy(played = (s.lastDay - s.streak + 1..s.lastDay).toSet()))
    }

    /** Uses a freeze or ends the streak if days were missed. */
    fun settle() { stats.settle(today()).let { if (it != stats) saveStats(it) } }

    fun chooseDifficulty(value: Difficulty) { difficulty = value; prefs.edit().putString("difficulty", value.name).apply() }
    fun chooseMode(value: Mode) { mode = value; prefs.edit().putString("mode", value.name).apply() }
    fun chooseSensitivity(value: Float) { sensitivity = value; prefs.edit().putFloat("sensitivity", value).apply() }
    fun chooseReminders(value: Boolean) { reminders = value; prefs.edit().putBoolean("reminders", value).apply() }
    val powerTips get() = prefs.getInt("power_tips", 0)
    fun countPowerTips(shown: Int) = prefs.edit().putInt("power_tips", shown).apply()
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
            putStringSet("played_days", value.played.map { it.toString() }.toSet())
            putStringSet("frozen_days", value.frozen.map { it.toString() }.toSet())
            putInt("freezes", value.freezes)
            for (s in Difficulty.entries) {
                value.best[s]?.let { putInt("fastest_$s", it) } ?: remove("fastest_$s")
                value.levels[s]?.let { putInt("levels_$s", it) } ?: remove("levels_$s")
            }
        }.apply()
    }
}
