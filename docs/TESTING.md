# Testing Stillport

Start in the repository root with JDK 17 and Android SDK 36 on your path. Run `bash regression.sh` first.

The JVM suite covers queue races, byte ranges, reduced responses, wrong dimensions, incomplete files, playback and authorization guards, mixed batches, stable identities, SOAP recovery and early GPS. The optional wire test sends synthetic JPEGs over a loopback HTTP socket. Port 50001 on 127.0.0.1 must be free.

    javac -d tests -cp tests WireTest.java
    java -Djava.awt.headless=true -cp tests dev.stillport.WireTest

For the Android integration test on macOS, use a fresh disposable emulator. The fixture is a separate package. It substitutes synthetic camera, Bluetooth, Wi-Fi and GPS boundaries and writes generated JPEGs to the emulator. The normal build has no simulation launch flag.

    bash link-test.sh dual

Use the last printed directory as FIXTURE_DIR. Install one fixture variant per fresh emulator unless you use a shared test-only key. Replace emulator-5554 with the test emulator serial.

    adb -s emulator-5554 install -g "$FIXTURE_DIR/Stillport.apk"
    adb -s emulator-5554 shell am start -W -n dev.stillport.linksim/dev.stillport.Main --ez fixture20 true --ez four true --ez approx true
    adb -s emulator-5554 shell input keyevent 223
    sleep 15
    adb -s emulator-5554 shell logcat -d -s StillportLink:I

Expect four generated full-resolution phone copies with simulated early GPS. A subsequent button check in simulated Playback finds four and saves zero new files. On a fresh fixture, omit the four and approx extras and add one of the options below.

| Extra | Expected result |
| --- | --- |
| --ez smaller true | The camera ignores the range and sends another small copy. It stays pending. |
| --ez broken true | The server gives an incomplete range. No partial file is published. |
| --ez recording true | The full-size retry succeeds while the camera remains in recording mode. |
| --ez delay true | The connection checks the queue before a shot notification. |
| --ez manual true | There is no native Wi-Fi request. A dashboard check waits for one. |

To test import history with four generated files, use --ez fixture20 true --ez four true --ez audit38 true --ez delay false on a disposable emulator. The simulator transitions to idle Playback. Move two generated phone files into Trash. Run **Check for missing photos**. Verify two are held and no new files saved. The cleanup review should find the two remaining copies. Restore just one of the removed files. Repeat the card check and restart the simulator with the same flags. Check that exactly three phone files are visible. A one-byte change to a phone copy must exclude it from cleanup verification even when its file size is unchanged. Keep any simulator signing key separate from the production project key. The optional sim38.jks is for simulator upgrades only.

For the 0.36 case, use --ez short36 true with four photos. The simulated camera supplies a shorter X-FILE_SIZE. Verify four remain pending through a normal card check. Repeat with --ez full35 true --ez unknown36 true instead of short36. The fixture supplies originals after an unknown Playback response. Verify a fresh idle check, four saves and no duplicates on another check.

For the earlier recovery path, add --ez full35 true to the four-photo simulator invocation on a fresh install. The fixture reduces the first batch, rejects ranges, then serves originals only after idle Playback initialization. Expect four new photos and zero pending. Add --ez rejoin35 true to simulate a failed first association, then tap Check for missing photos once.

For the file picker and GPS tests, use a fresh simulator with --ez card35 true only. Tap Settings → Manual import & diagnostics → Recover from card. Select the four generated P1000801.JPG through P1000804.JPG files from Download/Stillport Test. Confirm. Verify four unchanged originals and one GPS tag. Review missing GPS should suggest two photos from 30 and 35 seconds before the reference. Confirm both, then review again to verify no duplicate suggestions.

To exercise the two-image case on a fresh emulator, run the simulator with **--ez fixture20 true --ez four true --ez preview39 true --ez approx true --ez delay false**. Four synthetic 6000 × 4000 images should import with four approximate GPS tags. Create an Ultra HDR copy of one via Photo quality. Check that Android recognizes its gain map, it retains the same full-size base scan and EXIF, and selecting it a second time leaves only one copy. The simulator provides a highlight ramp, a 1,020-byte XMP payload between EXIF and the MP index, a secondary preview and a simulated location. The fixture contains no camera photos or captured metadata.

## A burst with a moving queue

On a disposable emulator using the dual fixture, start from clean fixture storage. The generated photos use a synthetic landscape. Leave the screen asleep through the transfer.

    adb -s emulator-5554 shell am start -W -n dev.stillport.linksim/dev.stillport.Main --ez fixture20 true --ez rolling42 true --ez preview39 true --ez approx true --ez delay false
    adb -s emulator-5554 shell input keyevent 223

Expect seven different full-size JPEGs with seven simulated estimates, no duplicate publication and no receipt for a changing directory. Wake the emulator and use **Ultra HDR** to create a display copy. Android should recognize the gain map. Repeat with the same image and check for one export. The JVM test `RollingTest` also covers 27 consecutive entries, a cycle, a removal, interrupted publication and a superseding event.

## Wi-Fi timing test

Use a disposable API 36 emulator with its default virtual network. Build with **bash link-test.sh wifi**. Install the simulator from the last printed directory with the same emulator-only instructions as the dual fixture. Launch with **--ez fixture20 true --ez four true --ez preview39 true --ez approx true --ez delay true**. This variant replaces the camera, GPS and network callbacks, using the actual app join loop, Android request builders, UI, services and MediaStore. It creates no system Wi-Fi request. The control flow uses a synthetic network callback, with the emulator’s default network as an opaque handle. No camera traffic goes to that network.

In the StillportLink log check for a 1,500 ms camera readiness window on cold and recent connections, one ordinary fallback after six seconds, a single delayed success with two channel hints, then refusal without automatic retry, then a release during association. The fixture generates the repeated camera events. Wait 30 seconds. Expect four originals once. Relaunch using **--ez early41 true** to send the queue notification during the cold guard.

## Project map

- Link, Legacy, Cadence and Resume manage Bluetooth, service lifecycle and permissions.
- CardPass, ShotQueue, Transfer, Original, Camera and Recovery handle the transfer and its integrity checks.
- Album, Jpeg, EarlyFix and GpsExif validate and publish files.
- CardOriginal and CardImport handle selected originals. Burst, GpsRepair and GpsReview implement opt-in review.
- ImportHistory, CardReview and CardAudit separate phone removal, deliberate restore and verification. QuickJoin limits optional camera Wi-Fi hints.
- MpfPreview validates the embedded preview layout. PhoneHdr and UltraJpeg handle deliberate, local HDR exports.
- Main, Home, CameraArt, Mark, LinkScreen and BluetoothCheck implement the native interface.
- [Protocol notes](../NATIVE-TRANSFER-RESEARCH.md) distinguish observed hardware behavior and test assumptions.
