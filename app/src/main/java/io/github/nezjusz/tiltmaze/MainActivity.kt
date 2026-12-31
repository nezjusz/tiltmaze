@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.nezjusz.tiltmaze

import android.content.ActivityNotFoundException
import android.net.Uri
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

// From the Android guidelines: quick to react, then slowing down.
private val PeekEasing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

private const val EXIT_PATH_SIZE = 256f
private const val LIGHT_RADIUS = 2.3f // In cells.
private val DARKNESS = Color(0xFF15121A)
private val STAR_COLOUR = Color(0xFFE8A200) // Gold, readable on light and dark boards.
private val STAR = Path().apply {
    val middle = EXIT_PATH_SIZE / 2
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) middle else middle * 0.48f
        val a = (i * 36 - 90) * PI.toFloat() / 180f
        if (i == 0) moveTo(middle + r * cos(a), middle + r * sin(a)) else lineTo(middle + r * cos(a), middle + r * sin(a))
    }
    close()
}

private const val NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS"

private enum class Screen { HOME, PLAY, SETTINGS, STATS }

class MainActivity : ComponentActivity(), SensorEventListener {
    private val sensors by lazy { getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    private val sensor by lazy {
        sensors.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }
    @Suppress("DEPRECATION")
    private val vibrator by lazy { getSystemService(Context.VIBRATOR_SERVICE) as Vibrator }

    // Zero when the phone leans slightly towards the player.
    private var tilt = Offset.Zero
    private val store by lazy { Store(applicationContext) }
    private var active by mutableStateOf(false)

    private var fromSettings = false
    private val askPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) turnOnReminders()
        // After two refusals Android stops asking, so the switch opens the system settings instead.
        else if (fromSettings && !shouldShowRequestPermissionRationale(NOTIFICATIONS)) openNotificationSettings()
    }

    private fun turnOnReminders() {
        store.chooseReminders(true)
        Reminders.update(this, true)
        offerPowerTip(missed = false)
    }

    private var powerTip by mutableStateOf(false)

    private fun offerPowerTip(missed: Boolean) {
        if (powerTip || !store.reminders || !powerTipDue(store.powerTips, missed) || powerGuide(this) == null) return
        store.countPowerTips(store.powerTips + 1)
        powerTip = true
    }

    private fun answerPowerTip(show: Boolean) {
        val guide = powerGuide(this)
        powerTip = false
        if (!show || guide == null) return
        store.countPowerTips(MAX_POWER_TIPS)
        // The browser opens the page: the game itself has no internet access.
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(guide))) } catch (_: ActivityNotFoundException) {}
    }

    private fun openNotificationSettings() = startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))

    private fun setReminders(on: Boolean, inSettings: Boolean) {
        fromSettings = inSettings
        when {
            !on -> { store.chooseReminders(false); Reminders.update(this, false) }
            Reminders.allowed(this) -> turnOnReminders()
            Build.VERSION.SDK_INT >= 33 -> askPermission.launch(NOTIFICATIONS)
            else -> openNotificationSettings()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Texts.load(this) // Android restarts the screen when the phone's language changes.
        setContent {
            AppTheme {
                if (powerTip) PowerTip(::answerPowerTip)
                App(store, active && !powerTip, sensor != null, { tilt }, ::buzz, ::vibrate, ::setReminders) { on ->
                    val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                    if (on) window.addFlags(flag) else window.clearFlags(flag)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        sensor?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        active = true
        Reminders.hide(this)
        store.settle()
        // Notifications may have been switched off in the system settings.
        val missed = Reminders.missed(this)
        if (store.reminders) Reminders.allowed(this).let { if (!it) store.chooseReminders(false); Reminders.update(this, it) }
        offerPowerTip(missed)
    }

    override fun onPause() {
        active = false
        sensors.unregisterListener(this)
        super.onPause()
    }

    override fun onSensorChanged(event: SensorEvent) {
        tilt = Offset(-event.values[0], event.values[1] - CENTRE_Y)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun buzz(event: Event, impact: Float) {
        val (ms, strength) = when (event) {
            Event.WALL -> 14L to (30 + impact * 18).toInt().coerceAtMost(255)
            Event.FELL -> 220L to 255
            Event.STAR -> 45L to 200
            Event.TIME_UP -> 350L to 255
            Event.WON -> 90L to 180
        }
        vibrate(ms, strength)
    }

    private fun vibrate(ms: Long, strength: Int) {
        if (store.vibration) vibrator.vibrate(VibrationEffect.createOneShot(ms, strength))
    }
}

@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> expressiveLightColorScheme()
    }
    MaterialExpressiveTheme(colorScheme = colors, motionScheme = MotionScheme.expressive(), content = content)
}

private fun newGame(store: Store): Game {
    val level = store.stats.beaten(store.difficulty) + 1
    return Game(mazeFor(store.difficulty, level, Random.Default, store.stats.ease), store.difficulty, level, store.mode)
}

@Composable
private fun App(
    store: Store,
    active: Boolean,
    hasSensor: Boolean,
    tilt: () -> Offset,
    buzz: (Event, Float) -> Unit,
    vibrate: (Long, Int) -> Unit,
    setReminders: (Boolean, Boolean) -> Unit,
    keepScreenOn: (Boolean) -> Unit,
) {
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    // Kept here, so that leaving a maze pauses it.
    var game by remember { mutableStateOf(newGame(store)) }
    val home = { screen = Screen.HOME }
    var asking by rememberSaveable { mutableStateOf(false) }
    if (asking) ReminderQuestion { yes ->
        asking = false
        store.rememberAsked()
        if (yes) setReminders(true, false)
    }
    val current = game.difficulty == store.difficulty && game.mode == store.mode && game.level == store.stats.beaten(store.difficulty) + 1
    val shownState = remember { SeekableTransitionState(screen) }
    val transition = rememberTransition(shownState, label = "screen")
    val scope = rememberCoroutineScope()

    // Predictive back: while the gesture is held, the screen shrinks and shows the home screen behind it.
    val peek = remember { Animatable(0f) }
    var peekSide by remember { mutableFloatStateOf(1f) }
    var peeking by remember { mutableStateOf(false) }
    PredictiveBackHandler(screen != Screen.HOME) { events ->
        try {
            events.collect {
                if (!peeking) {
                    peeking = true
                    shownState.seekTo(0f, Screen.HOME)
                }
                peekSide = if (it.swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                peek.snapTo(PeekEasing.transform(it.progress))
            }
            screen = Screen.HOME
        } catch (cancelled: CancellationException) {
            scope.launch {
                peek.animateTo(0f)
                shownState.snapTo(screen)
            }
            throw cancelled
        } finally {
            peeking = false
        }
    }
    LaunchedEffect(screen) {
        if (screen != Screen.HOME) peek.snapTo(0f)
        shownState.animateTo(screen)
        peek.snapTo(0f)
    }
    LaunchedEffect(screen) { keepScreenOn(screen == Screen.PLAY) }
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainer) {
        transition.AnimatedContent(
            transitionSpec = {
                if (targetState == Screen.HOME) {
                    // Home waits behind, and the screen on top goes away.
                    (EnterTransition.None togetherWith fadeOut(tween(200)) + scaleOut(tween(200), 0.85f))
                        .apply { targetContentZIndex = 0f }
                } else {
                    (fadeIn() + scaleIn(spring, 0.9f) togetherWith fadeOut()).apply { targetContentZIndex = 1f }
                }
            },
        ) { shown ->
            Surface(
                Modifier.fillMaxSize().graphicsLayer {
                    if (shown == Screen.HOME) return@graphicsLayer
                    val p = peek.value
                    scaleX = 1f - 0.1f * p
                    scaleY = 1f - 0.1f * p
                    translationX = peekSide * p * (size.width / 20f - 8.dp.toPx())
                    shape = RoundedCornerShape(32.dp * (p * 4f).coerceAtMost(1f))
                    clip = p > 0f
                },
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
            when (shown) {
                Screen.HOME -> HomeScreen(
                    mode = store.mode,
                    chooseMode = { store.chooseMode(it); vibrate(20L + 10L * it.ordinal, 90 + 50 * it.ordinal) },
                    progress = store.stats,
                    canContinue = current && !game.over && game.time > 0f,
                    play = {
                        if (!current || game.over) game = newGame(store)
                        screen = Screen.PLAY
                    },
                    settings = { screen = Screen.SETTINGS },
                    stats = { screen = Screen.STATS },
                )
                Screen.PLAY -> MazeScreen(game, { game = it }, store, active && screen == Screen.PLAY && !peeking, hasSensor, tilt, buzz, home) { asking = !store.askedReminders && !store.reminders }
                Screen.SETTINGS -> SettingsScreen(store, vibrate, { setReminders(it, true) }, home)
                Screen.STATS -> StatsScreen(store, home)
            }
            }
        }
    }
}

/** Time played, or time left in the timed mode. */
private fun shownTenths(game: Game) = ((if (game.mode == Mode.TIMED) game.limit - game.time else game.time) * 10).toInt()

@Composable
private fun MazeScreen(
    game: Game,
    setGame: (Game) -> Unit,
    store: Store,
    active: Boolean,
    hasSensor: Boolean,
    tilt: () -> Offset,
    buzz: (Event, Float) -> Unit,
    home: () -> Unit,
    celebrated: () -> Unit,
) {
    var frame by remember { mutableLongStateOf(0L) } // Changes every frame; read only while drawing.
    var tenths by remember { mutableIntStateOf(shownTenths(game)) }
    var falls by remember { mutableIntStateOf(game.falls) }
    var won by remember { mutableStateOf(false) }
    var timeUp by remember { mutableStateOf(false) }
    var stars by remember { mutableIntStateOf(game.collected.size) }
    var earnedFreeze by remember { mutableStateOf(false) }
    var easier by remember { mutableStateOf(false) } // The next maze should be an easier one.
    var eased by remember { mutableStateOf(false) } // This maze is that easier one.
    var progress by remember { mutableFloatStateOf(game.progress()) }
    var lean by remember { mutableStateOf(Offset.Zero) } // Smoothed tilt, for drawing.
    var drag by remember { mutableStateOf<Offset?>(null) }

    fun play(next: Game) {
        eased = easier && next.maze !== game.maze
        easier = false
        setGame(next)
        tenths = shownTenths(next); falls = 0; stars = 0; won = false; timeUp = false
    }

    fun again() = Game(game.maze, game.difficulty, game.level, game.mode)

    val fallsPop = remember { Animatable(1f) }
    val pop = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    LaunchedEffect(falls) {
        if (falls > 0) { fallsPop.snapTo(1.6f); fallsPop.animateTo(1f, pop) }
    }

    LaunchedEffect(won) {
        if (won) { delay(1800); celebrated() } // Lets the tick finish first.
    }

    LaunchedEffect(game, active) {
        if (!active) return@LaunchedEffect
        var last = 0L
        var lastBump = 0L
        while (true) withFrameNanos { now ->
            if (easier && !game.over && game.hole == null) {
                play(newGame(store)) // The ball is back at the start anyway, so nothing is lost.
                return@withFrameNanos
            }
            if (last != 0L) {
                val pull = drag ?: tilt().let { Offset(it.x, easierUp(it.y)) * store.sensitivity }
                lean += (pull - lean) * 0.15f
                val (ax, ay) = push(pull.x, pull.y)
                val event = game.step((now - last) / 1e9f, ax, ay)
                if (event == Event.WALL) {
                    if (now - lastBump > 120_000_000L) { buzz(event, game.lastImpact); lastBump = now }
                } else if (event != null) {
                    buzz(event, 0f)
                    val before = store.stats
                    when (event) {
                        Event.FELL -> store.saveStats(before.withFall().withLoss(game))
                        Event.TIME_UP -> store.saveStats(before.withLoss(game))
                        Event.WON -> {
                            val settled = before.settle(today())
                            store.saveStats(settled.withWin(game).withDay(today()))
                            earnedFreeze = store.stats.freezes > settled.freezes
                        }
                        else -> Unit
                    }
                    if (store.stats.ease > before.ease) easier = true
                }
                tenths = shownTenths(game)
                stars = game.collected.size
                timeUp = game.timeUp
                falls = game.falls
                won = game.won && game.clock - game.caughtAt > WIN_SECONDS
                // Glides towards the real value at any frame rate, also after a fall or a new maze.
                val target = game.progress()
                progress += (target - progress) * (1f - exp(-5f * (now - last) / 1e9f))
            }
            last = now
            frame = now
        }
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TopIcon(R.drawable.ic_home, t("home"), home)
                Text(t("levels_beaten_count", "n" to store.stats.beaten(game.difficulty)), Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMediumEmphasized)
                TopIcon(R.drawable.ic_restart, t("restart")) { play(again()) }
                TopIcon(R.drawable.ic_new_maze, t("new_maze")) { play(newGame(store)) }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Text(clock(tenths), Modifier.weight(1f), style = MaterialTheme.typography.displaySmallEmphasized,
                    color = if (game.mode == Mode.TIMED && tenths < 100) MaterialTheme.colorScheme.error else Color.Unspecified)
                Text(t("falls_count", "n" to falls), Modifier.graphicsLayer { scaleX = fallsPop.value; scaleY = fallsPop.value }, style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.tertiary)
            }
            LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            Surface(Modifier.weight(1f).graphicsLayer {
                // The board leans the way you tilt.
                rotationY = (lean.x * 1.2f).coerceIn(-9f, 9f)
                rotationX = (-lean.y * 1.2f).coerceIn(-9f, 9f)
                cameraDistance = 14f * density
            }, shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceBright) {
                Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    Board(game, { frame }, { lean }, { drag = it })
                }
            }
            val hint = when {
                eased -> t("hint_easier")
                game.mode == Mode.STARS && game.exitOpen && stars > 0 -> t("hint_exit_open")
                game.mode == Mode.STARS -> t("hint_stars", "n" to stars, "total" to game.maze.stars.size)
                game.mode == Mode.LIGHTS_OUT -> t("hint_dark")
                game.mode == Mode.TIMED -> t("hint_timed")
                hasSensor -> t("hint_tilt")
                else -> t("hint_drag")
            }
            Text(hint,
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
        AnimatedVisibility(
            won || timeUp, Modifier.align(Alignment.Center),
            enter = scaleIn(MaterialTheme.motionScheme.slowSpatialSpec()) + fadeIn(),
            exit = scaleOut() + fadeOut(),
        ) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 8.dp) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (game.timeUp) {
                        Text(t("time_up"), textAlign = TextAlign.Center, style = MaterialTheme.typography.displaySmallEmphasized)
                        Text(t("level_falls", "level" to game.level, "falls" to falls), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLargeEmphasized)
                        Button(onClick = { play(if (easier) newGame(store) else again()) }, shapes = ButtonDefaults.shapes()) {
                            Text(if (easier) t("try_easier") else t("try_again"))
                        }
                    } else {
                        WinBadge()
                        Text(t("won"), textAlign = TextAlign.Center, style = MaterialTheme.typography.displaySmallEmphasized)
                        Text(t("level_beaten", "level" to game.level), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLargeEmphasized)
                        Text(t("streak", "days" to days(store.stats.streakOn(today()))), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMediumEmphasized)
                        if (earnedFreeze) {
                            Text(t("freeze_earned"), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMediumEmphasized)
                        }
                        Text(t("time_falls", "time" to clock((game.time * 10).toInt()), "falls" to falls), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLargeEmphasized)
                        Button(onClick = { play(newGame(store)) }, shapes = ButtonDefaults.shapes()) { Text(t("next_level")) }
                    }
                    TextButton(onClick = home) { Text(t("home")) }
                }
            }
        }
    }
}

/** The shape pops in, the tick draws itself, and only then does the shape start to turn. */
@Composable
private fun WinBadge() {
    val pop = remember { Animatable(0f) }
    val tick = remember { Animatable(0f) }
    val turn = remember { Animatable(0f) }
    val spring = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) {
        launch { pop.animateTo(1f, spring) }
        delay(250)
        tick.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        // Speeds up gently to 40 degrees a second, then keeps that pace.
        turn.animateTo(20f, tween(1000, easing = { it * it }))
        turn.animateTo(380f, infiniteRepeatable(tween(9000, easing = LinearEasing)))
    }
    val ink = MaterialTheme.colorScheme.onPrimary
    Box(Modifier.size(104.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }, contentAlignment = Alignment.Center) {
        Surface(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn.value },
            shape = MaterialShapes.Sunny.toShape(), color = MaterialTheme.colorScheme.primary) {}
        Canvas(Modifier.size(48.dp)) {
            if (tick.value <= 0f) return@Canvas
            val a = Offset(size.width * 0.14f, size.height * 0.54f)
            val b = Offset(size.width * 0.40f, size.height * 0.78f)
            val c = Offset(size.width * 0.86f, size.height * 0.26f)
            val first = (b - a).getDistance()
            val drawn = tick.value * (first + (c - b).getDistance())
            val path = Path().apply {
                moveTo(a.x, a.y)
                val p = a + (b - a) * (drawn / first).coerceAtMost(1f)
                lineTo(p.x, p.y)
                if (drawn > first) {
                    val q = b + (c - b) * ((drawn - first) / (c - b).getDistance())
                    lineTo(q.x, q.y)
                }
            }
            drawPath(path, ink, style = Stroke(size.width * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun Board(game: Game, frame: () -> Long, lean: () -> Offset, onDrag: (Offset?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    // Enlarged first: Android draws a path at its own size and then stretches it, so a tiny one looks blurred.
    val cookie = MaterialShapes.Cookie9Sided.toPath()
    val exitShape = remember(cookie) {
        Path().apply { addPath(cookie); transform(Matrix().apply { scale(EXIT_PATH_SIZE, EXIT_PATH_SIZE) }) }
    }
    val maze = game.maze
    Canvas(
        Modifier.aspectRatio(maze.cols.toFloat() / maze.rows).fillMaxSize().pointerInput(Unit) {
            var from = Offset.Zero
            detectDragGestures(
                onDragStart = { from = it },
                onDragEnd = { onDrag(null) },
                onDragCancel = { onDrag(null) },
            ) { change, _ ->
                // Works like a joystick: a longer drag is a steeper tilt.
                val pull = (change.position - from) / (48.dp.toPx()) * 4f
                val length = pull.getDistance()
                onDrag(if (length > 6f) pull * (6f / length) else pull)
                change.consume()
            }
        }
    ) {
        frame() // Redraws on every frame.
        val cell = size.width / maze.cols
        fun at(x: Float, y: Float) = Offset(x * cell, y * cell)
        val clock = game.clock
        val caught = clock - game.caughtAt
        val pixel = Offset(cell, cell)

        // Holes pop open one after another; the one that caught the ball gulps and sends out a ring.
        maze.holes.forEachIndexed { i, h ->
            val centre = at(h.x, h.y)
            var r = h.r * overshoot((clock - 0.3f - i * 0.03f) / 0.35f)
            if (h == game.hole) {
                val t = (caught / FALL_SECONDS).coerceIn(0f, 1f)
                r *= 1f + 0.35f * sin(t * PI.toFloat())
                drawCircle(colors.error.copy(alpha = 1f - t), (h.r + t * 0.8f) * cell, centre,
                    style = Stroke(0.1f * (1f - t) * cell))
            }
            drawCircle(colors.inverseSurface, r * cell, centre)
        }

        // The exit spins and breathes, then swells when it is reached.
        val winning = if (game.won) (caught / WIN_SECONDS).coerceIn(0f, 1f) else 0f
        val span = 0.6f * cell * overshoot((clock - 0.5f) / 0.4f) *
            (1f + 0.05f * sin(clock * 4f) + 0.9f * sin(winning * PI.toFloat()))
        val goal = at(maze.exit.x + 0.5f, maze.exit.y + 0.5f)
        val open = game.exitOpen
        fun drawGoal() {
            val shown = overshoot((clock - 0.4f) / 0.4f)
            // A ring keeps spreading from an open goal, to catch the eye.
            val pulse = clock * 0.7f % 1f
            if (open && !game.won) drawCircle(colors.tertiary.copy(alpha = 0.55f * (1f - pulse) * shown),
                (0.42f + 0.5f * pulse) * cell, goal, style = Stroke(0.1f * cell))
            val side = 0.86f * cell * shown * (1f + 0.5f * sin(winning * PI.toFloat()))
            drawRoundRect(if (open) colors.tertiary else colors.surfaceVariant, goal - Offset(side / 2, side / 2),
                Size(side, side), CornerRadius(side * 0.3f))
            translate(goal.x - span / 2, goal.y - span / 2) {
                rotate(clock * 40f % 360f + winning * 180f, Offset(span / 2, span / 2)) {
                    scale(span / EXIT_PATH_SIZE, span / EXIT_PATH_SIZE, Offset.Zero) {
                        drawPath(exitShape, if (open) colors.tertiaryContainer else colors.outline)
                    }
                }
            }
        }
        drawGoal()
        if (winning > 0f) for (i in 0 until 12) {
            val a = i * PI.toFloat() / 6f
            drawCircle(if (i % 2 == 0) colors.primary else colors.tertiary, 0.11f * (1f - winning) * cell,
                goal + Offset(cos(a), sin(a)) * (winning * 1.6f * cell))
        }

        // Stars twinkle; a collected one swells and fades away.
        if (game.mode == Mode.STARS) maze.stars.forEachIndexed { i, star ->
            val since = game.collected[star]?.let { (clock - it) / 0.4f } ?: 0f
            if (since >= 1f) return@forEachIndexed
            val width = 0.62f * cell * overshoot((clock - 0.5f - i * 0.15f) / 0.4f) * (1f + 0.07f * sin(clock * 5f + i) + since)
            val middle = at(star.x + 0.5f, star.y + 0.5f)
            translate(middle.x - width / 2, middle.y - width / 2) {
                rotate(12f * sin(clock * 2f + i) + since * 90f, Offset(width / 2, width / 2)) {
                    scale(width / EXIT_PATH_SIZE, width / EXIT_PATH_SIZE, Offset.Zero) {
                        drawPath(STAR, STAR_COLOUR, alpha = 1f - since)
                    }
                }
            }
        }

        // Walls grow outwards from the start corner.
        for (w in maze.walls) {
            val delay = (w.x1 + w.y1) * 0.025f
            val t = ((clock - delay) / 0.3f).coerceIn(0f, 1f)
            if (t <= 0f) continue
            val a = at(w.x1, w.y1)
            drawLine(colors.secondary, a, a + (at(w.x2, w.y2) - a) * t, WALL_HALF * 2 * cell, StrokeCap.Round)
        }

        // Ripples where the ball struck a wall, larger for harder knocks.
        for (hit in game.hits) {
            val t = ((clock - hit.at) / 0.4f).coerceIn(0f, 1f)
            drawCircle(colors.primary.copy(alpha = (1f - t) * hit.strength), (0.1f + t * 0.7f * hit.strength) * cell,
                at(hit.x, hit.y), style = Stroke(0.07f * cell * (1f - t)))
        }

        // Lights out: a short look at the maze, then only a circle around the ball. Winning turns the light on.
        if (game.mode == Mode.LIGHTS_OUT) {
            val closing = ((clock - 1.2f) / 0.9f).coerceIn(0f, 1f)
            val far = hypot(size.width, size.height)
            val radius = (far + (LIGHT_RADIUS * cell - far) * closing * (2f - closing)) + far * winning
            val edge = 0.2f * cell
            drawRoundRect(
                Brush.radialGradient(0f to Color.Transparent, 0.65f to Color.Transparent, 1f to DARKNESS,
                    center = at(game.x, game.y), radius = radius),
                Offset(-edge, -edge), Size(size.width + 2 * edge, size.height + 2 * edge), CornerRadius(1.5f * edge),
            )
            drawGoal()
        }

        val hole = game.hole
        val spawn = overshoot((clock - game.spawnedAt) / 0.4f)
        if (hole == null && !game.won) game.trail.forEachIndexed { i, (tx, ty) ->
            val t = (i + 1f) / (game.trail.size + 1f)
            drawCircle(colors.primary.copy(alpha = 0.16f * t), BALL_RADIUS * t * cell, at(tx, ty))
        }

        // Falling or finishing: the ball spirals into the middle and shrinks away.
        val into = hole?.let { at(it.x, it.y) } ?: goal.takeIf { game.won }
        var ball = at(game.x, game.y)
        var size = spawn
        if (into != null) {
            val t = (caught / (if (hole != null) FALL_SECONDS * 0.8f else WIN_SECONDS * 0.6f)).coerceIn(0f, 1f)
            val off = (ball - into) * (1f - t)
            val turn = t * 2.5f * PI.toFloat()
            ball = into + Offset(off.x * cos(turn) - off.y * sin(turn), off.x * sin(turn) + off.y * cos(turn))
            size = 1f - t * t
        }
        if (size <= 0f) return@Canvas
        val r = BALL_RADIUS * cell * size
        if (into == null) {
            val shade = lean() * (0.012f * cell) + pixel * 0.03f
            drawCircle(colors.scrim.copy(alpha = 0.22f), r, ball + shade)
        }
        // Stretches along its path at speed, and squashes for a moment after a knock.
        val speed = hypot(game.vx, game.vy)
        val knock = game.hits.lastOrNull()?.let { it.strength * (1f - (clock - it.at) / 0.15f).coerceAtLeast(0f) } ?: 0f
        val stretch = if (into != null) 0f else (speed * 0.014f).coerceAtMost(0.18f) - 0.3f * knock
        val angle = atan2(game.vy, game.vx) * 180f / PI.toFloat()
        rotate(angle, ball) {
            scale(1f + stretch, 1f - stretch, ball) { drawCircle(colors.primary, r, ball) }
        }
        drawCircle(colors.onPrimary.copy(alpha = 0.5f), r * 0.25f, ball - Offset(r, r) * 0.33f)
    }
}

/** Goes from 0 to 1, passing 1 slightly on the way, like a spring. */
private fun overshoot(t: Float): Float {
    val p = t.coerceIn(0f, 1f) - 1f
    return 1f + 2.7f * p * p * p + 1.7f * p * p
}
