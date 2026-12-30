# Stillport 0.42

Developer preview for Android 13 and newer. Package `dev.stillport`, version code 42, compile and target API 36. This version adds no permissions. Keep the same application ID and signing key when upgrading. Open once if Android asks to restore GPS access. Keep Auto Transfer enabled.

## What changed

- **Bursts.** When a single queue item turns into another after download, the receiver reopens the saved file through its import history. It can then follow the next entry without waiting for another camera event. It yields every 12 entries. It withholds a delivery receipt if the directory changes, empties or conflicts with the count.
- **Wi-Fi.** The camera gets up to 1.5 seconds to signal readiness. A positive response or queued photo starts the request sooner. This removes the experimental extra two seconds on slower first joins and avoids an immediate blind request on a recent reconnect. A silent targeted reconnect can fall back to the saved name. If Android reports the network unavailable, the dashboard offers a manual retry while the camera link is active.
- **Dashboard.** The session count spans Wi-Fi reconnects while Bluetooth remains connected. GPS totals distinguish estimates. The screen explains when to wait for the camera’s send indicator. Setup, photo tools and troubleshooting are grouped separately. The wide layout puts status beside the controls.
- **Ultra HDR.** Choose a photo from the dashboard. The result offers to open the original and the HDR copy individually. Repeat exports check the previously saved copy first.

## Verification

| Environment | Outcome |
| --- | --- |
| JVM with synthetic camera | 38 passing groups. In a simulated moving queue the previous receiver stopped after 3 of 7. The new one saved 7 of 7, with 8 directory reads and no premature receipt. A 27-image stream took three bounded turns. |
| Loopback HTTP | Both original and chunked range cases preserved exact JPEG bytes. |
| Android 16, API 36 emulator | Signed in-place upgrade from 0.41 and app launch. Separate simulation build published seven synthetic 6000 × 4000 JPEGs with the screen asleep. Android recognized the gain map in a separately exported copy. |
| Simulated network callbacks | A silent targeted request was released after 6.0 seconds. A delayed success at 6.35 seconds was retained when the camera had responded. An unavailable network stopped automatic retries. A camera stop during the next request released the network. |
| Real TZ300 on Android 17, **0.41** | Seven additional full-size files across three Wi-Fi sessions. Initial join took 33.34 seconds. One reconnect took 3.85 seconds. Android then reported a network unavailable. A manual retry joined in 3.94 seconds. The phone still had one unresolved history entry whose age was unknown. |

The queue model reproduces the symptom. It does not establish the exact sequence inside the camera. Synthetic timing exercises the state machine only. The first connection on a particular phone can still be slow. Hardware testing of 0.42, including phone HDR display, remains open.

## Suggested field check

1. Update in place. Confirm the existing link, Auto Transfer, Quick Wi-Fi and GPS preferences. Leave the other camera app closed. Keep Original selected on the TZ300.
2. Lock the phone. Turn on the camera in shooting mode. After the GPS icon is solid, take a short burst with a known count. Leave the camera on. Note when its send icon clears.
3. Match each new capture once by time and dimensions on the phone. Confirm embedded GPS on a known shot without sharing coordinates. Confirm that an older import stays held if removed from the phone. A pending count alone cannot identify which photo is missing.
4. Leave Auto Transfer on. After the send icon clears, select Playback yourself and check for missing photos. A complete burst should produce zero duplicate saves.
5. Use **Ultra HDR** to compare the same photo in an HDR-capable gallery. Check Google Photos backup separately after normal internet returns. Keep the camera originals.

See the [testing guide](docs/TESTING.md) and [camera notes](NATIVE-TRANSFER-RESEARCH.md).
