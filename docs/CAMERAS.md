# Which Lumix cameras can I try?

[Download the signed Android test build](https://github.com/devectorio/stillport/releases/tag/v0.42) · [Report a camera result](https://github.com/devectorio/stillport/issues/new?template=camera-result.yml) · [Setup guide](../README.md#first-shoot)

## Camera support in 0.42

| Camera | What works or is worth testing | Evidence |
| --- | --- | --- |
| **DC-TZ300** | [Auto Transfer and GPS](#auto-transfer) | Earlier builds received 4864 × 3648 JPEGs and camera GPS on Android 17. The new burst recovery has passed emulator tests. A real 0.42 run is still needed. |
| **DC-ZS300** | [Auto Transfer and GPS](#auto-transfer) | The app recognizes this model and Panasonic lists it alongside the TZ300. No physical Stillport result yet. |
| **DC-TZ99 / ZS99** | [Manual Wi-Fi](#manual-wi-fi) only | Same [Panasonic Image App help group](https://av.jpn.support.panasonic.com/support/spn/global/dsc/help/image_app/en/camera/DC-TZ300_TZ99/index.html) as the TZ300. Untested. |
| **TZ95 / ZS80, G90 / G95** | [Manual Wi-Fi](#manual-wi-fi) only | [Panasonic Wi-Fi and playback guide](https://av.jpn.support.panasonic.com/support/spn/global/dsc/help/image_app/en/camera/DC-G99_TZ95/index.html). Untested. |
| **TZ200 / ZS200, GX9** | [Manual Wi-Fi](#manual-wi-fi) only | [Panasonic Wi-Fi and playback guide](https://av.jpn.support.panasonic.com/support/spn/global/dsc/help/image_app/en/camera/DC-GX9_TZ200/index.html). Untested. |
| **LX100 II, FZ1000 II, G9, GH5, GH5S** | [Manual Wi-Fi](#manual-wi-fi) only | [Panasonic’s Image App model list](https://av.jpn.support.panasonic.com/support/spn/global/dsc/help/image_app/en/). Untested. |

Panasonic documents what **Image App** supports. Cameras can differ in pairing, authorization and how they expose files. Stillport 0.42 limits Bluetooth pairing, background Auto Transfer and camera GPS to TZ300 and ZS300. Do not rename another camera to try to bypass those checks. A camera that works with LUMIX Sync or LUMIX Lab alone has no established Stillport path.

The manual import experiment uses a separate connection that can request a gallery after you finish shooting. A synthetic camera with the model field changed showed that this path can process JPEGs for the names above. That experiment reused the same camera responses for every name. It cannot establish firmware compatibility. The model field may read **unknown** for LX100M2 and FZ1000M2, so report the model printed on the camera.

## Before you start

Use an Android 13 or newer phone and your own camera in a trusted place. Take a neutral JPEG. For a manual test, use a card with just the test shot if possible. The single-photo button selects an unseen file, which can be an older photo on a populated card. Never erase a card to run the test.

Check the original dimensions in the camera. Use Original for the Wi-Fi send size where available. Keep the card until you verify the files and any separate backups you need.

## Auto Transfer

1. Close Panasonic Image App. In Stillport, tap **Pair camera** and match the name on both screens. Stop if asked to replace an existing pairing.
2. Follow [First shoot](../README.md#first-shoot). Keep Auto Transfer on in both places. GPS is optional. For a test without location, leave **Send GPS to camera** and early GPS off.
3. Lock the phone. Take one photo and keep the camera on until its send indicator clears. Approve a matching Android Wi-Fi request if shown. First connection can take more than 30 seconds.
4. Look in **Pictures/Lumix**. Confirm the time and dimensions match the new shot. A phone save and a Google Photos backup are separate checks. If the shot is missing, press Playback on the camera and tap **Check for missing photos**.

## Manual Wi-Fi

Only use this separate workflow if you have finished shooting and want to test manual import. Existing TZ300 Auto Transfer users can leave their setup alone.

1. Close Image App. If Stillport is listening for another camera, turn off **Camera link** first. A manual session can replace saved Wi-Fi details on the phone. Do not replace anyone else’s pairing.
2. Use the camera’s direct **Wi-Fi Function → New Connection → Remote Shooting & View** option if available. On some models Auto Transfer disables this menu. If you want to keep it on, skip the manual test. Never force a connection.
3. In Stillport, open **Settings → Manual import & diagnostics**. Join the camera’s own network or enter the details shown on its screen. Leave **Sync when I open Stillport** off. Never share the Wi-Fi details.
4. With the camera idle, choose **Direct playback • 1 JPEG**. This asks to switch the camera to Playback and imports one unseen JPEG. Approve only prompts for your own camera and phone. If the camera refuses access or requests a replacement pairing, stop.
5. Check **Pictures/Lumix** for a full-size copy. If the test fails, note the stage shown in the app. Report whether Wi-Fi joined, camera access was approved, the gallery opened and a JPEG saved. No card deletion or cloud backup is part of this check.

## Report a result

[Open a camera report](https://github.com/devectorio/stillport/issues/new?template=camera-result.yml). Both success and failure are useful. GitHub issues are public. Share only the model, versions, workflow, result and dimensions. Keep personal photos, logs, addresses, network names, passwords, serial numbers and coordinates private.

## References

- [Panasonic Image App model groups and help](https://av.jpn.support.panasonic.com/support/spn/global/dsc/help/image_app/en/)
- [Panasonic’s Bluetooth Auto Transfer and location guide](https://av.jpn.support.panasonic.com/support/spn/global/dsc/help/image_app/en/camera/shared_1/bluetooth.html?css=style2&no=3)
- [TZ300 advanced operating instructions, page 236](https://www.panasonic.com/content/dam/panasonic/au/en/PDF/Advanced-Operating-Instructions-DC-TZ300GN.pdf#page=236)
- [Stillport’s camera checks](../src/Signals.java) and [transfer handling](../src/Transfer.java)
