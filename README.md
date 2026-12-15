# Darkbox

**Lock your Android phone for 45 minutes with no way out.** Only the essentials work: call, message, pay (UPI),
Uber and Maps. Nothing else: no WhatsApp, no Instagram, no browser, no Settings. When the 45 minutes are up, your phone
goes back to normal by itself.

![screens](design-preview.png)

## How it works
1. Open **Darkbox** from your normal launcher and **slide to lock**.
2. For 45:00 the phone *is* the box: a countdown dial, plus Phone, Messages, your UPI apps, Uber/Ola/Rapido and Maps.
3. Any detour brings you back: Home and Back land on the box, and **turning the screen off puts the box back on top**.
4. At 0:00 it opens up by itself. *Done.* Tap "Another 45" or go back to your phone.

Between sessions your phone is completely normal, and your usual launcher stays the default.
On the start screen you choose how the session screen shows apps: **icons and names**, **icons only** or **names only**
(you can only change this between sessions).

## How tight it is
| Escape attempt | Result |
|---|---|
| PIN, early exit, pause | **Don't exist.** There's nothing to unlock |
| Pulling down from the top (notifications, Quick Settings) | Disabled |
| Recents, power menu | Disabled |
| Settings, Play Store, browser, any other app | Can't start (lock-task allowlist) |
| Restart or switch off the phone | Comes straight back into the box. **Time spent off doesn't count** |
| Changing the date or time | Blocked, and the timer uses uptime anyway |
| Safe mode, guest user, uninstall, reset from Settings | Blocked |
| adb, USB debugging, USB file transfer, SD card | Blocked during a session |
| Installing apps | Blocked during a session |
| Editing the allowed list | Not possible. The list is fixed in code |

**Still works:** incoming and outgoing calls, emergency calls, alarms going off, and Google sign-in or payment screens
inside the allowed apps. **The only way out** is a factory reset from the phone's recovery menu, which wipes everything.

## Setup (once)
Darkbox has to be the phone's **device owner**. Android only allows this when the phone has **no accounts and no extra
users or profiles**, so remove them first (they can be re-added straight after).

**With a computer:**
```sh
adb install Darkbox.apk
adb shell dpm set-device-owner com.basicphone.launcher/.AdminReceiver
```

**Without a computer (Android 11+):** install Termux (F-Droid), run `pkg install android-tools`, turn on
Developer options → Wireless debugging, open split screen with Termux, then:
```sh
adb pair localhost:<pairing port> <code>
adb connect localhost:<port shown on the Wireless debugging screen>
adb shell dpm set-device-owner com.basicphone.launcher/.AdminReceiver
```
Then turn off Wireless debugging, add your accounts back, and install Uber, Maps and your UPI app.

| Error | Fix |
|---|---|
| `already some accounts on the device` | Remove every account: Google, Samsung, Xiaomi, WhatsApp Business… |
| `already several users` | Delete Secure Folder, Second space, Dual apps or the work profile |
| `SecurityException` (Xiaomi) | Turn on *USB debugging (Security settings)* |

**To uninstall:** between sessions, tap *Remove device owner* on the start screen, then uninstall normally.

## Design
Two warm worlds. **Outside a session is the cream "hallway"**: the start and done screens, with rounded cream cards,
soft shadows and ink text. **Inside is the warm dark "room"** (`#1A1A1A`, never cold grey). There's one accent, green,
and it only ever means *locked in*.

- **Type:** DM Serif Display for titles, numbers and quotes; Inter for interface text. Both are open-license (OFL).
- **Shapes:** everything is a pill or a circle. App icons are masked round and shown in warm grey.
- **Motion:** one signature pulse, a slowly breathing green dot. The session dial (`session.gif`) has 120 ticks that
  light up as time passes, a glowing green leading tick, a breathing green glow and odometer-style digits.
- **Session layouts:** circular icons with names (3 per row), icons only (4 per row), or names as pills.

## Development
```sh
./gradlew assembleRelease          # → app/build/outputs/apk/release/app-release.apk
./gradlew recordPaparazziDebug     # renders every screen → app/src/test/snapshots/
```
Kotlin, no runtime dependencies, minSdk 28, targetSdk 35. Signed with the debug key. Use your own keystore for
real updates, because a device-owner app can only be updated with the same signing key.

| File | What |
|---|---|
| `Session.kt` | 45-minute timer on uptime, with checkpoints (survives reboots; off-time doesn't count) |
| `Lockdown.kt` | Every device-owner policy: `begin()` seals the phone, `end()` opens it |
| `SessionService.kt` | Runs the session from start to finish: checkpoints, brings you back when the screen turns off, ends at 0:00 |
| `BootReceiver.kt` | Puts you back into the box after a restart |
| `SessionActivity.kt` / `StartActivity.kt` | The box, and the start screen |
| `Prefs.kt` | Session screen layout (icons and names / icons / names) |
| `Apps.kt` | The fixed allowlist: Phone, Messages, UPI, rides, Maps |
| `Screens.kt` / `Components.kt` / `Countdown.kt` / `Theme.kt` | UI |
