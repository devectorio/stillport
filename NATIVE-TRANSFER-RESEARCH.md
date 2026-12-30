# Auto Transfer and Playback

These are chronological development notes. Start with [0.42](RELEASE.md) for the current behavior. Earlier entries describe experiments that may have changed or been retired.

Panasonic DC-TZ300 advanced manual pp. 236–237, 242
https://www.panasonic.com/content/dam/panasonic/au/en/PDF/Advanced-Operating-Instructions-DC-TZ300GN.pdf#page=236

The native option works during recording with shooting priority in Panasonic’s app. This preview targets Bluetooth Auto Transfer. Send Images While Recording is a separate menu. No remote wake is implemented. Keep the camera on through delivery.

## Interoperability evidence and assumptions

Installed Panasonic Image App Android 1.10.31, static inspection of public package only. These are independent protocol notes, no reference code or assets included. TZ300 discovery previously showed the relevant characteristics. The following values still need validation on TZ300 firmware.

* After owner pairing and normal identity, camera name and readiness checks, a camera request on e182ec43 with first byte 01 selects Auto Transfer. Respond via 0d6f1880 01 then e182ec40 01. On e182ec41 success 00, join immediately. In the physical 0.27 test the camera requested Auto Transfer and the phone later saw the matching Wi-Fi network without a BLE reply. After 1.5 seconds of silence, 0.28 starts one bounded Android request for the paired network, retaining authentication. An explicit negative response cancels this request. No additional activation writes. No unsolicited purpose 03 or Playback request in this mode. This implementation reuses the approved local Wi-Fi route and Stillport authorization. The reference can also read the AP address on e1392720. Compatibility of the existing direct route and authorization during transfer remains open.
* On getinfo capability, select first media dir and last format dir under autouploaddirinfo/autouploaddirlist. Use its object_id. Never substitute gallery root. Trigger from 48669da0 01/02, including before network readiness. Stop conservatively on 03 or request withdrawal 02 on e182ec43, Bluetooth or Wi-Fi loss. Different firmware event ordering may require reconnecting.
* get_content_info with value set to that ID returns total_content_number. BrowseDirectChildren batches up to 50 on the dedicated ID. Restrict to same-camera CAM_ORG JPEG with positive size. This deliberately excludes resize, RAW and marked-file modes. No camera quality settings are written.
* The reference success message is notify type transfer, value ok, value2 directory ID. It can change camera sent status. Stillport compares two queue snapshots and verifies visible published MediaStore rows before sending success. A new signal supersedes in-progress work. A camera-side queue change between the final check and response cannot be ruled out. No card deletion command. On uncertain delivery, check card originals and use Playback recovery. No cloud confirmation is implied.
* No idle count polling. Keep camera Wi-Fi only for an active shooting session. Release the CPU lock while waiting for each event. Camera Wi-Fi costs energy and can delay cloud backup. Existing GPS consent and freshness requirements apply. Earlier builds did not add post-capture tags. See the 0.33 exception below.

## Physical 0.28 observation and 0.29 change

A real TZ300 connected twice, acknowledged GPS, supplied the directory in recording mode and sent a photo event. The transfer count check failed with HTTP 200. The previous diagnostic did not discriminate between status and numeric count failures. Version 0.29 records only an allowlisted status, numeric totals and stage. A zero, absent or unsupported count now permits reading only the advertised Auto Transfer directory. Two matching nonempty snapshots with full-size published JPEGs are required before confirmation. Conflicting positive totals block confirmation. Busy, unknown and authorization errors stop the current read. After bounded read retries, the receiver can wait for a new camera event on the same session with the CPU lock released. No background listing loop. No guarantee of backfill for earlier shots outside the camera queue.

## 0.32 • full-size request and delayed Wi-Fi

Physical test of 0.31 in rec mode saw camera event 48669da0, one listed CAM_ORG JPEG (5,506,560 bytes), a chunked 2,673,154-byte JPEG with a complete primary scan, frame 3456 × 2592 and 441 trailing bytes, and an empty queue on repeat listing. The notification and file transport worked. The app did not publish the smaller file. A second event also failed the length check. No inference about the camera’s saved configuration or the on-card dimensions.

Static interoperability inspection of the installed Image App 1.10.31: JPEG download helpers set X-CONVERT to MediumSize or SmallSize for reductions, and omit that header for default downloads. No explicit Original header value was established. The Auto Transfer service takes camera-supplied original resource URLs. The raw_img_send capability setting also seen in Image App relates to RAW, and no evidence establishes it as a JPEG size selector. No new camera setting or GATT write was added. Panasonic manual pp. 236 and 243 document camera-side Size → Original, but the user reports no setup screen with Stillport.

Stillport already omitted X-CONVERT. This version adds HTTP no-cache, no-transform for media requests (advisory, RFC 9111 §5.2.1.6). If a smaller framed JPEG arrives, retain the exact authorized CAM_ORG URL in memory briefly for one retry even if the queue clears. Do not invent paths or request a thumbnail. Require the advertised byte count even if a smaller HTTP Content-Length was returned. A drained queue receives no directory acknowledgment. Track unresolved originals using the existing ledger digest only. A subsequent connection already in idle Playback can use a verified, mode-preserving card pass. No polling or remote wake. A late successful camera Wi-Fi reply within five minutes of the original request permits one more Android join on the same verified link, without repeating the camera activation command. Does not override explicit negative camera replies or pairing/OS consent.

Hardware unknowns: the URL may no longer exist or may still return a reduced image. A session can end before retry. The camera might not start another Wi-Fi session when moved to Playback. No full-size auto-transfer success claimed.

## 0.33 • two Wi-Fi sessions

On a physical TZ300, the native send request (purpose 01) in 0.32 returned a 3456 × 2592 JPEG twice while advertising a much larger CAM_ORG resource. The same connection type in idle Playback also delivered reduced images from the card root. A retry of that exact resource is insufficient.

In 0.33 a bounded check on existing Wi-Fi looks for Playback after a short JPEG. A subsequent session can also check a pending original. Two idle checks can release the Auto Transfer connection and request a separate authorized gallery session (purpose 03) once per Bluetooth link. An explicit check while on the verified link can request gallery Wi-Fi even if no live connection was established. The gallery path checks mode and card activity again before its existing Playback initialization, rechecks at the command boundary and cancels recovery on a new shot signal during the active gallery transfer. State checks are not atomic with camera operation. No automatic camera setting edits. Native transfer delivery is never acknowledged for a failed original. Separate gallery retrieval does not issue a native transfer receipt.

Purpose 03 worked in earlier direct sessions. Simulations cannot establish whether the TZ300 accepts it with Auto Transfer enabled. Do not claim the camera honors a full-size request in that combination. The optional first-fix GPS import behavior is described in PRIVACY.md.

## 0.34 • Auto Transfer stays on

Physical 0.33 observations on a TZ300 with Auto Transfer enabled showed two unsuccessful gallery-purpose requests with response 02. The code has no documented meaning here beyond a non-success response. Stillport no longer tears down the native connection to request that second purpose. It never writes a camera send-size setting. Only an idle, authorized camera in Playback can undergo a whole-card check on that same live connection. A new notification takes priority. The separate older direct path remains available outside Auto Transfer.

Panasonic documents Size / Copy from Camera in Image App playback settings. Its TZ300 manual lists 3456 × 2592 as medium at 4:3 on p. 163, describes Auto Transfer on pp. 236–237 and lists send sizes on p. 243. This does not establish a remote JPEG size command. The original size of any real photo must be verified against the card. A large file length alone does not determine dimensions.

The first attempt uses the authorized CAM_ORG URL. A short, structurally complete JPEG, explicit conversion, or resolution mismatch keeps the file unpublished. For an eligible retry, the client requests the advertised representation from byte zero to the final byte on the same wireless connection. RFC 9110 permits a range even without a prior Accept-Ranges response. Explicitly unsupported byte seeking is respected. An HTTP 206 requires an exact Content-Range, total and complete body. If the server ignores Range, a 200 still has to satisfy the original byte length and validation. A complete 206 learned on one connection can be reused for the next shot during that connection. No ranges are combined. HTTP ranges do not guarantee selection of a particular rendition.

In an idle card check, up to four per-item BrowseMetadata lookups can refresh a resource after a failed full-size read. Only a camera-issued item ID is used. A changed URL is eligible only with matching item ID, file name, date and length on the authorized origin. A mixed queue can save later good photos while withholding the directory-wide receipt until all originals are verified. There is no conversion or release of camera files through this fallback.

Evidence from automated tests concerns generated JPEGs, synthetic Android radio boundaries and a real localhost HTTP client/server exchange. The TZ300 has not been shown to return an unconverted 206 or a different metadata URL. No claim of successful hardware recovery, unattended Wi-Fi latency or Google Photos backup follows from those tests.

- https://av.jpn.support.panasonic.com/support/spn/global/dsc/help/image_app/en/camera/DC-TZ99/menu.html?no=0
- https://www.rfc-editor.org/rfc/rfc9110.html#section-14
- https://www.rfc-editor.org/rfc/rfc9110.html#section-15.3.7
- https://www.panasonic.com/content/dam/panasonic/au/en/PDF/Advanced-Operating-Instructions-DC-TZ300GN.pdf#page=243

## Further references
- https://github.com/abichinger/pylumix/blob/main/src/pylumix/core.py
- https://github.com/gphoto/libgphoto2/blob/master/camlibs/lumix/lumix.c
- https://www.panasonic.com/content/dam/panasonic/au/en/PDF/Advanced-Operating-Instructions-DC-TZ300GN.pdf
- https://developer.android.com/develop/connectivity/wifi/wifi-bootstrap
- https://developer.android.com/privacy-and-security/local-network-permission
- https://github.com/sapoepsilon/lumix-remote/blob/main/docs/protocol-research.md
- https://developer.android.com/develop/background-work/services/fgs/service-types
- https://developer.android.com/reference/android/companion/CompanionDeviceManager
- https://developer.android.com/develop/connectivity/bluetooth/companion-device-pairing
- https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
- https://github.com/totoantibes/LumixCameraAscomDriver/commit/167635b880ebd06dd81778dfcede4883aab21ba7
- https://github.com/totoantibes/LumixCameraAscomDriver/blob/6412ad94f3548854039d03329820ae971ffafe9a/LumixCamera/Driver.vb#L1520-L1654
- https://upnp.org/specs/av/UPnP-av-ContentDirectory-v1-Service.pdf
- https://github.com/sapoepsilon/lumix-remote/blob/main/docs/lumix-sync-wifi-flow.md
- https://exiftool.org/TagNames/MPF.html
- https://developer.android.com/reference/android/location/LocationManager
- https://developer.android.com/reference/android/location/LocationRequest.Builder

## 0.34 physical result and 0.35 recovery

A real TZ300 requested Auto Transfer. Android joined, HTTP authorization succeeded, and a CAM_ORG resource advertised 5,933,056 bytes. The first HTTP 200 sent 2,934,274 bytes at 3456 × 2592. A single whole-range request got HTTP 416. Two further queued photos also produced reduced JPEGs and HTTP 416. After a subsequent camera request, the camera was idle in Playback. The card check found 116 items, including 115 JPEGs. It verified 108 previously saved and left all seven missing originals pending. BrowseMetadata returned HTTP 500 on the attempted item. No GPS result for these unsaved images was established. The previous six-photo status on the dashboard was from an earlier import.

Version 0.35 keeps the camera's native purpose 01. After a short response with pending originals, a card check can now use the earlier gallery initialization on the existing authorized connection. This is a hypothesis to test using the same playmode operation previously successful on a separate direct connection. It is not a JPEG size setting. It requires two idle Playback observations, then a fresh check at the command boundary, model and SD guards, no newer event and a post-check. The operation is attempted at most once on that connection. Neither the application nor this operation can guarantee the camera will deliver an unconverted image. No mode request in recording mode, second Bluetooth purpose, firmware setting, new GATT operation or remote wake is involved.

A 416 disables additional range requests on the current HTTP session. Later normal requests still have to pass the same full-size and decoding checks. Interrupted card listings yield to the incoming transfer. Up to three read-only Playback checks can run on an active camera network after a failed transfer, with no idle polling. A manual check tap after an Android association timeout may consume the existing one-time retry on the same verified Bluetooth request. Withdrawal, a negative camera reply, disconnection, an earlier retry or expiry stops this option.

Panasonic's camera manual describes the Auto Transfer send settings screen on p. 236 and Size → Original under DISP. on p. 243. It may not appear on a resumed connection. The Image App copy option does not prove that its camera-initiated Auto Transfer uses the same setting. No authenticated JPEG send-size write has been established. The camera may need a one-time send configuration for full-size delivery.

### Optional card recovery

The manual on pp. 253–256 documents mass storage and PXXX0001.JPG or _XXX0001.JPG names. Published Lumix DIDL examples use DO followed by folder and image digits for CAM_ORG. The Android file picker supplies individual files selected by the owner. A compatible DCF number, camera make and model, exact original length and EXIF local capture time must reconstruct exactly one existing pending import identity. No filename alone suffices. A different camera date format or provider-renamed file can leave a real original unmatched. The test uses generated JPEGs and Android Files. Physical card reader compatibility and the exact date representation on the target camera remain to be verified. Standard JPEG validation, decode, byte-for-byte readback, and publication are retained. No sent-status update is issued on this path.

- https://www.panasonic.com/content/dam/panasonic/au/en/PDF/Advanced-Operating-Instructions-DC-TZ300GN.pdf#page=256
- https://meyer-laurent.com/pulling-photos-videos-panasonic-gx80-wifi
- https://developer.android.com/training/data-storage/shared/documents-files

## 0.36 · Auto Transfer and size

Image App 1.10.31 static interoperability check. The Playback copy preference has an original selection. Its JPEG download path omits X-CONVERT for that choice and uses MediumSize and SmallSize for the smaller choices. The separate Auto Transfer service takes the original resource URL returned by the camera and passes it to the default copy path without consulting that Playback preference. Its default media GET uses the generic Apache-HttpClient token. It reads X-FILE_SIZE from the response. No separate JPEG size override was found in this path. This observation does not establish what a particular camera firmware will deliver. No proprietary code, package or resource is included.

The Auto Transfer queue and its card pass now use a plain GET with this generic HTTP client token on the approved original URL. Registration still uses Stillport’s own name and identity. The explicit no-transform directive is omitted for this initial request. The identity encoding and existing network, origin, redirect, size, framing, decode and publication guards remain. Direct gallery downloads are unchanged. A bounded positive numeric X-FILE_SIZE is diagnostic only. It cannot replace the expected card byte count. A complete shorter JPEG whose actual length matches that shorter response header stays pending without an unnecessary range attempt. Never mark that delivery as complete.

0.35 physically saw an unrecognized reply to the guarded gallery initialization in idle Playback. A later passive card read worked. 0.36 can perform that read on the same registered link after another pair of idle observations and a current-event check. It issues no second mode command. Explicit rejection, loss of authorization, shooting, SD access, withdrawal or a new event stops that attempt. No change to camera settings, remote wake, BLE pairing or GPS.

The TZ300 manual pp. 221–222 and 243 describe another way into the size menu during an active Wi-Fi connection. Fn4 in shooting or Fn1 in Playback are the default Wi-Fi shortcuts. The operator can look for Change Settings for Sending Images. The camera may hide that option during Auto Transfer. Page 236 describes the first setup screen separately. No request header is known to force the firmware to override a smaller camera send size.

- https://www.panasonic.com/content/dam/panasonic/au/en/PDF/Advanced-Operating-Instructions-DC-TZ300GN.pdf#page=222
- https://www.panasonic.com/content/dam/panasonic/au/en/PDF/Advanced-Operating-Instructions-DC-TZ300GN.pdf#page=243

## 0.37 · Checking what Auto Transfer offers

On a TZ300 with Auto Transfer enabled, 0.36 listed 115 JPEGs. Of those, 108 were already verified and seven remained pending across three checks. Two sample responses returned HTTP 200 and complete 3456 × 2592 frames. The response X-FILE_SIZE and the received count matched each other. The camera supplied 2,673,154 of an advertised 5,506,560 bytes for one image, and 3,416,578 of 7,137,792 for another. No received smaller file was published. The full-size dimensions of these particular originals are unconfirmed.

Panasonic’s TZ300 manual pp. 236–237, 243–244 describes Size → Original at the initial send settings screen (DISP.). It separates size from file format. It also says that Wi-Fi Function and Send Image (Smartphone) are unavailable with Auto Transfer enabled. Fn1 did not expose this setup on the observed session. There is no dependable Fn shortcut here.

In the Android Image App 1.10.31 reference, both automatic connection paths request transfer of RAW files (setsetting, raw_img_send, enable) before retrieving capability. A presence check uses getstate with type keep_alive at roughly one-second intervals. The camera can withdraw the connection. A separate Playback copy preference can influence the JPEG resize request for manual saves. There is still no verified JPEG-size override on the Auto Transfer path. RAW transfer and original JPEG size are different concerns. S5 research describes the same RAW setting and menu endpoints on a different model. No application code or assets from Panasonic or the research project are distributed here.

The Stillport check requires the paired native session and recognized TZ300/ZS300 family, with the camera already in idle Playback. It reads capability evidence from that connection and retrieves allmenu and curmenu. Size candidates are hints, filtered for send-related identifiers. Current enabled values are matched against fixed words. Only bounded counts and allowlisted terms are retained. Arbitrary menu items, URLs, device labels and raw responses are excluded. No command is taken from a menu. A brief keep-alive is bounded by 45 seconds for a foreground inspection. Closing the check, leaving the app, camera withdrawal or a new shot cancels that opportunity.

The experiment adds safeguards before using the reference request. There must be pending originals and an explicit raw_send_enable entry in the camera’s camspeclist. A separate Allow once tap is required on the live session. There is no saved permission to repeat the command. It can change a camera preference, which might persist. No automatic undo is attempted because the prior setting is unknown. After fresh idle checks, Stillport issues one application request to cam.cgi?mode=setsetting&type=raw_img_send&value=enable. Only an OK response permits a fresh capability check. The same model and transfer directory are required. The trial requests only pending JPEG originals on the same session and stops on the first invalid response. No alternate Wi-Fi purpose, mode change, RAW import, file deletion or delivery receipt is part of the experiment. Exact size, identity, format, decode and publication checks still apply. The setup acknowledgment by itself never counts as a saved original.

References

- https://www.panasonic.com/content/dam/panasonic/au/en/PDF/Advanced-Operating-Instructions-DC-TZ300GN.pdf#page=236
- https://www.panasonic.com/content/dam/panasonic/au/en/PDF/Advanced-Operating-Instructions-DC-TZ300GN.pdf#page=243
- https://github.com/sapoepsilon/lumix-remote/blob/main/docs/lumix-sync-wifi-flow.md

## 0.38 · Verified TZ300 send size and review

The 0.37 pairing and JPEG path were sufficient. On the tested TZ300, open the touchscreen Fn tab while in shooting mode and connected by Wi-Fi. Fn4 (Wi-Fi) opens Change Settings for Sending Images. Choose Size → Original and Set. This control is independent of capture size. It enabled a native original and full gallery recovery on the same link. Persistence on different firmware and across power cycles is unverified. The earlier experimental RAW change did not establish a JPEG size control. That code now lives only in a JVM fixture.

Phone removals preserve import history. New full-size phone copies get SHA-256 fingerprints during existing readback. Review uses a fresh idle card snapshot, never a cached URL. On the first review of an older import, a digest of the complete original stream can establish an exact-byte match. Review issues no delivery receipts, writes no camera settings and contains no delete operation. Android handles all network approval. The optional Wi-Fi hint is experimental.


## 0.39 · Camera-driven reconnects, preview JPEGs and HDR

A TZ300 supplied repeated Auto Transfer requests while the queue was empty. The saved trace showed the camera withdrawing Wi-Fi and requesting it again without losing Bluetooth. An empty-queue delay of 31.435 seconds preceded the connection that delivered another original. That photo’s queue signal reached the app only once the Wi-Fi connection was available. The additional request allowance is limited to recent activity. It does not override camera teardown, recording priority, AP authorization or Android consent.

On an authorized phone-side format check, two JPEGs had an MP index with a 0x030000 primary image and a 0x010002 large preview. The first had a 1440 × 1080 preview, with the EXIF APP1 preceding the MP index. The 0.38 writer rejected all MPF images. The 0.39 writer validates the types and ranges, and both JPEG codestreams, before allowing the supported layout. It adds only metadata. The primary length changes. The offset to the preview remains relative to the MP index, which moves by the same amount as the preview. Other layouts are not presumed compatible.

The [MPF type reference](https://exiftool.sourceforge.net/TagNames/MPF.html) distinguishes the preview from gain maps. [Panasonic metadata](https://exiftool.sourceforge.net/TagNames/Panasonic.html) can report HDR and MergedImages. The camera’s exposure merge and Android’s HDR gain map are independent. Optional display copies use a highlight curve generated from a reduced sample, the unmodified full-resolution base scan and [Android gain-map metadata](https://developer.android.com/media/platform/hdr-image-format). The camera’s raw exposures cannot be recovered. [Android’s display guide](https://developer.android.com/media/grow/ultra-hdr/display) documents the gain map check.

## 0.41 · Quick Wi-Fi

### What the field timings show

With 0.39 the protected native Auto Transfer path began Wi-Fi 5 ms after Bluetooth readiness. The app requested an Android network around 1.62 seconds later. The positive camera notification arrived after 31.135 s, only 145 ms before Android delivered the network. Waiting for that notification before making any request would be risky. The camera may be acknowledging an association already under way. There was no evidence that the 30-second gallery shooting window, GPS, listing or downloading caused this delay. The camera and Android portions of the wait overlap.

The [reference Android Wi-Fi network factory](https://android.googlesource.com/platform/packages/modules/Wifi/+/refs/heads/main/service/java/com/android/server/wifi/WifiNetworkFactory.java) uses cached results up to 30 seconds old and schedules additional searches at 10-second intervals. The initial scan can use preferred channels. The reference implementation clears them before subsequent scans. Samsung can differ. These facts support testing whether the first search sometimes misses the starting access point. They cannot identify the first instant that this specific camera was broadcasting.

### Connection policy

- The camera still has to request transfer. The paired identity, camera permission, named local-only network and camera HTTP checks all remain required. No added Bluetooth writes, phone Wi-Fi scans, network suggestions, background timers or CPU locks.
- When Quick Wi-Fi has a verified camera record and the previous first connection was slow, try 3.5 s after the successful start write instead of 1.5 s. This can cost two seconds if the camera was already available. On successful trials under 10 seconds the later timing is retained. A failed or slow trial returns to standard timing. A positive reply or a queued photo goes through immediately. The older handoff time provides the initial slow-start signal on upgrade. No GPS wait.
- A camera-requested reconnect inside 25 seconds of a verified join on the same Bluetooth link skips the 1.5-second delay. A silent, address-specific attempt in this window gets a single ordinary fallback after six seconds, with an extra 1.5-second grace period for a camera response already in flight. Other address-specific attempts retain 12 seconds. No retry after a refusal. The total deadline remains bounded. A fresh camera request or user action is separate.
- [Panasonic's published frequencies](https://www.panasonic.com/uk/consumer/cameras-camcorders/lumix-digital-cameras/superzoom-cameras/dc-tz300.html) span 2412–2462 MHz. [Android 14+ preferred channel API](https://developer.android.com/reference/android/net/wifi/WifiNetworkSpecifier.Builder#setPreferredChannelsFrequenciesMhz(int%5B%5D)) limits the number of channels per device. A verified camera can contribute up to three recent distinct frequencies. A camera address change restarts address confirmation and clears the frequency history. With no observations the app uses the one-shot previous hint if compatible, otherwise the full set of 11 only when allowed, otherwise the default Android search. The fallback always requests the saved name without a frequency or address hint.
- Settings → Quick Wi-Fi shows the last verified activation-to-network interval. Diagnostics report the duration until Android supplied the network, elapsed time to the verified directory, number of requests and hint count. It does not expose SSIDs, Wi-Fi addresses or GPS coordinates.

## 0.42 · Moving queues and Wi-Fi readiness

### Hardware observations on 0.41

One initial request took 33.337 s from camera activation to Android availability. Android accounted for 29.684 s of that interval. A prior 0.39 run measured 31.280 s total with 29.634 s in Android. The longer app delay did not reduce the measured Android portion of these two sessions. The faster of the following automatic joins took 3.849 s. Another request ended with onUnavailable at 4.705 s. This callback does not identify the cause. An explicit retry joined in 3.935 s.

The first two sessions published three files each, followed by an original-selection failure with an HTTP 200 response and a camera stop. The retry saved a seventh. These observations are compatible with a camera advancing its single-file send directory on GET. Directory identities were not recorded, so the cause remains a hypothesis.

### Receiver policy

Both first and recent requests now allow 1.5 s for the camera to become ready. A positive response or new-file signal cuts the wait short. The 0.41 delayed timing preference is retired. Recent targeted requests still get the bounded six-second fallback when silent. An Android refusal ends that attempt. User-initiated retry and fresh camera requests are separate opportunities. No timer keeps an idle camera network open.

A single file can advance to one different entry only when the app wrote the previous item and its published record can be reopened. A repeated identity, contradictory count, removal hold, changed event, missing publication or partial download prevents a success receipt. A directory that becomes empty is reported locally. Only a stable, nonempty, verified directory is acknowledged. Work yields every 12 advances and stops at 10,000 distinct identities. No filename, coordinate or network address is needed in the report.

The [test matrix](RELEASE.md) separates hardware observations from simulated cases.
