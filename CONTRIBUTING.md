# Contributing to Darkbox

Thanks for helping. Darkbox is small on purpose, so a short read of this guide saves everyone time.

## Principles

1. **Tight by default.** Every feature is checked against "could this become a way out of the box?"
   New escape hatches need a strong reason and must be opt-in during setup, never changeable mid-session.
2. **No network, no accounts, no tracking.** Darkbox has no internet permission and should keep it that way.
3. **Use library components, don't hand-build widgets.** Pick from Material Components or a maintained library in
   [awesome-android-ui](https://github.com/wasabeef/awesome-android-ui) that is published to Maven Central.

## Development

```sh
./gradlew assembleDebug
./gradlew recordPaparazziDebug   # after any UI change; commit the updated snapshots
./gradlew verifyPaparazziDebug   # CI-equivalent check
```

Testing lockdown needs a real phone (or emulator) set as device owner. See the README's Install section.
An emulator image without Google accounts is the fastest way to try it:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell dpm set-device-owner com.basicphone.launcher/.AdminReceiver
```

## Pull requests

- Keep each PR focused on one change.
- Include before/after snapshots for UI changes.
- For lockdown changes, list the phone model and Android version you tested on, and what you tried to escape with.

## Reporting bugs

Open an issue with your phone model, Android version, what you did and what happened.
If you found a way out of a running session, please report it privately first (see [SECURITY.md](SECURITY.md)).
