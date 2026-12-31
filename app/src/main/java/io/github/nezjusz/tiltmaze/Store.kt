package io.github.nezjusz.tiltmaze

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class MazeSize(val label: String, val cols: Int, val rows: Int) {
    SMALL("Small", 5, 7), MEDIUM("Medium", 7, 10), LARGE("Large", 9, 13)
}

/** Best times are in tenths of a second; a missing one means that size was never finished. */
data class Stats(val finished: Int = 0, val falls: Int = 0, val tenths: Long = 0, val best: Map<MazeSize, Int> = emptyMap()) {
    fun withFall() = copy(falls = falls + 1)
    fun withFinish(size: MazeSize, time: Int) = copy(
        finished = finished + 1,
        tenths = tenths + time,
        best = best + (size to minOf(time, best[size] ?: time)),
    )
}

/** Settings and stats, saved on the phone only. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("tiltmaze", Context.MODE_PRIVATE)

    var size by mutableStateOf(MazeSize.entries.firstOrNull { it.name == prefs.getString("size", null) } ?: MazeSize.MEDIUM)
        private set
    var sensitivity by mutableStateOf(prefs.getFloat("sensitivity", 1f))
        private set
    var vibration by mutableStateOf(prefs.getBoolean("vibration", true))
        private set
    var stats by mutableStateOf(
        Stats(
            prefs.getInt("finished", 0), prefs.getInt("falls", 0), prefs.getLong("tenths", 0),
            MazeSize.entries.filter { prefs.contains("best_$it") }.associateWith { prefs.getInt("best_$it", 0) },
        )
    )
        private set

    fun chooseSize(value: MazeSize) { size = value; prefs.edit().putString("size", value.name).apply() }
    fun chooseSensitivity(value: Float) { sensitivity = value; prefs.edit().putFloat("sensitivity", value).apply() }
    fun chooseVibration(value: Boolean) { vibration = value; prefs.edit().putBoolean("vibration", value).apply() }

    fun saveStats(value: Stats) {
        stats = value
        prefs.edit().apply {
            putInt("finished", value.finished)
            putInt("falls", value.falls)
            putLong("tenths", value.tenths)
            for (s in MazeSize.entries) value.best[s]?.let { putInt("best_$s", it) } ?: remove("best_$s")
        }.apply()
    }
}
