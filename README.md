# C1 Drive 2.0

A native Kotlin home screen and OBD2 dashboard for Android 6+ head units. The launcher works offline with no adapter, account or Bluetooth connection. The app requests no internet permission.

[**Download the APK**](https://github.com/kallesi/c1drive/releases/download/v2.0.0/C1-Drive-2.0.0.apk) · [Release and checksum](https://github.com/kallesi/c1drive/releases/tag/v2.0.0)

![Citroën C1 offline home](docs/screenshots/native-home.png)

| Right-side CarPlay · Toyota Aygo | Peugeot 107 |
| --- | --- |
| ![Red Toyota Aygo](docs/screenshots/native-aygo.png) | ![Peugeot 107](docs/screenshots/native-107.png) |

## First drive

1. While parked, connect the head unit to Wi-Fi or a phone hotspot. Download the APK in the head unit’s browser. Allow installation from that browser if Android asks, then turn the permission off again.
2. Open C1 Drive and test **Settings** (Android) and **Preferences** (C1 Drive). Select **Preferences → Default launcher** if you want Home to open C1 Drive. Some factory units restrict this setting.
3. The large bottom-left key looks for CPLink. Long-press it to assign another installed app. CarPlay requires compatible hardware and an installed receiver app. Long-press a dock shortcut to replace it.
4. In **Preferences**, choose the CarPlay side, vehicle, door count and paint. **Time format → 12-hour · AM/PM** changes the home clock, status clock and floating clock. The backdrop and controls follow the paint unless you pick a separate theme color. Drag the vehicle to orbit or select a view. Fixed side mode locks the view.
5. The optional floating gauge needs Android's display-over-other-apps permission. It follows the primary shortcut until dismissed or you return home.

![C1 Drive Preferences](docs/screenshots/native-preferences.png)

## Diagnostics

Choose **Connect adapter** or **Preferences → OBD connection**. Simulator is explicitly labeled. Pair Classic adapters in Android Settings first. BLE scans nearby devices. USB requires host support and a compatible serial ELM327 adapter. Match the baud rate in Preferences. Adapter availability varies by head unit.

Tap a reading for offline guidance referencing the 2010 C1 handbook. Gear and shift suggestions are estimates for the 1.0 manual. Battery shows adapter supply voltage, not a charge percentage. Live graphs retain up to 120 samples. Clearing codes resets readiness and freeze frames. Only clear with ignition on, engine off and vehicle stationary. Use the factory instruments and warning lamps.

## Build the native app

Use JDK 17, Android SDK 34 and the checked-in wrapper.

```sh
cd native
./gradlew testReleaseUnitTest assembleRelease
```

Output is `native/app/build/outputs/apk/release/app-release.apk`. Distribution builds use the existing development signing certificate for upgrade compatibility. A local build uses the local debug key unless you provide the original signing key. Keys are excluded from Git.

The [native project](native/) runs without Node, Expo, Hermes or a game engine. It uses Android Views, Canvas and an on-demand CPU rasterizer with a single cached frame. The mesh has static wheels and simplified lighting. Offline guides and vehicle data ship with the APK. The old TypeScript and Expo project is retained for reference and mesh regeneration. See [1.1.1](https://github.com/kallesi/c1drive/tree/v1.1.1) for the previous Android implementation.

Independent project. See [model and trademark credits](ATTRIBUTION.md).
