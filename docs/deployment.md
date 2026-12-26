# Dealership pilot checklist

Dealership demonstrations and commercial installations require [prior written permission](mailto:kalle.t.sipila@outlook.com) under the [C1Drive license](../LICENSE).

This build is a test release for evaluation while parked. Record the head-unit model, Android version, firmware, RAM, screen size, receiver app and adapter for each test. Keep the original Home app available until recovery has been tested.

## Prepare a demo unit

1. Install C1 Drive and leave **Prefs → OBD2 diagnostics** off. Choose the correct vehicle, door count, paint, units and driver side. Hold the large dock key to select the installed projection receiver.
2. With the adapter unplugged and the network disconnected, restart the unit. Confirm the settings survive, the top edge opens Android controls, and the launcher shows no diagnostic warnings. Confirm GPS works outdoors with location permission and that a missing fix displays a dash.
3. Check sleep, ignition restart, reverse-camera takeover, audio focus, phone calls, steering-wheel buttons and returning from CarPlay or Android Auto. Test the lowest-memory unit during repeated projection sessions.
4. Enable diagnostics only for a compatible vehicle and adapter. Verify live data against an independent scan tool. Test unplugging the adapter, declining permissions and turning diagnostics off mid-session. Never present simulator values as real readings.
5. Before handover, disconnect paired phones, clear test trips and app data, remove any demo notification access and confirm the default Home selection can be reversed.

## Before commercial distribution

- Use a protected production signing key, test the signed upgrade path and document how to roll back. The public development certificate is for testing. A new key may require uninstalling the test package first.
- Review vehicle marks, image and model rights, attribution, receiver licenses and marketing language. Avoid suggesting OEM endorsement.
- Document consent and retention for GPS, notification access and trip totals. Establish a support contact, firmware compatibility list, safety review and update process.
