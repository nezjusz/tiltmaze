package io.github.nezjusz.tiltmaze

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class GameTest {
    @Test fun everyMazeHasASafePathToTheExit() {
        for (seed in 1..500) {
            val m = Maze(7, 10, Random(seed))
            val path = m.pathFrom(m.start)
            assertEquals(m.exit, path.last())
            assertTrue(path.zipWithNext().all { (a, b) -> m.open(a, b) })
            assertTrue(path.none { it in m.holes })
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

    @Test fun everySizeCanBeFinished() {
        for (size in MazeSize.entries) for (seed in 1..100) {
            val m = Maze(size.cols, size.rows, Random(seed))
            assertEquals(m.exit, m.pathFrom(m.start).last())
        }
    }

    @Test fun statsKeepTheBestTimePerSize() {
        val s = Stats().withFall().withFinish(MazeSize.SMALL, 90).withFinish(MazeSize.SMALL, 120).withFinish(MazeSize.LARGE, 300)
        assertEquals(Stats(3, 1, 510, mapOf(MazeSize.SMALL to 90, MazeSize.LARGE to 300)), s)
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
}
