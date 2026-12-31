package io.github.nezjusz.tiltmaze

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

const val BALL_RADIUS = 0.24f
const val HOLE_RADIUS = 0.28f
const val WALL_HALF = 0.06f

data class Cell(val x: Int, val y: Int)
class Wall(val x1: Float, val y1: Float, val x2: Float, val y2: Float)

/** A random maze. One cell is 1 x 1. Holes are only in dead ends, so the exit is always reachable. */
class Maze(val cols: Int, val rows: Int, random: Random) {
    private val links = HashMap<Cell, MutableSet<Cell>>()
    val start = Cell(0, 0)
    val exit: Cell
    val holes: List<Cell>
    val walls: List<Wall>
    private val toExit: Map<Cell, Int>

    init {
        val stack = ArrayDeque(listOf(start))
        val seen = hashSetOf(start)
        while (stack.isNotEmpty()) {
            val here = stack.last()
            val next = around(here).filter { it !in seen }.randomOrNull(random)
            if (next == null) {
                stack.removeLast()
            } else {
                links.getOrPut(here) { hashSetOf() } += next
                links.getOrPut(next) { hashSetOf() } += here
                seen += next
                stack += next
            }
        }
        exit = distances(start).maxBy { it.value }.key
        toExit = distances(exit)
        holes = links.keys.filter { links.getValue(it).size == 1 && it != start && it != exit }
        walls = buildList {
            val w = cols.toFloat()
            val h = rows.toFloat()
            add(Wall(0f, 0f, w, 0f)); add(Wall(0f, h, w, h))
            add(Wall(0f, 0f, 0f, h)); add(Wall(w, 0f, w, h))
            for (y in 0 until rows) for (x in 0 until cols) {
                val c = Cell(x, y)
                if (x + 1 < cols && !open(c, Cell(x + 1, y))) add(Wall(x + 1f, y.toFloat(), x + 1f, y + 1f))
                if (y + 1 < rows && !open(c, Cell(x, y + 1))) add(Wall(x.toFloat(), y + 1f, x + 1f, y + 1f))
            }
        }
    }

    private fun around(c: Cell) =
        listOf(Cell(c.x + 1, c.y), Cell(c.x - 1, c.y), Cell(c.x, c.y + 1), Cell(c.x, c.y - 1))
            .filter { it.x in 0 until cols && it.y in 0 until rows }

    fun open(a: Cell, b: Cell) = links[a]?.contains(b) == true

    private fun distances(from: Cell): Map<Cell, Int> {
        val found = hashMapOf(from to 0)
        val queue = ArrayDeque(listOf(from))
        while (queue.isNotEmpty()) {
            val c = queue.removeFirst()
            for (n in links.getValue(c)) if (n !in found) {
                found[n] = found.getValue(c) + 1
                queue += n
            }
        }
        return found
    }

    fun pathFrom(from: Cell): List<Cell> = generateSequence(from) { c ->
        links.getValue(c).firstOrNull { toExit.getValue(it) < toExit.getValue(c) }
    }.toList()

    /** 0 at the start, 1 at the exit. Follows the ball within each cell, so it does not jump between cells. */
    fun progress(x: Float, y: Float): Float {
        val c = Cell(x.toInt().coerceIn(0, cols - 1), y.toInt().coerceIn(0, rows - 1))
        val here = toExit.getValue(c)
        var left = here.toFloat()
        for (n in links.getValue(c)) {
            val towards = (x - c.x - 0.5f) * (n.x - c.x) + (y - c.y - 0.5f) * (n.y - c.y)
            if (towards > 0f) left += towards * (toExit.getValue(n) - here)
        }
        return (1f - left / toExit.getValue(start)).coerceIn(0f, 1f)
    }
}

enum class Event { WALL, FELL, WON }

/** A knock against a wall, kept for a moment so that it can be drawn. */
class Hit(val x: Float, val y: Float, val at: Float, val strength: Float)

const val FALL_SECONDS = 0.6f
const val WIN_SECONDS = 0.7f
private const val MAX_SPEED = 16f

/** Turns a tilt (gravity along one screen axis pair, m/s2) into a push. Steep tilts push much harder. */
fun push(tiltX: Float, tiltY: Float): Pair<Float, Float> {
    val m = hypot(tiltX, tiltY)
    val dead = 0.12f // Under one degree: a phone held at the centre keeps the ball still.
    if (m <= dead) return 0f to 0f
    val t = m - dead
    val force = 1.8f * t + 0.28f * t * t
    return tiltX / m * force to tiltY / m * force
}

/** Gravity along the screen when its top edge is raised 12 degrees, which is how people tend to hold a phone. */
const val CENTRE_Y = 2.04f

/** Rolling up means tipping the screen out of sight, so upward tilts count for more. */
fun easierUp(tiltY: Float) = if (tiltY < 0f) tiltY * 1.6f else tiltY

class Game(val maze: Maze) {
    var x = 0f; private set
    var y = 0f; private set
    var vx = 0f; private set
    var vy = 0f; private set
    var time = 0f; private set
    var falls = 0; private set
    var won = false; private set

    /** Runs all the time, also after winning; animations use it. */
    var clock = 0f; private set
    var hole: Cell? = null; private set
    var caughtAt = 0f; private set
    var spawnedAt = 0f; private set
    var lastImpact = 0f; private set
    val hits = ArrayDeque<Hit>()
    val trail = ArrayDeque<Pair<Float, Float>>()

    init { respawn() }

    private fun respawn() {
        x = maze.start.x + 0.5f; y = maze.start.y + 0.5f
        vx = 0f; vy = 0f
        hole = null
        spawnedAt = clock
        trail.clear()
    }

    /** Moves the ball. The acceleration is in cells per second squared. */
    fun step(seconds: Float, ax: Float, ay: Float): Event? {
        val dt = min(seconds, 0.05f)
        clock += dt
        while (hits.isNotEmpty() && clock - hits.first().at > 0.5f) hits.removeFirst()
        if (won) return null
        time += dt
        if (hole != null) {
            if (clock - caughtAt >= FALL_SECONDS) respawn()
            return null
        }
        trail += x to y
        while (trail.size > 14) trail.removeFirst()
        var event: Event? = null
        // Small steps, so that a fast ball cannot jump through a wall.
        val steps = max(1, (dt / 0.004f).toInt())
        val h = dt / steps
        repeat(steps) {
            vx += ax * h
            vy += ay * h
            // Rolling friction stops a slow ball; drag holds back a fast one.
            val speed = hypot(vx, vy)
            if (speed > 0f) {
                val slower = (speed - (0.35f + 0.8f * speed) * h).coerceIn(0f, MAX_SPEED)
                vx *= slower / speed
                vy *= slower / speed
            }
            x += vx * h
            y += vy * h
            val impact = collide()
            if (impact > 1.2f) {
                event = Event.WALL
                lastImpact = impact
            }
            maze.holes.firstOrNull { near(it, HOLE_RADIUS) }?.let {
                falls++
                hole = it
                caughtAt = clock
                return Event.FELL
            }
            if (near(maze.exit, 0.3f)) {
                won = true
                caughtAt = clock
                return Event.WON
            }
        }
        return event
    }

    private fun near(c: Cell, distance: Float) = hypot(x - c.x - 0.5f, y - c.y - 0.5f) < distance

    /** Pushes the ball out of walls and returns the hardest impact speed. */
    private fun collide(): Float {
        var impact = 0f
        val reach = BALL_RADIUS + WALL_HALF
        for (w in maze.walls) {
            val dx = x - x.coerceIn(w.x1, w.x2)
            val dy = y - y.coerceIn(w.y1, w.y2)
            val d = hypot(dx, dy)
            if (d >= reach || d == 0f) continue
            val nx = dx / d
            val ny = dy / d
            x += nx * (reach - d)
            y += ny * (reach - d)
            val speed = -(vx * nx + vy * ny)
            if (speed > 0f) {
                impact = max(impact, speed)
                // Hard knocks bounce, gentle contact just rolls along the wall.
                val bounce = if (speed > 1.2f) 0.42f else 0f
                vx += nx * speed * (1f + bounce)
                vy += ny * speed * (1f + bounce)
                if (speed > 1.2f) {
                    hits += Hit(x - nx * BALL_RADIUS, y - ny * BALL_RADIUS, clock, (speed / 10f).coerceIn(0.2f, 1f))
                    if (hits.size > 12) hits.removeFirst()
                }
            }
        }
        return impact
    }
}
