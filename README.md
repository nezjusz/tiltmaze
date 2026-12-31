# Tilt Maze

[![Build](https://github.com/nezjusz/tiltmaze/actions/workflows/build.yml/badge.svg)](https://github.com/nezjusz/tiltmaze/actions/workflows/build.yml)

Tilt your phone to roll a ball through a random maze. Dodge the holes, find the exit, beat your best time.

An Android game written in Kotlin with Jetpack Compose and **Material 3 Expressive**. It works offline, with no ads and no tracking.

**[Download the latest APK](https://github.com/nezjusz/tiltmaze/releases/latest)** (Android 8.0 or newer)

<p align="center">
  <img src="docs/screenshots/home.png" width="24%" alt="Home screen with the streak, Play, Mode, Settings and Stats">
  <img src="docs/screenshots/modes.png" width="24%" alt="Choosing between four game modes">
  <img src="docs/screenshots/maze.png" width="24%" alt="Rolling the ball through a big maze">
  <img src="docs/screenshots/lights-out.png" width="24%" alt="Lights out: only a circle around the ball is visible">
  <img src="docs/screenshots/win.png" width="24%" alt="You made it! screen with a checkmark and the streak">
  <img src="docs/screenshots/calendar.png" width="24%" alt="Streak calendar with played, frozen and missed days">
  <img src="docs/screenshots/settings.png" width="24%" alt="Settings for difficulty, tilt sensitivity, vibration and reminders">
  <img src="docs/screenshots/stats.png" width="24%" alt="Stats with streaks and levels beaten">
</p>

## How to play

- Hold the phone naturally, with the top edge slightly raised. That is the centre.
- Tilt to roll the ball. Steeper tilts push much harder.
- Falling into a hole sends you back to the start, and the clock keeps running.
- Reach the pulsing square with the spinning shape to finish.

No tilt sensor? Drag on the maze like a joystick instead.

## Features

- A new random maze every time, always with a safe route to the exit
- Four difficulties: easy, medium, hard, and dynamic, where every level you beat makes the maze bigger, with more holes and more misleading side channels
- Four game modes: default, timed, collecting 3 stars to open the exit, and lights out, where you only see a small circle around the ball
- Dynamic eases off: every three losses in a row remove 20% of the small holes (at least 2), and a level beaten without a fall takes one step of help back
- Daily streaks for beating at least one level a day, with an optional evening reminder
- On phones known for stopping apps to save battery, a tip (shown twice at most) with a link to the fix on [dontkillmyapp.com](https://dontkillmyapp.com)
- A streak calendar, and a streak freeze for every 20 levels (up to 2 at a time) that saves you if you miss a day
- Best time for each fixed difficulty, plus levels beaten, totals for mazes, falls and time, and what the next dynamic maze will be like
- Adjustable tilt sensitivity, and vibration that matches how hard you hit a wall
- Settings you can feel: the vibration grows with the sensitivity and difficulty you pick
- Predictive back: hold the back gesture to peek at the previous screen (Android 14 and newer)
- In English, Polish, Spanish, German, French, Italian, Portuguese, Russian, Chinese, Japanese and Hindi, following your phone's language
- Springy Material 3 Expressive motion and shapes
- Colours from your wallpaper on Android 12 and newer, with light and dark modes
- A themed app icon in your own colours on Android 13 and newer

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

## Change or add a language

Every text is in [`app/src/main/assets/languages/`](app/src/main/assets/languages), with one JSON file per language. To add one:

1. Copy `en.json` and name it after the language code, such as `uk.json`, or `pt-PT.json` for one country only.
2. Translate the texts on the right. Leave the keys on the left and anything in `{braces}` as they are.
3. Texts with a number, such as `days`, can have the forms `zero`, `one`, `two`, `few`, `many` and `other`. Keep the ones [your language uses](https://www.unicode.org/cldr/charts/latest/supplemental/language_plural_rules.html); `other` is always needed.

The app finds the file by itself, and shows English for anything missing. The tests point out mistakes. Most translations were written by an AI, so corrections are welcome.

## Make a release

On GitHub, open **Actions**, choose **Release**, press **Run workflow** and type a version such as `1.3`. It tests and builds the app, then publishes the APK with the commits since the last release as the description.

## Code map

Everything is in `app/src/main/java/io/github/nezjusz/tiltmaze/`:

| File | What it does |
|---|---|
| `Game.kt` | Maze generation and ball physics, with no Android code |
| `MainActivity.kt` | Tilt sensor, vibration, the maze screen and its animations |
| `Menus.kt` | Home, Settings and Stats screens |
| `Streak.kt` | Streak calendar |
| `Reminders.kt` | Evening streak reminder |
| `PowerSaving.kt` | Spots phones that may block the reminder |
| `Store.kt` | Saves settings and stats, and works out streaks and freezes |
| `Texts.kt` | Loads the texts for the phone's language |

Built with help from [Claude Code](https://claude.com/claude-code).

## License

[MIT](LICENSE)
