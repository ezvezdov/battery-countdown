<p align="center">
  <img src="docs/icon.png" width="96" alt="Battery Countdown icon">
</p>

<h1 align="center">Battery Countdown</h1>

<p align="center">
  A full-screen <b>"your phone will turn off in 0:30"</b> countdown for Android phones that just die at 1%.<br>
  No root. No Gradle. ~60&nbsp;KB.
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
- **Live Update in the status bar** on Android 16+: a chip with the ticking countdown (or the battery level) next to the clock.
- **Alert color of your choice**: red, orange, yellow or your wallpaper's accent color.
- **Silent by design** — no sounds or vibration, just the screen.
- **No permanent notification** — the background service runs without cluttering the shade or the status bar.
- **Time-to-shutdown estimate** from the real charge and discharge current, which **learns your phone's actual shutdown point** after the first time it dies at 1%.
- **Material 3 / Material You** UI with dynamic colors from your wallpaper, dark and light theme, themed (monochrome) icon, predictive back gesture.
- **6 languages**: Čeština, English, Беларуская, Русский, Українська, Հայերեն — follows the phone language or can be picked in Settings (unsupported languages fall back to English).
- **Settings** with presets (2/3/5/10%, 30 s – 5 min) or any value entered by hand.
- **Test buttons** to see the countdown right away, including a delayed test for checking it on the lock screen.

## How it works

Android itself shuts the phone down when the reported level reaches 0%, and an app without root cannot
delay that. What an app *can* do is see it coming:

1. A small foreground service listens to battery updates (cheap — it only wakes up every second once the battery is low).
   Android requires a notification for it, so it is posted to a channel with importance *none*: it never shows up.
   Android 12 and older don't allow hiding it, so there the service runs only while the battery is low
   (≤ 15% and not charging); a periodic background job checks the battery every ~15 minutes and starts it.
2. It reads the remaining charge (`BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER`, µAh) and the current
   (`BATTERY_PROPERTY_CURRENT_NOW`, µA), smooths the current, and estimates the seconds left until the shutdown point.
3. The shutdown point is guessed from how much charge one percent took. After the phone actually dies at 1%,
   the last value seen before the shutdown is stored and used from then on (*calibration*, shown in Diagnostics).
4. When the estimate drops below the countdown threshold (2 minutes by default), the countdown screen appears.
   If the level and the charge counter contradict each other, no estimate is shown rather than a wrong one.

## Requirements

- Android 11 or newer. Developed and tested on a **Pixel 9 with Android 17**, and on an
  **Android 12** emulator with the Galaxy S10e screen (1080×2280, 440 dpi).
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
| Notifications | the low-battery alert notification (the background service's own notification is hidden) |
| Display over other apps | lets the background service open the full-screen countdown |
| Full-screen notifications | shows the countdown over the lock screen and turns the screen on |
| Unrestricted battery usage | keeps the service alive when Battery Saver kicks in at low battery (exactly when it matters) |
| Run at startup | starts watching again after a reboot |

The app has no internet permission and collects nothing.

## Build

No Gradle and no Android Studio project — just the SDK command-line tools:

- JDK 17 or newer
- Android SDK with **build-tools** and an **SDK platform 34+**
  (`ANDROID_HOME` is used if set; otherwise `~/Android/Sdk` / `~/Library/Android/sdk`)

```bash
./build.sh
```

This runs `aapt2 → javac → d8 → zipalign → apksigner` and produces `BatteryCountdown.apk` (~60 KB).
On the first build a signing key `debug.keystore` is generated. It is not committed — keep it,
because Android only installs updates signed with the same key.

## Project structure

```
AndroidManifest.xml
build.sh / install.sh
src/dev/lowbattery/countdown/
  WatchService.java     foreground service: battery tracking, estimate, alerts, calibration
  AlertActivity.java    the red full-screen warning / countdown
  MainActivity.java     status, tests, missing permissions, diagnostics
  SettingsActivity.java alert thresholds and language
  M3.java               small Material 3 toolkit (colors, type, buttons, chips, cards…) without AndroidX
  Lang.java             per-app language (system setting on Android 13+)
  BootReceiver.java     restarts the service after boot, triggers calibration
res/                    strings (6 languages), icons, locale config
docs/                   README images
```

## Limitations

- The countdown is an **estimate**. Until the first calibration it can be off by a minute or two;
  heavy usage changes (e.g. starting a game at 2%) also shift it.
- The app cannot postpone the shutdown — it can only warn you.
- On phones with aggressive vendor battery killers (some Xiaomi, Huawei, Samsung builds) you may also
  need to allow autostart / disable "sleeping apps" for it in the vendor settings.

## Translations

Strings live in `res/values*/strings.xml`. The Armenian translation was written without a native speaker —
corrections are welcome. To add a language, copy `res/values/strings.xml` to `res/values-<code>/`,
translate it, and add the code to `res/xml/locales_config.xml` and `Lang.java`.

## License

[GNU GPL v3.0 or later](LICENSE). You may use, study, share and modify the app;
if you distribute a modified version, it must stay open source under the same license.
