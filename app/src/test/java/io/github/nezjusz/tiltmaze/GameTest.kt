package io.github.nezjusz.tiltmaze

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.random.Random

class GameTest {
    @Test fun everyMazeHasASafePathToTheExit() {
        for (seed in 1..500) {
            val m = Maze(7, 10, Random(seed))
            val path = m.pathFrom(m.start)
            assertEquals(m.exit, path.last())
            assertTrue(path.zipWithNext().all { (a, b) -> m.open(a, b) })
            assertTrue(path.none { c -> m.holes.any { it.x == c.x + 0.5f && it.y == c.y + 0.5f } })
        }
    }

    @Test fun ballNeverPassesThroughWalls() {
        for (seed in 1..60) {
            val r = Random(seed)
            val g = Game(Maze(7, 10, r))
            repeat(2000) {
                val before = Cell(g.x.toInt(), g.y.toInt())
                val falling = g.hole != null
                g.step(1 / 60f, r.nextFloat() * 160 - 80, r.nextFloat() * 160 - 80)
                val after = Cell(g.x.toInt(), g.y.toInt())
                assertTrue(g.x in 0f..7f && g.y in 0f..10f)
                if (!falling && before != after &&
                    kotlin.math.abs(before.x - after.x) + kotlin.math.abs(before.y - after.y) == 1
                ) assertTrue("seed $seed: $before to $after", g.maze.open(before, after))
            }
        }
    }

    @Test fun aSteeredBallCanWin() {
        for (seed in 1..100) {
            val g = Game(Maze(7, 10, Random(seed)))
            var i = 0
            while (!g.won && i++ < 20000) {
                val path = g.maze.pathFrom(Cell(g.x.toInt(), g.y.toInt()))
                val t = path.getOrElse(1) { path[0] }
                g.step(1 / 60f, (t.x + 0.5f - g.x) * 12 - g.vx * 6, (t.y + 0.5f - g.y) * 12 - g.vy * 6)
            }
            assertTrue("seed $seed", g.won)
        }
    }

    @Test fun centredPhoneKeepsTheBallStill() {
        assertEquals(0f to 0f, push(0f, 0f))
        val g = Game(Maze(7, 10, Random(1)))
        repeat(300) { g.step(1 / 60f, 0f, 0f) }
        assertEquals(0.5f, g.x, 0f)
        assertEquals(0.5f, g.y, 0f)
    }

    @Test fun steeperTiltPushesMoreThanInProportion() {
        assertTrue(push(6f, 0f).first > 2.5f * push(3f, 0f).first)
        assertTrue(push(-3f, 0f).first < 0f)
    }

    @Test fun ballComesBackAfterFalling() {
        for (seed in 1..60) {
            val r = Random(seed)
            val g = Game(Maze(7, 10, r))
            var i = 0
            while (g.hole == null && !g.won && i++ < 20000) g.step(1 / 60f, r.nextFloat() * 160 - 80, r.nextFloat() * 160 - 80)
            if (g.hole == null) continue
            assertEquals(1, g.falls)
            repeat(40) { g.step(1 / 60f, 0f, 0f) }
            assertNull(g.hole)
            assertEquals(1, g.falls)
            assertEquals(0.5f, g.x, 0f)
            return
        }
        fail("the ball never fell")
    }

    @Test fun onlyUpwardTiltIsBoosted() {
        assertEquals(-3.2f, easierUp(-2f), 0.001f)
        // Tipping 10 degrees past flat pushes harder than 25 degrees to the side.
        assertTrue(-push(0f, easierUp(-1.70f - CENTRE_Y)).second > push(4.14f, 0f).first)
        assertEquals(2f, easierUp(2f), 0f)
        assertEquals(0f, easierUp(0f), 0f)
    }

    /** Steers through the stars, if any, and then to the exit. */
    private fun steer(g: Game, seconds: Int = 600) {
        var i = 0
        while (!g.over && i++ < seconds * 60) {
            val here = Cell(g.x.toInt(), g.y.toInt())
            val goal = if (g.mode == Mode.STARS) g.maze.stars.firstOrNull { it !in g.collected } ?: g.maze.exit else g.maze.exit
            val from = hashMapOf(goal to goal)
            val queue = ArrayDeque(listOf(goal))
            while (here !in from) {
                val c = queue.removeFirst()
                for (n in listOf(Cell(c.x + 1, c.y), Cell(c.x - 1, c.y), Cell(c.x, c.y + 1), Cell(c.x, c.y - 1)))
                    if (g.maze.open(c, n) && n !in from) { from[n] = c; queue += n }
            }
            val t = from.getValue(here)
            g.step(1 / 60f, (t.x + 0.5f - g.x) * 12 - g.vx * 8, (t.y + 0.5f - g.y) * 12 - g.vy * 8)
        }
    }

    @Test fun starsCanAlwaysBeCollected() {
        for (d in listOf(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD)) for (seed in 1..15) {
            val g = Game(mazeFor(d, 1, Random(seed)), d, 1, Mode.STARS)
            assertEquals(3, g.maze.stars.toSet().size)
            assertFalse(g.exitOpen)
            steer(g)
            assertTrue("$d seed $seed", g.won && g.collected.size == 3)
        }
    }

    @Test fun timedModeCanBeWonAndLost() {
        for (d in listOf(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD)) for (seed in 1..15) {
            val g = Game(mazeFor(d, 1, Random(seed)), d, 1, Mode.TIMED)
            steer(g)
            assertTrue("$d seed $seed", g.won)
        }
        val idle = Game(mazeFor(Difficulty.EASY, 1, Random(1)), Difficulty.EASY, 1, Mode.TIMED)
        repeat(60 * 200) { idle.step(1 / 60f, 0f, 0f) }
        assertTrue(idle.timeUp && !idle.won)
        assertEquals(idle.limit, idle.time, 0f)
    }

    private fun wonGame(d: Difficulty, level: Int, mode: Mode = Mode.DEFAULT) = Game(Maze(7, 10, Random(level)), d, level, mode).also { steer(it) }

    @Test fun statsKeepTheBestTimeAndLevels() {
        val first = wonGame(Difficulty.EASY, 1)
        val s = Stats().withFall().withWin(first).withWin(first).withWin(wonGame(Difficulty.HARD, 1))
        assertEquals(3, s.finished)
        assertEquals(1, s.beaten(Difficulty.EASY)) // The same level counts once.
        assertEquals(1, s.beaten(Difficulty.HARD))
        assertEquals((first.time * 10).toInt(), s.best[Difficulty.EASY])
        assertEquals(2, s.withWin(wonGame(Difficulty.EASY, 2)).beaten(Difficulty.EASY))
        for (mode in listOf(Mode.STARS, Mode.LIGHTS_OUT)) assertNull(Stats().withWin(wonGame(Difficulty.EASY, 1, mode)).best[Difficulty.EASY])
    }

    @Test fun dynamicEasesOffAfterThreeLossesInARow() {
        val d = Difficulty.DYNAMIC
        val g = Game(Maze(7, 10, Random(1)), d, 6)
        val s = Stats(levels = mapOf(d to 5))
        val two = s.withLoss(g).withLoss(g)
        assertEquals(0, two.ease)
        assertEquals(1, two.withLoss(g).ease)
        assertEquals(4, d.steps(6, 1))
        assertEquals(5, two.withLoss(g).beaten(d)) // Levels are never lost.
        val won = wonGame(d, 6)
        assertEquals(0, two.withWin(won).lossesInRow)
        if (won.falls == 0) assertEquals(0, two.withLoss(g).withWin(won).ease)
        // Nothing is easier than level 1, and the fixed difficulties never change.
        assertEquals(0, Stats().withLoss(g).withLoss(g).withLoss(g).ease)
        assertEquals(s, s.withLoss(Game(g.maze, Difficulty.HARD, 1)))
    }

    @Test fun progressMovesWithoutJumps() {
        for (seed in 1..100) {
            val g = Game(Maze(7, 10, Random(seed)))
            val length = g.maze.pathFrom(g.maze.start).size - 1
            assertEquals(0f, g.maze.progress(g.x, g.y), 0.001f)
            assertEquals(1f, g.maze.progress(g.maze.exit.x + 0.5f, g.maze.exit.y + 0.5f), 0.001f)
            var last = 0f
            var i = 0
            while (!g.won && i++ < 20000) {
                val path = g.maze.pathFrom(Cell(g.x.toInt(), g.y.toInt()))
                val t = path.getOrElse(1) { path[0] }
                g.step(1 / 60f, (t.x + 0.5f - g.x) * 12 - g.vx * 6, (t.y + 0.5f - g.y) * 12 - g.vy * 6)
                val now = g.maze.progress(g.x, g.y)
                assertTrue("seed $seed", kotlin.math.abs(now - last) * length < 0.5f) // Whole cells would jump by 1.
                last = now
            }
            assertTrue(g.won)
        }
    }

    @Test fun levelsStartAtTheNormalGameAndKeepGettingHarder() {
        val first = mazeFor(Difficulty.DYNAMIC, 1, Random(1))
        assertEquals(7 to 10, first.cols to first.rows)
        assertTrue(first.holes.all { it.r == HOLE_RADIUS })
        fun edges(level: Int) = mazeFor(Difficulty.DYNAMIC, level, Random(1)).holes.count { it.r == EDGE_HOLE_RADIUS }
        for (level in 1..8) assertEquals(2 * (level - 1), edges(level))
        assertEquals(7 to 11, mazeFor(Difficulty.DYNAMIC, 2, Random(1)).let { it.cols to it.rows })
        assertEquals(8 to 11, mazeFor(Difficulty.DYNAMIC, 3, Random(1)).let { it.cols to it.rows })
        // On average, later levels have more dead ends and more holes.
        fun holes(level: Int) = (1..200).sumOf { mazeFor(Difficulty.DYNAMIC, level, Random(it)).holes.size } / 200f
        val averages = listOf(1, 3, 5, 8, 12, 16, 25).map(::holes)
        fun confusion(level: Int) = (1..60).sumOf { mazeFor(Difficulty.DYNAMIC, level, Random(it)).confusion() } / 60f
        val misleading = listOf(1, 3, 6, 10, 16, 25).map(::confusion)
        println("holes per level: $averages, misleading: $misleading")
        assertTrue("$misleading", misleading.zipWithNext().all { (a, b) -> b > a })
        // Holes must not give the way out away: some dead ends are empty, some small holes are off the way.
        val m = mazeFor(Difficulty.HARD, 1, Random(1))
        val way = m.pathFrom(m.start)
        assertTrue(m.holes.any { it.r == EDGE_HOLE_RADIUS && Cell(it.x.toInt(), it.y.toInt()) !in way })
        assertTrue("$averages", averages.zipWithNext().all { (a, b) -> b > a })
        assertEquals(15, mazeFor(Difficulty.DYNAMIC, 500, Random(1)).cols)
    }

    @Test fun everyLevelCanBeBeaten() {
        for (difficulty in Difficulty.entries) for (level in listOf(1, 2, 5, 10, 20, 40, 100)) for (seed in 1..8) {
            val g = Game(mazeFor(difficulty, level, Random(seed)), difficulty, level)
            var i = 0
            while (!g.won && i++ < 40000) {
                val path = g.maze.pathFrom(Cell(g.x.toInt(), g.y.toInt()))
                val t = path.getOrElse(1) { path[0] }
                g.step(1 / 60f, (t.x + 0.5f - g.x) * 12 - g.vx * 8, (t.y + 0.5f - g.y) * 12 - g.vy * 8)
            }
            assertTrue("$difficulty level $level seed $seed, falls ${g.falls}", g.won)
        }
    }

    @Test fun streakGrowsDailyAndEndsAfterAMissedDay() {
        val two = Stats().withDay(100).withDay(100).withDay(101)
        assertEquals(2, two.streakOn(101))
        assertEquals(2, two.streakOn(102)) // Not lost until the day is over.
        assertFalse(two.playedOn(102))
        assertEquals(0, two.streakOn(103))
        val again = two.withDay(103)
        assertEquals(1, again.streakOn(103))
        assertEquals(2, again.longestStreak)
    }

    @Test fun fixedDifficultiesStayTheSameAndAreInOrder() {
        for (d in listOf(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD)) assertEquals(d.steps(1), d.steps(50))
        val sizes = listOf(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD).map { mazeFor(it, 1, Random(1)).let { m -> m.cols to m.rows } }
        assertEquals(listOf(7 to 10, 9 to 13, 14 to 17), sizes)
        assertEquals(Difficulty.EASY.steps(1), Difficulty.DYNAMIC.steps(1))
    }

    @Test fun reminderComesTheSameEveningOrTheNext() {
        val noon = java.time.ZonedDateTime.parse("2026-12-31T12:00:00+01:00[Europe/Warsaw]")
        assertEquals("2026-12-31T19:00", nextReminder(noon).toLocalDateTime().toString())
        assertEquals("2027-01-01T19:00", nextReminder(noon.withHour(19)).toLocalDateTime().toString())
        assertEquals("2027-01-01T19:00", nextReminder(noon.withHour(23)).toLocalDateTime().toString())
    }

    @Test fun aFreezeSavesOneMissedDayButNotTwo() {
        val s = Stats(freezes = 2).withDay(100).withDay(101)
        val back = s.withDay(103) // Day 102 was missed.
        assertEquals(3, back.streak)
        assertEquals(setOf(102L), back.frozen)
        assertEquals(1, back.freezes)
        assertEquals(setOf(100L, 101L, 103L), back.played)
        // Two missed days in a row end the streak, even with another freeze left.
        assertEquals(2, s.streakOn(103))
        assertEquals(0, s.streakOn(104))
        assertEquals(1, s.settle(104).freezes)
        assertEquals(1, s.withDay(104).streak)
        // Checking every day or only later gives the same result.
        assertEquals(s.settle(110), s.settle(103).settle(104).settle(110))
        // Nothing is used without a streak, or on a day that is not over.
        assertEquals(3, Stats(freezes = 3).settle(500).freezes)
        assertEquals(s, s.settle(102))
    }

    @Test fun everyTwentiethLevelGivesAFreeze() {
        val e = Difficulty.EASY
        val s = Stats(levels = mapOf(e to 10, Difficulty.HARD to 9))
        val twenty = s.withWin(wonGame(e, 11))
        assertEquals(1, twenty.freezes)
        assertEquals(1, twenty.withWin(wonGame(e, 11)).freezes) // Beating it again gives nothing.
        assertEquals(1, twenty.withWin(wonGame(e, 12)).freezes)
        assertEquals(2, s.copy(freezes = 1).withWin(wonGame(e, 11)).freezes)
        assertEquals(MAX_FREEZES, s.copy(freezes = 2).withWin(wonGame(e, 11)).freezes)
        // A freeze earned today cannot repair a streak that was already lost.
        val lost = s.copy(streak = 5, lastDay = 100)
        val today = lost.settle(102).withWin(wonGame(e, 11)).withDay(102)
        assertEquals(1 to 1, today.streak to today.freezes)
    }

    @Test fun languageFilesMatchTheEnglishOne() {
        val files = File("src/main/assets/languages").listFiles()!!.associate { it.nameWithoutExtension to parseTexts(it.readText()) }
        val english = files.getValue("en")
        fun gaps(text: String) = Regex("\\{\\w+\\}").findAll(text).map { it.value }.toSet()
        for ((language, texts) in files) for ((key, forms) in texts) {
            val original = english[key] ?: throw AssertionError("$language.json: \"$key\" is not in en.json")
            assertTrue("$language.json: \"$key\" needs an \"other\" form", "other" in forms)
            assertTrue("$language.json: \"$key\" has an unknown plural form", setOf("zero", "one", "two", "few", "many", "other").containsAll(forms.keys))
            for (text in forms.values) assertEquals("$language.json: \"$key\" must keep the same {names}", gaps(original.getValue("other")), gaps(text))
        }
    }

    @Test fun everyStepOfHelpRemovesAFifthOfTheSmallHolesOrTwo() {
        assertEquals(listOf(100, 80, 64), (0..2).map { easedHoles(100, it) })
        assertEquals(listOf(6, 4, 2, 0, 0), (0..4).map { easedHoles(6, it) })
        assertEquals(0, easedHoles(1, 1))
        fun small(d: Difficulty, level: Int, ease: Int) =
            (1..60).sumOf { mazeFor(d, level, Random(it), ease).holes.count { h -> h.r == EDGE_HOLE_RADIUS } } / 60f
        // Also on levels so high that no more holes fit.
        for (level in listOf(40, 100, 400)) assertEquals(0.8f, small(Difficulty.DYNAMIC, level, 1) / small(Difficulty.DYNAMIC, level, 0), 0.02f)
        assertEquals(small(Difficulty.HARD, 1, 0), small(Difficulty.HARD, 1, 3), 0f) // Only dynamic gets help.
    }

    @Test fun theStatsDescribeTheNextDynamicMaze() {
        val d = Difficulty.DYNAMIC
        for (level in listOf(1, 2, 5, 12, 24, 60, 100, 110, 200, 400)) for (ease in listOf(0, 1, 3, 15).filter { it < level }) for (seed in 1..8) {
            val maze = mazeFor(d, level, Random(seed), ease)
            assertEquals(mazeSize(d, level, ease), maze.cols to maze.rows)
            val real = maze.holes.count { it.r == EDGE_HOLE_RADIUS }
            val shown = smallHolesText(level, ease, maze.cols * maze.rows)
            if (shown.startsWith("~")) assertEquals("level $level ease $ease", shown.drop(1).toFloat(), real.toFloat(), 3f + real * 0.06f)
            else assertEquals("level $level ease $ease", shown.toInt(), real)
        }
    }

    @Test fun lossesUntilEasierCountsDown() {
        val g = wonGame(Difficulty.DYNAMIC, 1)
        val s = Stats(levels = mapOf(Difficulty.DYNAMIC to 1))
        assertEquals(listOf(3, 2, 1, null), listOf(s, s.withLoss(g), s.withLoss(g).withLoss(g), s.withLoss(g).withLoss(g).withLoss(g)).map { it.lossesUntilEasier })
        assertNull(Stats().lossesUntilEasier)
    }

    @Test fun phonesThatStopAppsGetTheirGuide() {
        assertEquals("https://dontkillmyapp.com/xiaomi", powerGuide("Xiaomi", "POCO", "2311DRK48G"))
        assertEquals("https://dontkillmyapp.com/huawei", powerGuide("HONOR", "HONOR", "ANY-NX1"))
        assertEquals("https://dontkillmyapp.com/tecno", powerGuide("INFINIX MOBILITY LIMITED", "Infinix", "X6833B"))
        assertNull(powerGuide("Google", "google", "Pixel 9"))
        assertNull(powerGuide("Huawei", "google", "Nexus 6P"))
        assertNull(powerGuide("Xiaomi", "xiaomi", "Mi A1"))
    }

    @Test fun thePowerTipComesTwiceAtMost() {
        assertTrue(powerTipDue(0, false))
        assertFalse(powerTipDue(1, false)) // The second time only if a reminder did not come.
        assertTrue(powerTipDue(1, true))
        assertFalse(powerTipDue(2, true))
        val hour = 3_600_000L
        assertFalse(missedReminder(0, 100 * hour))
        assertFalse(missedReminder(100 * hour, 101 * hour)) // Android may be a little late.
        assertTrue(missedReminder(100 * hour, 103 * hour))
    }
}
