# C1 Drive 1.1.1 • Android Home

Offline landscape dashboard for a 2010 Citroën C1 1.0 12V five-door manual. Package `com.c1drive.dashboard`. Supports Android API 23 and newer on armeabi-v7a, arm64-v8a and x86_64. This is an independent diagnostic aid. Keep the factory instruments in view.

[![Offline Home screen with a blue five-door Citroën C1, clock, CPLink and app shortcuts](docs/screenshots/launcher.png)](docs/screenshots/launcher.png)

## Compatibility 3D

The default renderer in 1.1.1 works without OpenGL. If the car is flat after updating, press **View 3D** once. These captures show the offline launcher on an Android 9 emulator.

| Reset | Top |
| --- | --- |
| ![Software-rendered C1](docs/screenshots/compatibility.png) | ![Overhead view](docs/screenshots/compatibility-top.png) |

## Screenshots

These 1024 × 600 Android emulator captures use simulated driving data. Select an image to open it at full size.

| Live dashboard | Live graphs |
| --- | --- |
| [![Peugeot 107 dashboard with speed, gear, RPM and seven sensor readings](docs/screenshots/dashboard.png)](docs/screenshots/dashboard.png) | [![Engine speed plotted over the latest 120 samples](docs/screenshots/graphs.png)](docs/screenshots/graphs.png) |

| Fault codes | Reading guide |
| --- | --- |
| [![Simulated overheating and stored code P0217](docs/screenshots/faults.png)](docs/screenshots/faults.png) | [![Coolant range highlighted alongside C1 handbook advice](docs/screenshots/guide.png)](docs/screenshots/guide.png) |

| Vehicle settings | Custom paint |
| --- | --- |
| [![Adapter, vehicle profile, door count, accent and paint options](docs/screenshots/settings.png)](docs/screenshots/settings.png) | [![RGB sliders with a purple Toyota Aygo preview](docs/screenshots/color-picker.png)](docs/screenshots/color-picker.png) |

| Primary shortcut | Floating gauge |
| --- | --- |
| [![Installed apps available to replace CPLink](docs/screenshots/shortcuts.png)](docs/screenshots/shortcuts.png) | [![Simulated speed, RPM and battery voltage over Android Calculator](docs/screenshots/floating.png)](docs/screenshots/floating.png) |

## Home without an adapter

1. While parked, install the standalone APK from the file manager. Allow that installer if Android prompts. This release uses the project's development signing key for sideloading. Use your own release key before public distribution.
2. Launch **C1 Drive** normally first. The clock, date, car and shortcuts work without internet, Bluetooth, USB or a paired ECU. The release manifest removes internet and network state permissions. External apps have their own permissions and connectivity requirements.
3. In **Settings → Default Home app**, select C1 Drive. Alternatively open Android Settings → Apps → Default apps → Home app. Choose the original launcher there to undo the change. Some head-unit manufacturers lock this setting. On those systems C1 Drive can still open as an ordinary app.
4. **Apps** searches installed Android launcher activities. Choose **Edit shortcuts** or hold a tile to assign a different app. The four defaults are system settings, clock, files and calculator where available. Empty slots show **Add app**. CPLink detects a matching installed activity. Hold the top-bar button or choose Apps → Edit shortcuts → Primary app to replace CPLink with any installed app. The button adopts its name and icon. Use Restore CPLink in the picker to reset. C1 Drive does not supply CarPlay software or licensing.
5. Under Settings, choose the accent, body paint, clock format, 2D Lite mode, speed units, gear calibration and eco arrows. The panoramic dusk scene uses only local vectors. Drag the 3D car to orbit or select Side, Top, Chase or Reset. The 3D model is adapted from [3DDomino’s Citroen C1](ATTRIBUTION.md) under CC BY 4.0. If the OpenGL view fails to start, the app switches to the software renderer.
6. With live data the gauges and telemetry replace the clock and shortcut tiles. CPLink and the Apps menu stay available. Disconnect to return to the standalone Home layout.

## Vehicle profiles and colors

Open **Settings → Home & display → Vehicle** for Citroën C1, Toyota Aygo or Peugeot 107. Select 3 doors or 5 doors under Body style. All three profiles represent first-generation 1.0 petrol manuals. The licensed three-door C1 base has additional side trim, rear door seams and handles for the five-door option. The Aygo and 107 are visual adaptations with different dashboard branding, front grilles and badge details. The profiles share the base shell, driving logic and saved calibration. Check tyre and gearbox calibration if moving between vehicles. These are stylized models, not manufacturer CAD data.

The C1 starts in blue. Press a swatch for a preset or the **+** beside Body paint or Accent for the RGB mixer. The preview uses the lightweight illustration. Drag the three sliders and tap Apply. A dark accent can make text unreadable, so brighten it until Apply becomes available. Paint can use the full RGB range. Selections are local and shared across the three profiles.

## Floating window

While parked, enable **Settings → Floating gauge · primary app** and allow **Display over other apps** for C1 Drive. On some Android versions, select C1 Drive from the list first. Return to the app and launch the primary shortcut. No permissions for accessibility or app usage tracking are requested.

The gauge shows speed, RPM and adapter voltage, with a SIM label when simulated. Offline it shows the local clock. Drag the readout to move it. Close with × or return to C1 Drive. The window follows the launcher session and may stay visible if you switch to another app without returning to C1 Drive. Opening CarPlay independently does not start it. The window is drawn on the Android host only. Android Go, protected screens, some CarPlay receivers and OEM firmware may suppress overlays or stop background diagnostics. The gauge hides stale readings if updates stop.

## Optional diagnostics

- **USB** — Use a USB host or OTG port and a USB serial ELM327. In Settings choose USB → Detect and select the adapter. Grant Android USB access. The default is 38400 baud, 8N1. If initialization times out, check the vendor's setting and try 9600, 57600 or 115200. The app uses the first port of a driver recognized by [usb-serial-for-android 3.9.0](https://github.com/mik3y/usb-serial-for-android/tree/3.9.0), including CH340, FTDI, CP210x and PL2303 families. A generic USB cable alone cannot communicate with the ECU.
- **Auto-connect** reconnects the saved adapter on launch. USB also detects reattachment. Android may ask for permission again. With multiple identical devices, unplug the others or manually reselect after reconnecting. USB identity uses vendor and product ID, with a temporary device ID for duplicates.
- **Classic** — Pair the Bluetooth ELM327 in system settings, then choose Classic → Paired. **BLE** — choose BLE → Scan. Grant Nearby devices on Android 12+ or Location on earlier versions. Older Android builds may require the Location switch for scanning. Only the Bluetooth modes request these permissions.
- **Simulator** — explicitly select this mode to try the gauges and graphs. Trigger overheating and P0217 from Fault Codes. Simulator data does not resume automatically at startup.
- **Fault codes** — Mode 03 reads stored emissions codes. Record them before resetting. Mode 04 requires zero RPM and zero speed, ignition on and confirmation. It can reset readiness monitors and erase freeze-frame data. It does not repair the cause. The local dictionary is a subset of generic codes. ABS, airbag and manufacturer-specific modules are outside scope.

## Interpreting readings

- Battery is the adapter supply voltage (ATRV). Unsupported or invalid PIDs show a dash. Fuel trim graphs use a ±25% display range. Live Graphs retains 120 samples, spaced at least 500 ms apart. Sampling varies with the adapter.
- Gear uses nominal ratios 3.545, 1.913, 1.310, 1.027 and 0.850, a 3.55 final drive and 1.75 m rolling circumference. These are assumptions for the petrol manual. Check the gearbox and tyres on the individual car. Neutral also covers low speed or an unmatched ratio. No clutch or reverse sensor is available.
- For calibration, record stable speed and RPM in a known gear. While parked, adjust the percentage to 100 × (km/h × 1000 / RPM) / nominal speed per 1000 RPM. Nominal fifth is about 34.8 km/h per 1000 RPM. Eco arrows use 2600 and 1400 RPM thresholds and cannot account for road conditions.
- Coolant above 100 °C turns the studio red. Stored faults turn it amber. These are display thresholds. Follow the vehicle handbook for warning lights and overheating. Avoid interacting while moving.

## Rebuild

Use JDK 17, Android SDK 34, Build Tools 34.0.0, NDK 26.1.10909125 and CMake 3.22.1. Set ANDROID_HOME and JAVA_HOME. Node 24 was used for this build. The checked-in Android tree was generated with Expo SDK 51. Keep the included Android tree for the Home and USB native modules, permissions, activity overrides, ABI selection and keep-awake flag. Expo Go does not include these native Bluetooth drivers.

```sh
npm ci
npm test
npx tsc --noEmit
npm ls --all
cd android
NODE_ENV=production ./gradlew assembleRelease --max-workers=4
```

The output is `android/app/build/outputs/apk/release/app-release.apk`. Build from the checked-in bare project. Regenerating android with prebuild --clean deletes the custom Kotlin bridge. The first dependency download needs network access on the build machine, including JitPack for the USB driver. The development signing key is excluded from Git. A new clone uses its local Android debug key, so updates over a differently signed APK may require uninstalling the old version and resetting preferences. The model and Lite illustration are generated locally from geometry and SVG. No network service is needed to drive the dashboard.
The indexed mesh is included. See [model attribution and conversion](ATTRIBUTION.md) to regenerate it.

## Battery display

On the connected dashboard the Battery row shows the ELM327 supply voltage in volts to one decimal place. The bar spans 0–16 V. Amber highlights readings below 12 V or above 15 V. A running engine can show alternator output, and a dongle can introduce measurement error. This reading cannot establish battery health or a reliable state-of-charge percentage. The simulator generates example values.

## Rendering quality

**Compatibility 3D · no OpenGL** is the default in 1.1.1. If your previous installation saved 2D Lite, tap **View 3D** once. The native software renderer projects the same car mesh with a depth buffer, supports drag and all four presets, and redraws only when the view changes. Wheels are static and lighting is simplified in this mode. Turn compatibility off in Settings to use the accelerated renderer with animated wheels and lighting.

**High resolution · 4× SSAA** is enabled by default for the accelerated renderer only. Android renders just the car surface at up to twice its displayed width and height, then a GPU shader averages four samples per pixel in linear light and converts back to sRGB. This is supersampling. The scale is limited to 2.2 million pixels and a 3072-pixel edge where possible, with a floor of native resolution. On slower hardware disable this setting to use native resolution or enable 2D Lite. No 3D frames are requested while parked with a stationary camera after the initial render. A lightweight SVG stands in while OpenGL starts.

## Offline reading guides

While parked, tap a telemetry row or open Live Graphs → Reading guide. All nine sensor guides are available without an adapter. One range is highlighted for a current value. The simulator is marked SIM. The speed guide always uses the ECU's km/h scale.

Source: [2010 Citroën C1 English owner's handbook](https://manual-directory.com/manual/2010-citroen-c1-owners-manual/) ([PDF](https://gimmemanuals.com/owners/2021/03/2010-citroen-c1-owners-manual.pdf)). References use the printed pages.

- pp. 16–17 — manual reverse selection, speedometer and rev counter.
- p. 19 and p. 70 — coolant warning, pressure and cool-down.
- p. 20 — battery charge and emissions warning lamps.
- p. 71 — battery checks and air filter service.
- p. 86 — 998 cc engine output, torque and fuel.

The text summarizes the handbook and includes a short quoted stop instruction from p. 19. Sensor ranges, voltage bands, fuel-trim interpretation and operating examples are diagnostic heuristics. They do not specify ECU fault thresholds or prove a malfunction. Follow the actual vehicle's warning lamps, handbook and professional advice. Aygo and 107 profiles identify the source as C1-specific.
