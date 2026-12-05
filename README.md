<p align="center">
  <img src="docs/icon.png" width="96" alt="Battery Countdown icon">
</p>

<h1 align="center">Battery Countdown</h1>

<p align="center">
  A full-screen <b>"your phone will turn off in 0:30"</b> countdown for Android phones that just die at 1%.<br>
  Written in Kotlin. No root. No Gradle. ~100&nbsp;KB.
</p>

<p align="center">
  <img src="docs/screenshots/main.png" width="200" alt="Main screen">
  <img src="docs/screenshots/countdown.png" width="200" alt="Shutdown countdown">
  <img src="docs/screenshots/warning.png" width="200" alt="Low battery warning">
  <img src="docs/screenshots/settings.png" width="200" alt="Settings">
</p>

## Why

Some phones (Lenovo, for example) show a countdown right before they shut down from an empty battery,
so you have a last chance to grab the charger. Pixel phones don't: one moment the phone is at 1%,
the next it is off. If you didn't look at the battery icon, you only notice when it's too late —
even if the charger was right next to you.

Battery Countdown watches the battery in the background and, when the phone is about to die,
puts a big red screen with a live countdown on top of everything — even over the lock screen,
turning the display on by itself.

## Features

- **Full-screen countdown** before shutdown — *"Phone will turn off in 1:47 … 1:46 …"*, with a progress bar.
- **Full-screen warning** when the battery reaches a chosen level (3% by default), repeated for every percent below it.
- **Wakes the screen and shows over the lock screen**, so you see it even if the phone was lying idle.
- **Disappears by itself** as soon as you plug in the charger.
- **Big countdown in the notification**, like the Clock app's timer, ticked by the system itself — and on Android 16+ also a **Live Update chip in the status bar** with the countdown (or the battery level) next to the clock.
- **Alert color of your choice**: red, orange, yellow or your wallpaper's accent color.
- **Choose what and how** — turn the low-battery warning and the countdown on or off separately, and pick a notification, the full-screen alert, or both.
- **Silent by default** — optional vibration and sound (a cue when an alert starts, a tick every second in the last 10 seconds) can be turned on in Settings.
- **Pause anytime** — a main switch in the app and a Quick Settings tile turn the alerts off and on (long press on the tile opens the settings); while paused, the app turns gray so it is obvious nothing will warn you.
- **No permanent notification** — nothing runs in the background until an alert is due, so there is no "watching the battery" notification; the only notification is the alert itself.
- **Battery-friendly at the worst moment** — during an alert nothing keeps the phone awake: with the screen off the app sleeps and reacts only to the system's battery broadcasts and a few exact alarms, and the alert screen does not keep the display on.
- **Starts the countdown from a real estimate** (remaining charge and discharge current), which **learns your phone's actual shutdown point** after the first time it dies at 1%. The estimate is used only for the countdown, never shown as a guess elsewhere.
- **Material 3 / Material You** UI with dynamic colors from your wallpaper, dark and light theme, themed (monochrome) icon, predictive back gesture.
- **6 languages**: Čeština, English, Беларуская, Русский, Українська, Հայերեն — follows the phone language or can be picked on its own screen in Settings (unsupported languages fall back to English).
- **Settings** in the style of the Android 16+ Settings app: one-tap presets (2/3/5%, 30 s / 1 min / 2 min) or any value entered by hand.
- **Test buttons** to see the countdown right away, including a delayed test for checking it on the lock screen.

## How it works

Android itself shuts the phone down when the reported level reaches 0%, and an app without root cannot
delay that. What an app *can* do is see it coming:

1. Nothing runs while the battery is fine: a background job glances at it every ~15 minutes.
   At 15% and below (not charging) single exact alarms re-check it, spaced by how long the battery surely
   needs to reach the warning level even at a heavy 3 A drain (~9 min at 15%, down to 1 min near it) —
   still without any service or notification.
2. At the warning level a short-lived foreground service starts. Its notification *is* the alert
   (warning or countdown), and it stops — together with the alert — the moment the charger is plugged in.
   It updates every second only while the screen is on; with the screen off it holds no wake lock and wakes
   only for the system's battery broadcasts (every new percent) and one exact alarm for the next step.
3. It reads the remaining charge (`BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER`, µAh) and the current
   (`BATTERY_PROPERTY_CURRENT_NOW`, µA; only its size — phones disagree on the sign), smooths the current,
   and estimates the seconds left until the shutdown point.
4. The shutdown point is guessed from how much charge one percent took. After the phone actually dies at 1%,
   the last value seen before the shutdown is stored and used from then on (*calibration*, shown in Diagnostics).
5. When the estimate drops below the countdown threshold (2 minutes by default), the countdown screen appears.
   It counts down to a fixed deadline (moved only when the estimate changes noticeably), so the timer in the
   notification and in the Android 16+ status bar chip ticks smoothly on its own (Android 17+ uses the
   `MetricStyle` template for the big timer, older versions a custom layout).
   If the level and the charge counter contradict each other, the estimate is ignored and the countdown
   simply starts at 1%.

## Requirements

- Android 11 or newer. Developed and tested on a **Pixel 9 with Android 17** and a
  **POCOPHONE F1 with Android 15** (AOSP-based ROM), and on an **Android 12** emulator with the
  Galaxy S10e screen (1080×2280, 440 dpi).
- Works best on phones that report the charge counter and current (Pixels do). Without them, the
  app falls back to timing how long each percent lasted.

## Install

### Option 1 — prebuilt APK

Download `BatteryCountdown.apk` from [Releases](../../releases) and open it on the phone
(allow installing from your browser/file manager when asked). Then open the app and tap
**Grant permissions** — it walks you through each one.

### Option 2 — with adb (grants everything for you)

Enable *Developer options → USB debugging* on the phone, connect it, then:

```bash
./install.sh                         # installs the APK you built
./install.sh ~/Downloads/BatteryCountdown.apk   # or a downloaded one
```

The script installs the app and grants all permissions below via `adb`, so there is nothing to tap through.

### Permissions and why they are needed

| Permission | Why |
|---|---|
| Notifications | the low-battery alert (the app shows no other notifications) |
| Display over other apps | lets the background service open the full-screen countdown |
| Full-screen notifications | shows the countdown over the lock screen and turns the screen on |
| Unrestricted battery usage | keeps the checks and the alert working when Battery Saver kicks in at low battery |
| Alarms (granted automatically) | exact low-battery checks every few minutes without a background service |
| Run at startup | starts watching again after a reboot |

The app has no internet permission and collects nothing.

## Build

No Gradle and no Android Studio project — just the SDK command-line tools and a Kotlin compiler:

- JDK 17 or newer
- Android SDK with **build-tools** and an **SDK platform 34+**
  (`ANDROID_HOME` is used if set; otherwise `~/Android/Sdk` / `~/Library/Android/sdk`)
- Kotlin compiler: `kotlinc` on the `PATH`, `KOTLIN_HOME`, or the one bundled with Android Studio
  (found automatically in its default install location)

```bash
./build.sh
```

This runs `aapt2 → kotlinc → R8 → zipalign → apksigner` and produces `BatteryCountdown.apk` (~100 KB).
R8 keeps only the parts of the Kotlin standard library the app uses (rules in `proguard-rules.pro`).
On the first build a signing key `debug.keystore` is generated. It is not committed — keep it,
because Android only installs updates signed with the same key.

## Project structure

```
AndroidManifest.xml
build.sh / install.sh / proguard-rules.pro
src/dev/lowbattery/countdown/
  Monitor.kt            decides when to alert: periodic job + exact alarms, no background service
  WatchService.kt       short-lived service while an alert is shown: estimate, countdown, calibration
  AlertActivity.kt      the full-screen warning / countdown
  AlertColors.kt        alert screen color schemes (red, orange, yellow, wallpaper accent)
  AlertModes.kt         which alerts are on, and notification / full screen / both
  AlertFeedback.kt      optional vibration and sound
  BatteryTile.kt        Quick Settings tile to pause / resume alerts
  MainActivity.kt       status, tests, missing permissions, diagnostics
  SettingsActivity.kt   alerts, sound & vibration, about
  LanguageActivity.kt   app language picker
  M3.kt                 small Material 3 toolkit (colors, type, buttons, chips, cards…) without AndroidX
  Lang.kt               per-app language (system setting on Android 13+)
  BootReceiver.kt       resumes the checks after boot, triggers calibration
  BatteryCheckJob.kt    periodic check every ~15 min
  AlarmReceiver.kt      exact alarms: low-battery checks, the alert's wake-ups, the delayed test
res/                    strings (6 languages), icons, notification layouts, locale config
docs/                   README images
```

## Limitations

- The countdown is an **estimate**. Until the first calibration it can be off by a minute or two;
  heavy usage changes (e.g. starting a game at 2%) also shift it.
- The app cannot postpone the shutdown — it can only warn you.
- On phones with aggressive vendor battery killers (some Xiaomi, Huawei, Samsung builds) you may also
  need to allow autostart / disable "sleeping apps" for it in the vendor settings.

## Translations

Strings live in `res/values*/strings*.xml` (one file per feature). The Armenian translation was written
without a native speaker — corrections are welcome. To add a language, copy the files from `res/values/`
to `res/values-<code>/`, translate them, and add the code to `res/xml/locales_config.xml` and `Lang.kt`.

## License

[GNU GPL v3.0 or later](LICENSE). You may use, study, share and modify the app;
if you distribute a modified version, it must stay open source under the same license.
