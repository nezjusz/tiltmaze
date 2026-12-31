# Tilt Maze

[![Build](https://github.com/nezjusz/tiltmaze/actions/workflows/build.yml/badge.svg)](https://github.com/nezjusz/tiltmaze/actions/workflows/build.yml)

Tilt your phone to roll a ball through a random maze. Dodge the holes, find the exit, beat your best time.

An Android game written in Kotlin with Jetpack Compose and **Material 3 Expressive**. It works offline, with no ads and no tracking.

**[Download the latest APK](https://github.com/nezjusz/tiltmaze/releases/latest)** (Android 8.0 or newer)

<p align="center">
  <img src="docs/screenshots/home.png" width="16%" alt="Home screen with Play, Settings and Stats">
  <img src="docs/screenshots/maze.png" width="16%" alt="Rolling the ball through a level 7 maze">
  <img src="docs/screenshots/hard.png" width="16%" alt="A maze on hard">
  <img src="docs/screenshots/win.png" width="16%" alt="You made it! screen with a checkmark">
  <img src="docs/screenshots/settings.png" width="16%" alt="Settings for difficulty, tilt sensitivity and vibration">
  <img src="docs/screenshots/stats.png" width="16%" alt="Stats with streaks and levels beaten">
</p>

## How to play

- Hold the phone naturally, with the top edge slightly raised. That is the centre.
- Tilt to roll the ball. Steeper tilts push much harder.
- Falling into a hole sends you back to the start, and the clock keeps running.
- Reach the spinning cookie shape to finish.

No tilt sensor? Drag on the maze like a joystick instead.

## Features

- A new random maze every time, always with a safe route to the exit
- Four difficulties: easy, medium, hard, and dynamic, where every level you beat makes the maze bigger, with more holes and more misleading side channels
- Four game modes: default, timed, collecting 3 stars to open the exit, and lights out, where you only see a small circle around the ball
- Dynamic eases off if you lose three times in a row
- Daily streaks for beating at least one level a day, with an optional evening reminder
- Best time for each fixed difficulty, plus levels beaten and totals for mazes, falls and time
- Adjustable tilt sensitivity, and vibration that matches how hard you hit a wall
- Settings you can feel: the vibration grows with the sensitivity and difficulty you pick
- Predictive back: hold the back gesture to peek at the previous screen (Android 14 and newer)
- Springy Material 3 Expressive motion and shapes
- Colours from your wallpaper on Android 12 and newer, with light and dark modes

Settings and stats are stored only on your phone. The app has no internet permission.

## Install

1. Download the APK from [Releases](https://github.com/nezjusz/tiltmaze/releases/latest) on your phone.
2. Open it, and allow installs from that source if Android asks.

The APK is a debug build that isn't from the Play Store, so Play Protect may show a warning.

## Build it yourself

You need JDK 21 and the Android SDK with platform 37.2 and build tools 36.0.0. Android Studio is not required. Set `ANDROID_HOME` to your SDK folder, then run:

```bash
git clone https://github.com/nezjusz/tiltmaze.git
cd tiltmaze
./gradlew assembleDebug
```

The APK ends up in `app/build/outputs/apk/debug/`. To run the tests:

```bash
./gradlew testDebugUnitTest
```

## Make a release

On GitHub, open **Actions**, choose **Release**, press **Run workflow** and type a version such as `1.3`. It tests and builds the app, then publishes the APK with the commits since the last release as the description.

## Code map

Everything is in `app/src/main/java/io/github/nezjusz/tiltmaze/`:

| File | What it does |
|---|---|
| `Game.kt` | Maze generation and ball physics, with no Android code |
| `MainActivity.kt` | Tilt sensor, vibration, the maze screen and its animations |
| `Menus.kt` | Home, Settings and Stats screens |
| `Store.kt` | Saves settings and stats |

Built with help from [Claude Code](https://claude.com/claude-code).

## License

[MIT](LICENSE)
