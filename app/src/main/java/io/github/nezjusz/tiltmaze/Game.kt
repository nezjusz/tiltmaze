package io.github.nezjusz.tiltmaze

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

const val BALL_RADIUS = 0.24f
const val HOLE_RADIUS = 0.28f
const val EDGE_HOLE_RADIUS = 0.16f
const val WALL_HALF = 0.06f

data class Cell(val x: Int, val y: Int)
/** The ball falls in when its middle is within [r] of the hole's middle. */
class Hole(val x: Float, val y: Float, val r: Float)
class Wall(val x1: Float, val y1: Float, val x2: Float, val y2: Float)

/**
 * A random maze. One cell is 1 x 1. Big holes are only in dead ends. The small [edgeHoles] can be in any
 * channel, but hug a wall and leave room to pass, so the exit is always reachable.
 * More [branching] gives more side channels. With [deadEndHoles] below 1 some dead ends have no hole,
 * so that the holes do not give away which channels are wrong. Every step of [ease] removes small holes.
 */
class Maze(val cols: Int, val rows: Int, random: Random, edgeHoles: Int = 0, branching: Float = 0f, deadEndHoles: Float = 1f, ease: Int = 0) {
    private val links = HashMap<Cell, MutableSet<Cell>>()
    val start = Cell(0, 0)
    val exit: Cell
    val holes: List<Hole>
    val walls: List<Wall>

    /** Three cells without holes, spread out, for the stars mode. */
    val stars: List<Cell>
    private val toExit: Map<Cell, Int>

    init {
        val stack = ArrayDeque(listOf(start))
        val seen = hashSetOf(start)
        while (stack.isNotEmpty()) {
            val here = if (random.nextFloat() < branching) stack.random(random) else stack.last()
            val next = around(here).filter { it !in seen }.randomOrNull(random)
            if (next == null) {
                stack.remove(here)
            } else {
                links.getOrPut(here) { hashSetOf() } += next
                links.getOrPut(next) { hashSetOf() } += here
                seen += next
                stack += next
            }
        }
        exit = distances(start).maxBy { it.value }.key
        toExit = distances(exit)
        val deadEnds = links.keys.filter { links.getValue(it).size == 1 && it != start && it != exit }
            .filter { random.nextFloat() < deadEndHoles }
        val taken = deadEnds + pathFrom(start).take(2) + exit
        fun closedSides(c: Cell) = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).filter { (dx, dy) -> !open(c, Cell(c.x + dx, c.y + dy)) }
        val edges = (links.keys - taken.toSet()).filter { closedSides(it).isNotEmpty() }.shuffled(random).take(edgeHoles).map { c ->
            val (dx, dy) = closedSides(c).random(random)
            Hole(c.x + 0.5f + dx * 0.28f, c.y + 0.5f + dy * 0.28f, EDGE_HOLE_RADIUS)
        }.let { it.take(easedHoles(it.size, ease)) }
        holes = deadEnds.map { Hole(it.x + 0.5f, it.y + 0.5f, HOLE_RADIUS) } + edges
        val free = (links.keys - start - exit).filter { c -> holes.none { it.x.toInt() == c.x && it.y.toInt() == c.y } }.shuffled(random)
        stars = buildList {
            repeat(3) {
                // Each star goes as far as possible from the start and the other stars.
                val others = this + start + exit
                (free - this).take(12).maxByOrNull { c -> others.minOf { abs(it.x - c.x) + abs(it.y - c.y) } }?.let { add(it) }
            }
        }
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

    /** How misleading the maze is: many long wrong channels leaving the right way score high. */
    fun confusion(): Int {
        val way = pathFrom(start).toSet()
        return way.sumOf { c ->
            links.getValue(c).filter { it !in way }.sumOf { first ->
                var depth = 0
                var front = listOf(first)
                val seen = hashSetOf(c, first)
                while (front.isNotEmpty() && depth < 15) {
                    depth++
                    front = front.flatMap { links.getValue(it) }.filter { seen.add(it) }
                }
                if (depth >= 3) depth else 0
            }
        }
    }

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

/** The three fixed difficulties stay the same; dynamic starts as easy and gets harder with every level. */
enum class Difficulty {
    EASY, MEDIUM, HARD, DYNAMIC;

    val label get() = t(name.lowercase())
    val about get() = t("${name.lowercase()}_about")

    /** Only dynamic gets easier with [ease]. */
    fun steps(level: Int, ease: Int = 0) = when (this) {
        EASY -> 0
        MEDIUM -> 5
        HARD -> 14
        DYNAMIC -> max(level - 1 - ease, 0)
    }
}

/** Only modes with [bestTimes] are fast enough to compare. */
enum class Mode(val bestTimes: Boolean) {
    DEFAULT(true),
    TIMED(true),
    STARS(false),
    LIGHTS_OUT(false);

    val label get() = t("mode_${name.lowercase()}")
    val about get() = t("mode_${name.lowercase()}_about")
}

/** The small holes left after [ease] steps of help. Each step removes 20% of them, or 2 if that is more. */
fun easedHoles(holes: Int, ease: Int): Int {
    var left = holes
    repeat(ease) { left = max(left - max((left * 0.2f).roundToInt(), 2), 0) }
    return left
}

/** Columns and rows. Beyond 15 x 22 the ball would be too small to follow. */
fun mazeSize(difficulty: Difficulty, level: Int, ease: Int = 0): Pair<Int, Int> {
    val harder = difficulty.steps(level, ease)
    return min(7 + harder / 2, 15) to min(10 + (harder + 1) / 2, 22)
}

/** Every step up is bigger and more misleading, with more channels and holes. */
fun mazeFor(difficulty: Difficulty, level: Int, random: Random, ease: Int = 0): Maze {
    val harder = difficulty.steps(level, ease)
    val smallHoles = difficulty.steps(level) * 2 // Before any help, which the maze takes off itself.
    val (cols, rows) = mazeSize(difficulty, level, ease)
    // Harder mazes are the most misleading of more and more tries.
    return List(min(1 + harder * 2, 16)) {
        Maze(cols, rows, random, edgeHoles = smallHoles, branching = min(harder * 0.02f, 0.15f),
            deadEndHoles = max(1f - harder * 0.12f, 0.4f),
            ease = if (difficulty == Difficulty.DYNAMIC) ease else 0)
    }.maxBy { it.confusion() }
}

enum class Event { WALL, FELL, STAR, TIME_UP, WON }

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

class Game(
    val maze: Maze,
    val difficulty: Difficulty = Difficulty.DYNAMIC,
    val level: Int = 1,
    val mode: Mode = Mode.DEFAULT,
) {
    /** Seconds allowed in the timed mode; longer ways get more. */
    val limit = 10f + (maze.pathFrom(maze.start).size - 1)

    /** Stars already collected, with the moment each was reached. */
    val collected = LinkedHashMap<Cell, Float>()
    val exitOpen get() = mode != Mode.STARS || collected.size == maze.stars.size
    var timeUp = false; private set
    val over get() = won || timeUp

    var x = 0f; private set
    var y = 0f; private set
    var vx = 0f; private set
    var vy = 0f; private set
    var time = 0f; private set
    var falls = 0; private set
    var won = false; private set

    /** Runs all the time, also after winning; animations use it. */
    var clock = 0f; private set
    var hole: Hole? = null; private set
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
        if (over) return null
        time += dt
        if (mode == Mode.TIMED && time >= limit) {
            time = limit
            timeUp = true
            caughtAt = clock
            return Event.TIME_UP
        }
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
            maze.holes.firstOrNull { hypot(x - it.x, y - it.y) < it.r }?.let {
                falls++
                hole = it
                caughtAt = clock
                return Event.FELL
            }
            if (mode == Mode.STARS) maze.stars.firstOrNull { it !in collected && near(it, 0.4f) }?.let {
                collected[it] = clock
                return Event.STAR
            }
            if (exitOpen && near(maze.exit, 0.3f)) {
                won = true
                caughtAt = clock
                return Event.WON
            }
        }
        return event
    }

    /** 0 to 1. In the stars mode each star is a quarter, and the way to the exit is the last one. */
    fun progress(): Float = when {
        won -> 1f
        mode != Mode.STARS -> maze.progress(x, y)
        exitOpen -> 0.75f + 0.25f * maze.progress(x, y)
        else -> collected.size * 0.25f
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
