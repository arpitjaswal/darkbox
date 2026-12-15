<p align="center">
  <img src="docs/logo.png" width="96" alt="Darkbox logo">
</p>

<h1 align="center">Darkbox</h1>

<p align="center">
  <b>Put your phone in a box for 45 minutes.</b><br>
  Only the apps you choose work. Everything else is locked until the timer ends.
</p>

<p align="center">
  <img alt="Android 9+" src="https://img.shields.io/badge/Android-9%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Material 3" src="https://img.shields.io/badge/Material-3-0066FF">
  <img alt="No network" src="https://img.shields.io/badge/network-none-1A1A1A">
</p>

<p align="center">
  <img src="docs/hero.png" alt="Home, session, friend-key keypad and done screens">
</p>

---

Most focus apps are easy to beat: swipe them away, open Settings, or restart the phone. Darkbox isn't.
It runs as the phone's **device owner**, so for 45 minutes it can lock the phone down the way a company-managed
device is locked: no notification shade, no recent apps, no Settings, and restarting just brings you back to the timer.

When the 45 minutes are up, the phone goes back to normal by itself.

## Features

- **One slide locks you in.** Always 45 minutes: long enough to matter, short enough to say yes to.
- **You pick what still works.** Up to six apps, such as Phone, Messages, UPI, Uber or Maps. Incoming calls always ring.
- **Choose how tight it is**, once, while you're calm:

  | Mode | How you get out early |
  |---|---|
  | **No way out** | You don't. The timer is the only exit. |
  | **Friend key** *(recommended)* | A 6-digit key goes to someone you trust. Call them, they read it to you, you type it in. Three wrong tries lock the keypad for 5 minutes. |
  | **Cool-down** | Ask to leave, then stay locked for 10 more minutes. Usually the urge has passed by then. |

- **Restart-proof.** Darkbox counts time on the phone's uptime clock: changing the date does nothing, and time spent switched off doesn't count.
- **Private by design.** No accounts, no analytics, no internet permission. The friend key is stored only as a salted SHA-256 fingerprint.
- **Your phone stays yours.** Between sessions your usual launcher and apps work as normal.

<p align="center">
  <img src="docs/setup.png" alt="Setup: welcome, pick apps, how tight, friend key">
</p>

## How tight it is

| Escape attempt | During a session |
|---|---|
| Pulling down notifications or Quick Settings | Disabled |
| Recent apps, power menu | Disabled |
| Home or Back | Returns to the timer |
| Settings, Play Store, browser, any app you didn't pick | Can't open |
| Restarting or switching off | Boots straight back into the box, and the time off doesn't count |
| Changing the date or time | Blocked, and ignored anyway |
| Safe mode, guest users, uninstalling, factory reset from Settings | Blocked |
| USB debugging, file transfer, SD cards, installing apps | Blocked |
| Changing your apps or exit mode | Only between sessions |

**Still works:** incoming and outgoing calls, emergency calls, alarms, and sign-in or payment screens inside the apps you picked.

<p align="center">
  <img src="docs/more.png" alt="Cool-down, no-way-out, setup-needed and out-early screens">
</p>

## Install

Darkbox has to be set as the phone's **device owner**, and Android only allows that on a phone with **no accounts and
no extra users or work profiles**. Remove them first; you can add them back straight after.

1. Download the latest `Darkbox-vX.Y.Z.apk` from [**Releases**](https://github.com/arpitjaswal/darkbox/releases/latest) and open it.
   Android will ask you to allow installing apps from your browser or Files app; allow it once.
2. Open Darkbox and tap **Set it up**. The wizard makes Darkbox device owner on the phone itself, through
   [Shizuku](https://github.com/RikkaApps/Shizuku), with no computer (Android 11+, needs Wi-Fi). It:
   - sends you to Google Play for Shizuku;
   - walks you through turning on Developer options and starting Shizuku over Wireless debugging, and moves on by itself once Shizuku is running;
   - lists exactly which accounts and profiles are still on the phone, by app, and links to where to remove them;
   - runs the device-owner command for you and explains any error in plain words;
   - turns Wireless debugging off again and reminds you to sign back in. You can uninstall Shizuku afterwards.
3. Add your accounts back and finish the setup in Darkbox.

<details>
<summary><b>Have a computer? Use adb instead</b></summary>

With [adb](https://developer.android.com/tools/adb) and USB debugging on:
```sh
adb install Darkbox.apk
adb shell dpm set-device-owner com.basicphone.launcher/.AdminReceiver
```
</details>

<details>
<summary><b>Setup errors</b></summary>

| Error | Fix |
|---|---|
| `already some accounts on the device` | Remove every account (Google, Samsung, Xiaomi, WhatsApp Business…) |
| `already several users` | Delete Secure Folder, Second space, Dual apps or the work profile |
| `SecurityException` on Xiaomi | Turn on **USB debugging (Security settings)** |
| Shizuku won't start | It needs Wi-Fi for Wireless debugging. On Android 9–10 it can only start from a computer |
</details>

**Uninstalling:** between sessions, open Darkbox → settings → **Remove device owner**, then uninstall as usual.

> [!WARNING]
> With **No way out**, the only escape from a running session is a factory reset from the phone's recovery menu,
> which erases the phone. Try **Friend key** or **Cool-down** first.

## Building

Requirements: JDK 17 and the Android SDK (platform 35).

```sh
./gradlew assembleRelease        # APK → app/build/outputs/apk/release/app-release.apk
./gradlew verifyPaparazziDebug   # run every test, comparing screens with the recorded snapshots
./gradlew recordPaparazziDebug   # after a UI change: re-record the snapshots
./gradlew lintDebug
```

### Tests

| Suite | What it checks |
|---|---|
| `SessionLogicTest` | The 45-minute clock on uptime, reboots not counting, early vs full sessions, cool-down timing, friend-key tries and lock-out |
| `PrefsAppsTest` | Setup choices, the six-app cap, the key stored only as a salted hash, which apps are allowed and suggested |
| `LockdownTest` | Device-owner policy: lock-task allowlist and features, user restrictions, keyguard, uninstall block, and undoing all of it |
| `OwnerSetupTest` | The device-owner wizard against a fake Shizuku: every step, reading accounts and profiles, plain-language errors, an account that signs back in, the computer route |
| `FlowTest` | The real activities: setup end to end, sharing the key, home, starting a session, Back doing nothing, the timer ending, friend key right/wrong, cool-down, reboot |
| `OldAndroidTest` | Setup, the box and the foreground service on Android 9 and 10 |
| `ScreensTest`, `SmallScreenTest`, `OwnerScreensTest` | [Paparazzi](https://github.com/cashapp/paparazzi) snapshots of every screen, including a small 360×640 dp phone at 130% font size |

Logic and flow tests run on [Robolectric](https://robolectric.org), which runs the real Android framework on the JVM.
Lockdown itself still needs a real phone to confirm, since only a device owner on real hardware enforces lock-task mode.

### Releases

Open **Actions → Release → Run workflow** and type a version like `v0.6.0` (or push that tag), and the workflow builds the APK, signs it with the release key and publishes it on
GitHub Releases. The key comes from repository secrets `DARKBOX_KEYSTORE_B64` (the keystore, base64),
`DARKBOX_KEYSTORE_PASSWORD` and `DARKBOX_KEY_ALIAS`. Without them, local and CI builds are signed with the debug key.

## How it works

| File | Role |
|---|---|
| [`Lockdown.kt`](app/src/main/java/com/basicphone/launcher/Lockdown.kt) | All device-owner policy: lock-task allowlist and features, status bar, keyguard, user restrictions. `begin()` / `end()` |
| [`Session.kt`](app/src/main/java/com/basicphone/launcher/Session.kt) | The 45-minute clock on uptime, checkpointed across reboots, plus cool-down and key lock-out rules |
| [`Prefs.kt`](app/src/main/java/com/basicphone/launcher/Prefs.kt) | Setup choices: apps, exit mode, layout, salted key fingerprint |
| [`Apps.kt`](app/src/main/java/com/basicphone/launcher/Apps.kt) | Suggested essentials, every launchable app, and launching them |
| [`StartActivity.kt`](app/src/main/java/com/basicphone/launcher/StartActivity.kt) | Setup flow and the home screen, between sessions |
| [`SessionActivity.kt`](app/src/main/java/com/basicphone/launcher/SessionActivity.kt) | The box: lock-task root and temporary home screen, early-exit handling |
| [`SessionService.kt`](app/src/main/java/com/basicphone/launcher/SessionService.kt) | Foreground service: keeps time and pulls the box back when the screen turns off |
| [`BootReceiver.kt`](app/src/main/java/com/basicphone/launcher/BootReceiver.kt) | Restores the box after a restart, before unlock |
| [`Screens.kt`](app/src/main/java/com/basicphone/launcher/Screens.kt) | Every screen, as functions of their data |
| [`Components.kt`](app/src/main/java/com/basicphone/launcher/Components.kt) | Thin helpers over the UI libraries below |
| [`Background.kt`](app/src/main/java/com/basicphone/launcher/Background.kt) | The drifting background and the Darkbox logo, the only things drawn by hand |

The session flow:

1. **Slide to lock** → `Lockdown.begin()` sets the lock-task allowlist to your apps plus a few system helpers
   (calls, permission prompts, sign-in), disables the status bar and keyguard features, applies user restrictions,
   and makes the session screen the temporary home app.
2. `SessionActivity` starts lock-task mode. Home and Back can only land on it.
3. `SessionService` checkpoints the clock every few seconds and brings the box back on screen-off, unless a call is active.
4. At 0:00, or after a valid early exit, `Lockdown.end()` undoes everything and the lock-task allowlist is emptied, which ends lock-task mode.

<p align="center">
  <img src="docs/session.gif" width="300" alt="Countdown dial animation">
</p>

## Built with

Every control comes from a library listed in [awesome-android-ui](https://github.com/wasabeef/awesome-android-ui).
Darkbox draws only its background and logo itself.

| Library | Used for |
|---|---|
| [Material Components](https://github.com/material-components/material-components-android) | Buttons, cards, checkable option cards, chips, segmented buttons, checkboxes, the slide-to-lock slider, the countdown ring, the keypad bottom sheet, dialogs, Material 3 type and colour |
| [Material Symbols](https://github.com/google/material-design-icons) | All icons |
| [PowerMenu](https://github.com/skydoves/PowerMenu) | Settings menu |
| [Shimmer for Android](https://github.com/facebook/shimmer-android) | "Slide to lock" label |
| [AndroidViewAnimations](https://github.com/daimajia/AndroidViewAnimations) | Entry animations, shake on a wrong key |
| [Elastic Views](https://github.com/skydoves/ElasticViews) | Springy press on app tiles |
| [Android Ripple Background](https://github.com/skyfishjy/android-ripple-background) | The pulsing "live" dot |
| [Konfetti](https://github.com/DanielMartinus/Konfetti) | Celebration when a full session ends |
| [Shizuku API](https://github.com/RikkaApps/Shizuku-API) | Device-owner setup without a computer |

## Roadmap

- [x] Signed release builds and GitHub Releases
- [ ] Schedules ("every weekday at 9")
- [ ] Session history
- [ ] Translations

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Bug reports with phone model and Android version are especially useful,
since device-owner behaviour varies between manufacturers.
