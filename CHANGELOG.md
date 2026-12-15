# Changelog

## 0.6.0

### Added
- **Set up without a computer.** "Set it up" on the home screen opens a five-step wizard that makes Darkbox device
  owner through Shizuku over Wireless debugging. Each page is worked out from the phone's real state, so leaving for
  Settings or Shizuku and coming back always lands on the right step; it moves on by itself once Shizuku is running.
- The wizard lists the accounts (by app: Google, WhatsApp…) and extra users or profiles that are in the way, and links to where to remove them.
- dpm errors are explained in plain words (accounts, extra users, another owner, Xiaomi's security toggle).
- Wireless debugging is switched off again once Darkbox is owner.
- "I have a computer" shows and copies the adb command.

- Signed APKs on GitHub Releases, published by a Release workflow when a version tag is pushed.

### Fixed
- Step progress bars no longer animate up from zero each time a setup page opens.

## 0.5.2

### Faster
- "Edit" opens instantly: the app list is built in the background and cached, the picker is a RecyclerView that
  only builds visible rows, and icons load off the main thread into a cache.
- The default dialer and SMS app are looked up once instead of four times per installed app.
- Taps act immediately; the bounce plays alongside instead of delaying the action.
- Screens fade in within ~250 ms (was ~700 ms); screen transitions take 120 ms.
- The animated background renders at 1/8 size and pauses when it isn't visible.
- The countdown only re-lays out once a second.

## 0.5.1

### Fixed
- Crash when starting a session on Android 9 (foreground service type needs Android 10).
- Crash on every screen on Android 9 and 10 (edge-to-edge insets used Android 11 APIs); now uses AndroidX compat.
- Boot receiver now ignores broadcasts other than boot completed.

### Changed
- Replaced the `QUERY_ALL_PACKAGES` permission with a narrower `<queries>` declaration.

### Added
- 69 tests: Robolectric logic and flow tests (including Android 9 and 10), alongside the screen snapshots. CI runs them and lint.

## 0.5.0

### Changed
- Every control now comes from a library: Material Components 3, PowerMenu, Facebook Shimmer, AndroidViewAnimations,
  Elastic Views, Android Ripple Background and Konfetti. Icons are Material Symbols.
- Countdown is a Material circular progress ring; the friend-key keypad opens in a Material bottom sheet.
- Settings open as a PowerMenu; removing device owner asks in a Material dialog.
- Full sessions end with confetti.

### Removed
- Hand-drawn glass panels, icons, chromatic text and the custom countdown dial.

## 0.4.0

### Added
- First-run setup, one choice per screen: pick up to six apps, choose how tight, share a friend key.
- Three exit modes: **No way out**, **Friend key** (6-digit key held by someone you trust, 3 tries then a 5-minute lock-out) and **Cool-down** (10 more minutes before the exit opens).
- In-app keypad for the friend key, so no system keyboard is needed inside the box.
- "Out early" summary screen; only full sessions count towards the session total.
- Settings sheet on the home screen: change apps, change exit mode, remove device owner.
- Darkbox mark and wordmark.

### Changed
- Home screen redesigned to fit on one screen with no scrolling.
- Liquid-glass surfaces now use a real backdrop blur with saturation, inset highlights and soft shadows.

## 0.3.0
- Liquid Glass redesign: drifting iridescent background, glass panels, iridescent countdown dial.

## 0.2.0
- Fits any screen size; choose icons, names or both inside the session.

## 0.1.0
- First version: a 45-minute lockbox with a fixed list of essential apps.
