# C1 Drive

Offline landscape dashboard for a 2010 Citroën C1 1.0 12V five-door manual. Package `com.c1drive.dashboard`. Supports Android API 23 and newer on armeabi-v7a, arm64-v8a and x86_64. This is an independent diagnostic aid. Keep the factory instruments in view.

## Install and connect

1. While parked, copy the APK to the head unit. Allow installation from the file manager if prompted. Open the APK and install. The release variant includes the Hermes bundle and uses the Expo template's development signing key for sideloading. Use a private signing key before any public distribution.
2. First launch starts Simulator. Try the camera buttons and drag to orbit. Tap 2D Lite to reduce GPU use. Under Fault Codes, simulate overheating and confirm P0217 appears. End the test before connecting.
3. Fit the ELM327 to the diagnostic port, turn on the ignition and enable Bluetooth. For Classic, pair in Android settings first, then choose Settings → Classic → Paired devices. For BLE, choose Settings → BLE → Scan BLE. Select the adapter by name and address. Close other OBD apps. Grant Nearby devices on Android 12+ or Location on older systems. Android 6–11 can also require the system Location switch for BLE discovery.
4. Check for the green OBD2 indicator. Enable Auto-connect to reconnect to the last successful hardware selection on startup. If disconnected, readings are blank. Some aftermarket head units expose Bluetooth only to their built-in phone app. These require Android-accessible RFCOMM or BLE support to work.
5. Read stored emissions codes with Mode 03. Record the results before any reset. Mode 04 requires zero RPM and zero speed, ignition on, and explicit confirmation. It can reset readiness monitors and erase freeze-frame data. It does not repair the cause. The local dictionary is a subset of generic codes. ABS, airbag and manufacturer-specific modules are outside scope.

## Interpreting readings

- Battery is the adapter supply voltage (ATRV). Unsupported or invalid PIDs show a dash. Fuel trim graphs use a ±25% display range. Live Graphs retains 120 samples, spaced at least 500 ms apart. Sampling varies with the adapter.
- Gear uses nominal ratios 3.545, 1.913, 1.310, 1.027 and 0.850, a 3.55 final drive and 1.75 m rolling circumference. These are assumptions for the petrol manual. Check the gearbox and tyres on the individual car. Neutral also covers low speed or an unmatched ratio. No clutch or reverse sensor is available.
- For calibration, record stable speed and RPM in a known gear. While parked, adjust the percentage to 100 × (km/h × 1000 / RPM) / nominal speed per 1000 RPM. Nominal fifth is about 34.8 km/h per 1000 RPM. Eco arrows use 2600 and 1400 RPM thresholds and cannot account for road conditions.
- Coolant above 100 °C turns the studio red. Stored faults turn it amber. These are display thresholds. Follow the vehicle handbook for warning lights and overheating. Avoid interacting while moving.

## Rebuild

Use JDK 17, Android SDK 34, Build Tools 34.0.0, NDK 26.1.10909125 and CMake 3.22.1. Set ANDROID_HOME and JAVA_HOME. Node 24 was used for this build. The checked-in Android tree was generated with Expo SDK 51. Keep this tree to retain the native keep-awake flag, ABI selection and manifest edits. Expo Go does not include these native Bluetooth drivers.

```sh
npm ci
npm test
npx tsc --noEmit
npm ls --all
npx expo prebuild --platform android --no-install
cd android
NODE_ENV=production ./gradlew assembleRelease --max-workers=4
```

The output is `android/app/build/outputs/apk/release/app-release.apk`. Avoid prebuild --clean unless reapplying the native changes. The model and Lite illustration are generated locally from geometry and SVG. No network service is needed to drive the dashboard.
