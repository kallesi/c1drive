# C1 Drive 2.7.0

I built C1 Drive as the minimum viable product (MVP) for my business, **C1Drive**. It started with my own Citroën C1 and a simple goal of making an aftermarket Android screen feel like it came with the car.

**Non-commercial use only.** You can use the app in your own car and modify it for non-commercial purposes. Dealership demos, paid installations and bundling the app with cars for sale require [written permission](mailto:kalle.t.sipila@outlook.com). See the [license](LICENSE) and [third-party credits](ATTRIBUTION.md).

C1 Drive is a native Kotlin home screen and OBD2 dashboard for Android 6+ head units. The launcher works offline with no adapter, account or Bluetooth connection. The app requests no internet permission.

[**Download the APK**](https://github.com/kallesi/c1drive/releases/download/v2.7.0/C1-Drive-2.7.0.apk) · [Release and checksum](https://github.com/kallesi/c1drive/releases/tag/v2.7.0)

![Citroën C1 offline home](docs/screenshots/native-home.png)

[Compare all nine vehicle colors](#vehicle-colors)

The status strip is read-only so Android can use the top edge. Controls, Settings and Prefs are in the bottom dock. **Prefs → Display → Appearance** switches the whole launcher between **Light** and **Dark**. Select **Standard** or **Wide** separately under **Prefs → Display → Home layout**. Upgrading keeps your old selection. New installations start in Dark. With diagnostics off, Dark and Light center the car on a softly lit background between GPS speed and trip totals. Long-press any of the three dock shortcuts to change its app, or use **Prefs → Shortcuts → Dock apps**. The optional CarPlay or Android Auto button has its own assignment. Drag the 3D car to inspect it while parked. Release to return to the front three-quarter driving view. **Wide** retains the original panoramic layout.

Turning on **Prefs → Diagnostics → OBD2 diagnostics** restores the split dashboard in Dark and Light. Connecting an adapter or starting the simulator replaces the trip panel with live readings. Preferences, Controls, Apps, trips, diagnostics, dialogs and the floating overlay follow the selected appearance. The **Settings** shortcut opens Android system settings, which use the radio’s own theme.

## Advanced mode

Turn on **Prefs → Advanced → Advanced mode** to reveal three controls. **Dashboard visual** selects the brand logo and model name or the interactive 3D car. Logo mode skips the 3D renderer, road and wheels. **Drag to rotate** locks or unlocks the 3D camera. **Dashboard media** hides playback controls on Drive while keeping them available in Controls. Turn Advanced mode off to restore the normal dashboard. The overrides are saved for next time. Location and OBD2 stay separate, so changing appearance never starts either service.

| Logo | Interactive car |
| --- | --- |
| ![Logo dashboard](docs/screenshots/package-basic.png) | ![3D dashboard](docs/screenshots/package-car.png) |
| ![Logo and demo readings](docs/screenshots/package-manual.png) | ![3D and demo readings](docs/screenshots/package-both.png) |

These are presentation preferences. Commercial use still requires a separate licence.

## Offline display controls

- **Prefs → Display → Appearance → Auto** uses the local solar day when a GPS fix is available. Otherwise it uses Light from 06:00 to 18:00 local time. Dark and Light remain manual overrides.
- **Prefs → Driving → Speed warning** turns the speed digits red above a personal threshold. Tap the center value to set it or adjust it in steps of five. It starts off, uses the selected units and does not detect posted limits or control the car. Decorative road motion never supplies a speed reading.
- **Controls → Clean screen** blocks touches inside C1 Drive while parked. Hold the center for two seconds or use Back to exit. Detected movement closes the screen. Without a speed source, the launcher cannot tell whether you are parked.

## See it in motion

These 25 fps previews combine Android dashboard captures with the Kotlin renderer and simulated trip data. They show a steady 54 km/h drive and an orbit sweep. Actual head unit frame rates depend on the hardware.

| Driving | Orbit |
| --- | --- |
| ![Animated GPS speed and road](docs/screenshots/drive.gif) | ![Interactive camera sweep](docs/screenshots/orbit.gif) |

| GPS speed and road motion | Quick controls |
| --- | --- |
| ![Emulated GPS feed](docs/screenshots/gps-speed.png) | ![Quick controls](docs/screenshots/controls.png) |

| Light home | Wide home |
| --- | --- |
| ![Light layout](docs/screenshots/light.png) | ![Red C1 in Wide layout](docs/screenshots/paint-red.png) |

## Vehicle colors

Choose **Prefs → My car → Paint** to change the car. **Background → Match car** follows the paint color, while **Independent** lets you choose a separate theme. These screenshots show the five-door C1 in **Wide** with the matching background. Tap any screenshot to see it full size.

| Blue | Teal | Green |
| --- | --- | --- |
| ![Blue C1](docs/screenshots/wide.png) | ![Teal C1](docs/screenshots/paint-teal.png) | ![Green C1](docs/screenshots/paint-green.png) |

| Violet | Red | Orange |
| --- | --- | --- |
| ![Violet C1](docs/screenshots/paint-violet.png) | ![Red C1](docs/screenshots/paint-red.png) | ![Orange C1](docs/screenshots/paint-orange.png) |

| Pearl silver | Slate | Black |
| --- | --- | --- |
| ![Silver C1](docs/screenshots/paint-white.png) | ![Slate C1](docs/screenshots/paint-slate.png) | ![Black C1](docs/screenshots/paint-black.png) |

<details>
<summary>Show paint and background settings</summary>

![Paint swatches and background options in Prefs](docs/screenshots/paint-settings.png)

</details>

## Speed and trips

**No GPS on the radio?** Choose **Prefs → Driving → GPS → Off**. This stops GPS updates. With no active diagnostics source, both layouts hide speed, GPS gear suggestions and trips. Select **Static** or **Road** on the home screen. Set **Prefs → Driving → Road pace** from 1 to 5. Road returns to the 3D front view and animates the wheels and scenery only. It never writes speed or mileage. Live OBD or the simulator takes over when connected.

| Static without GPS | Road without GPS |
|---|---|
| ![Static dashboard](docs/screenshots/offline-static.png) | ![Manual road scene](docs/screenshots/offline-road.png) |

[**Checking a receiver**](docs/screenshots/gps-check.png) — Select **Automatic → Check GPS** in the GPS row. The panel shows whether Android exposes a GPS provider, permission, last fix age, accuracy and speed status. An enabled provider alone cannot confirm the antenna works. Park outdoors with a clear sky, check the antenna and allow several minutes for a first fix. Use **Retry** to restart the listener. A position without reliable speed leaves the speedometer blank.

Allow **precise location while using the app** to use the head unit’s GPS receiver. No network connection is required. The dashboard prefers a fresh OBD speed, including zero, and falls back to GPS when vehicle speed is unavailable for over three seconds. A dash means no reliable reading. GPS can lag, especially under cover. Use the factory instruments.

Tap the speed card or **Controls → Trip** for trip distance, moving time, moving average and top speed. Only totals are saved. Trip recording pauses when C1 Drive leaves the foreground. The simulator never contributes to the trip.

**Prefs → Driving → Live road motion → 5 speeds** opens a preview and lets you adjust the four changeover speeds. Defaults are 15, 35, 60 and 90 km/h. The road stops below 1 km/h, when data expires, and while you rotate the car. Motion resumes once the car is aligned again. Turn road motion off for a static background.

While driving, the launcher uses the orbit mesh with a muted finish. Both lane markers follow its camera projection. Trees move past the distant buildings. The sun uses the local clock and an approximate solar position when a GPS fix is available. Without a fix the illustration uses a 06:00–18:00 local daylight cycle. The night sky uses a decorative moon. No coordinates are written to storage or sent over the network.


Screenshots use a 1024 × 600 Android emulator and injected GPS readings.

## First drive

1. While parked, connect the head unit to Wi-Fi or a phone hotspot. Download the APK in the head unit’s browser. Allow installation from that browser if Android asks, then turn the permission off again.
2. Open C1 Drive and test **Settings** (Android) and **Prefs** (C1 Drive). Select **Prefs → Shortcuts → Default launcher** if you want Home to open C1 Drive. Some factory units restrict this setting.
3. Turn on **Prefs → Shortcuts → CarPlay / Auto button** to show the optional large shortcut. It defaults to off and keeps your choice of app when hidden. **Prefs → Shortcuts → Button style** selects CarPlay, Android Auto, App icon or Text only. Long-press the large dock key or use **Primary app** to choose its launch target independently. Automatic detection looks for CPLink by default and common compatible receivers in Android Auto mode. A compatible receiver app and hardware are required. Changing the label does not change the receiver’s protocol.
4. Tap **Maps** to open your installed maps app. Hold the shortcut to select another app or restore the default. Existing custom assignments are preserved. In **Prefs**, choose the shortcut side, vehicle, door count and paint. **Time format → 12-hour · AM/PM** changes the home clock, status clock and floating clock. The backdrop and controls follow the paint unless you pick a separate theme color. Older Fixed side selections now open in the interactive 3D view.
5. The optional floating clock (a gauge with diagnostics enabled) needs Android's display-over-other-apps permission. It follows the primary shortcut until dismissed or you return home.

| Preferences in Light | Preferences in Dark |
| --- | --- |
| ![Light preferences](docs/screenshots/preferences-light.png) | ![Dark preferences](docs/screenshots/native-preferences.png) |
| ![Light app drawer](docs/screenshots/apps-light.png) | ![Dark app drawer](docs/screenshots/apps-dark.png) |

## Finding a setting

Open **Prefs** on the dock. Tap a category on the left, then tap a setting on the right. Tap anywhere on an on/off row to change it. Swipe up in the right pane for more options. **Settings** opens the Android system settings.

| Category | What you can change |
| --- | --- |
| Display | Appearance, home layout, clock format and floating window |
| My car | Model, doors, paint and background |
| Driving | GPS, units, shift suggestions, speed warning and road animation |
| Shortcuts | CarPlay or Android Auto, app assignments and default launcher |
| Diagnostics | OBD2, simulator, connection and gear calibration |
| Advanced | Logo or 3D view, rotation, media strip, renderer and credits |

## Media and controls

| Light | Dark |
| --- | --- |
| ![Quick controls in light mode](docs/screenshots/controls.png) | ![Quick controls in dark mode](docs/screenshots/controls-dark.png) |

Media volume follows the Android media stream. App brightness affects only C1 Drive. Use **Dim screen** for a temporary reduction and **Restore** to return to the previous level. Moving the brightness slider also exits dim mode.


Use the Music card for previous, play/pause and next. Android dispatches media keys to the active player. **Controls → Track info** offers optional notification access for compatible media sessions. Android grants broad access, but C1 Drive only uses media session information and does not read or save notifications. If the Bluetooth receiver shares album art through Android, the Music card displays it offline. Players that share only text still show the track without a cover. Firmware radios and phone projection may handle their own controls.

**Controls** also has volume, launcher brightness, screen dimming, Wi-Fi and Bluetooth settings, and track information access. Use **Apps** to open other installed software. The app drawer and dock share monochrome icons that follow the selected theme. For unfamiliar apps C1 Drive uses the supplied monochrome icon when available, or converts the installed artwork locally and caches the result. If no usable icon is available, a letter, number or generic symbol takes its place.

## Diagnostics

Diagnostics are off by default, including on upgrade from 2.1.1. Turn on **Prefs → Diagnostics → OBD2 diagnostics** to reveal the adapter settings, Graphs and Faults. Switching it off ends the adapter session, clears the current readings and restores the standard dock. GPS speed and trips work independently.

| Diagnostics enabled | Simulator readings |
| --- | --- |
| ![Adapter settings](docs/screenshots/diagnostics-enabled.png) | ![Simulated engine readings](docs/screenshots/simulator.png) |

| RPM history | Simulated overheating |
| --- | --- |
| ![Engine speed graph](docs/screenshots/graphs.png) | ![P0217 code](docs/screenshots/faults.png) |

Use **Controls → OBD** or **Prefs → Diagnostics → OBD connection**. Simulator is explicitly labeled. Pair Classic adapters in Android Settings first. BLE scans nearby devices. USB requires host support and a compatible serial ELM327 adapter. Match the baud rate in Preferences. Adapter availability varies by head unit.

Tap a reading for offline guidance referencing the 2010 C1 handbook. Gear and shift suggestions are estimates for the 1.0 manual. Battery shows adapter supply voltage, not a charge percentage. Live graphs retain up to 120 samples. Clearing codes resets readiness and freeze frames. Only clear with ignition on, engine off and vehicle stationary. Use the factory instruments and warning lamps.

### Shift recommendations and handbook guidance

**Prefs → Diagnostics → Shift arrows** defaults to on with fresh OBD speed and RPM. It switches off while either signal is unavailable and remembers your preference on reconnect. The simulator can demonstrate both arrows. With shift arrows enabled, the 1.0 manual profile suggests shifting up at 2,600 rpm or above in gears 1–4 and down below 1,400 rpm in gears 2–5. Gear is estimated from speed and RPM. These examples use simulated readings.

**Prefs → Driving → GPS suggested gear** is a separate preference. The manual shift pattern points to a suggested cruising gear based on speed and the calibrated C1 ratios. Only live diagnostics can suggest shifting up or down. It aims for at least 1,700 rpm where possible, with a small buffer to avoid flicker. Below 5 km/h or without a recent fix the suggestion disappears. It cannot detect the engaged gear, clutch, load or gradient. Use your judgment when accelerating or climbing.

![Shift up](docs/screenshots/upshift.png)
![Shift down](docs/screenshots/downshift.png)
![Coolant warning and handbook guidance](docs/screenshots/handbook.png)

[Dealership pilot checklist](docs/deployment.md) covers installation, hardware testing, signing and handover.

## Animation and memory

Camera changes follow the shortest rotation. Road motion waits for the matching 3D frame. Speed numbers change immediately while the speed bar eases to its new value. The GPU keeps the current car frame on a transparent Android surface while the wheels and scenery move. Only software rendering uses the bitmap caches below. Low-memory devices target up to 24 frames per second with a 3 MiB car cache. A typical 2 GB unit targets 30 with 5 MiB. Larger units target 60 with 8 MiB. These are scheduling limits for preview frames and road motion. Actual rates depend on the radio, driver and display. Cache limits exclude the displayed bitmap, GPU resources and temporary render buffers.

## Build the native app

Open `native/` in Android Studio or use the checked-in Gradle wrapper with JDK 17, Android SDK 34, NDK 26.1.10909125 and CMake 3.22.1.

```sh
cd native
./gradlew testReleaseUnitTest assembleRelease
```

Output is `native/app/build/outputs/apk/release/app-release.apk`. Distribution builds use the existing development signing certificate for upgrade compatibility. A local build uses the local debug key unless you provide the original signing key. Keys are excluded from Git.

The [Android app](native/) uses Kotlin for Android Views, Canvas, diagnostics and scheduling. A C++ renderer draws the car with OpenGL ES 2.0 on a background worker. Geometry stays in GL buffers across frames. The renderer presents directly to a TextureView with eglSwapBuffers, with up to 4× multisampling where supported. Only one car frame can be outstanding, so slow devices skip intermediate poses. **Prefs → Advanced → 3D renderer → Software** selects the original Kotlin renderer. Automatic mode falls back on library, EGL, shader or presentation errors. If the driver produces a blank or corrupt picture, select Software manually. Dark, Light, Wide and compact diagnostics all use the [credited C1 mesh](ATTRIBUTION.md) with the Trip camera, satin materials and contact shadows. Parked and moving views share the same cached body. Only the road and wheels animate when speed changes. The software renderer uses the same mesh at up to 480 pixels across during dragging, followed by a supersampled render up to 1088 pixels across on release. The APK excludes the former studio images. Offline guides and vehicle data ship with the APK. The optional offline [asset tools](native/tools/) are only needed to regenerate vehicle assets.

Independent project. See [model and trademark credits](ATTRIBUTION.md).

### Dealership demo updates

Push updated PNGs or GIFs under `docs/screenshots/` to `main` using the existing filenames. The Update dealership demo workflow publishes their hashes and commit ID on the `demo-media` branch. The [website](https://kallesi.github.io/c1drive-web/#demo) reads that index and loads changed previews directly from the pinned commit. Use `light.png` for the homepage and `dark-paint-*.png` for Dark colour options. APK-only changes still require fresh captures.
