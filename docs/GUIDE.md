# Shooting with Stillport

[Back to the overview](../README.md)

## Keep originals at full size

On a TZ300 with Auto Transfer on, remain on the shooting screen and wait for the Wi-Fi indicator to connect. Open the right-hand **Fn tab → Fn4 (Wi-Fi) → Change Settings for Sending Images → Size → Original** and confirm with **Set**. Capture size and sending size are separate. A custom Fn assignment or firmware may change the shortcut. The same instructions are under **Photo quality → How to set Original on Lumix**.

## Remove, restore and review

Removing a published photo from the phone keeps that known import out of both Auto Transfer and **Check for missing photos**. Trash, moves outside the album and size changes can also cause a hold. Failed or partial transfers stay eligible for normal retry. This is based on the per-installation history of names, dates and original sizes. Clearing app data, reinstalling or a changed camera identity for the file can lose the match. Another app, such as Google Photos, can still show a cloud copy. No permission to edit or delete other apps' files is requested.

1. Connect through Auto Transfer, finish shooting, press **Playback** and leave the camera on. Open **Memory card → Review card**. Keep Stillport visible. If the camera has not opened its Wi-Fi session, the screen waits up to 90 seconds for a native request. A card review never forces the camera into Playback.
2. **Restore removed photos** lists individual JPEGs by camera number and capture time. Choose the photos, tap **Restore selected** with the count and confirm **Restore once**. This downloads a fresh original, leaves Trash untouched and applies no inferred GPS. Google Photos can back up the resulting new copy.
3. **Review for cleanup** lets you choose up to ten at a time. **Verify** checks the local file, size, dimensions, JPEG structure and fingerprint. For a pre-upgrade file with no fingerprint, Stillport may need a fresh full read from the camera. Unknowns are omitted. Older modified files, including files with an added GPS tag, may not be verifiable. A verified phone copy may have approximate GPS if that option was active during its original save.
4. The result is a review list at the time of the check. It says nothing about cloud backup. Keep the card if you need a second copy. Stillport has no camera deletion command. To remove a file yourself, match the number and time in Playback. Only select matching single JPEGs in **Delete Multi**. Skip groups, RAW pairs and anything uncertain. Never use **Delete All**. A camera can group files in ways it does not expose in its listing. See the [TZ300 manual, page 160](https://www.panasonic.com/content/dam/panasonic/au/en/PDF/Advanced-Operating-Instructions-DC-TZ300GN.pdf#page=160).

## Catch up after a disconnect

Leave Auto Transfer enabled. While shooting, **Check for missing photos** looks in the camera’s send queue. To check the gallery when you finish, choose **Playback** on the camera, wait for the card to become idle and tap **Check for missing photos**. Stillport can queue the request for up to five minutes if disconnected. It needs a camera session to finish. A new capture interrupts the check. A camera may decline gallery access.

If you see **Retry camera Wi-Fi**, leave the camera on and tap once. Approve the matching camera if Android asks. If the camera pauses sending, let it finish or resume on its next request. A phone disconnect does not prove that the camera has finished. Watch its send icon before switching off. Keep your card until you can account for each shot.

## Quick Wi-Fi

**Quick Wi-Fi** is optional. It uses the paired access point’s address after two matching, verified connections. Android 14 or newer can also use up to three recent camera channels. Turning the option off clears that learned record and its timing history. The first join can take 30 seconds or longer. Android may still ask for approval. A timer in the Quick Wi-Fi sheet shows the latest verified activation-to-network interval. It excludes Bluetooth discovery, downloads and backup.

## GPS at capture

Set the camera date, time and time zone. Enable **Location Logging** on the camera, then **Send GPS to camera** in Stillport. Choose precise location on the phone. Wait for the solid GPS icon before taking a photo. Check the saved JPEG for embedded location. A map pin in a gallery can be an estimate.

## Early GPS

Early GPS is off by default and is preserved on upgrade. If enabled, it can add an approximate GPS tag to an untagged phone copy using the first good fix up to 60 seconds after capture in the same Bluetooth session. It never rewrites a photo already published. Choose GPS → Turn off early GPS for byte-for-byte imports. See [privacy and file integrity](../PRIVACY.md).

A Lumix JPEG can include a second image used as an embedded preview. Starting with 0.39, the app accepts the validated primary plus Full HD preview layout for early GPS and manual GPS review. It checks the two image ranges before writing. If the checks fail, it keeps the unmodified original. Only future eligible imports receive automatic early GPS. Old files require explicit review.

## Review missing GPS

After importing a burst, tap GPS → Review missing GPS. Stillport looks in its own verified originals for a camera-tagged reference 1–60 seconds after an untagged shot. Select only photos taken together in the same place. Confirm to create full-resolution copies with an approximate GPS tag in Pictures/Lumix GPS. The originals are untouched. This folder has its own backup setting. Missing photos on the card need importing first. No phone location history is collected.

## Choosing a capture format

The [TZ300 manual on page 243](https://www.panasonic.com/content/dam/panasonic/au/en/PDF/Advanced-Operating-Instructions-DC-TZ300GN.pdf#page=243) lists JPG, RAW+JPG and RAW sending settings. Page 174 documents that choosing a RAW quality setting disables the camera's three-exposure HDR mode. Page 164 describes the full 3:2 RAW sensor frame even when shooting a cropped JPEG. Selecting Original under Size and JPG under File Format preserves the tested camera workflow. Native Auto Transfer in this build accepts full CAM_ORG JPEGs. RAW development from an RW2 file would require a separate, tested receiver and rendering pipeline.

## Making a display copy

The [TZ300 manual on page 174](https://www.panasonic.com/content/dam/panasonic/au/en/PDF/Advanced-Operating-Instructions-DC-TZ300GN.pdf#page=174) describes combining multiple exposures into one JPEG. The camera can do this without supplying a display gain map.

On Android 14+, choose **Ultra HDR → Choose photo**. Tap one locally saved image and confirm **Save HDR copy**. This is an optional display enhancement, never an automatic import step. Stillport adds a gain map of up to one stop to highlights. It cannot reconstruct clipped highlights or lost exposures. The result uses extra storage in **Pictures/Lumix HDR** and retains EXIF, including any location. Choose that folder separately in Google Photos if desired. Look at the copy in an HDR-capable gallery. Some apps, displays or power modes show only the standard base image.

On supported JPEGs, the copy retains the full-resolution compressed base image and replaces the large embedded camera preview with a gain map. The original stays in place. Existing Ultra HDR, conflicting XMP, unsupported layouts or very dark images may be skipped. Android must recognize the new gain map before publication. See the [Android Ultra HDR specification](https://developer.android.com/media/platform/hdr-image-format).

After export, tap **View original** and **View HDR copy** in turn. Use the same gallery and brightness. Making another copy from the same unchanged source reuses the verified export. A camera HDR setting can combine exposures into a regular JPEG, which many phone galleries will display as SDR.

## Keep the link available

Stillport uses Android’s connected-device foreground service with a quiet **Camera link** channel and a separate category for transfers. Stop listening from **Settings → Turn off camera link**. Android may need the app opened again after a force-stop, permission change or restricted restart. Optional background location can allow GPS to resume after some restarts. No change to global battery settings is needed.

## Google Photos

Open **Collections → On this device → Lumix** and enable backup. Choose **Lumix GPS** and **Lumix HDR** separately if you want copies uploaded too. Wait for regular internet access to return and check **Backed up** on each important photo. A local verification or a camera receipt does not confirm cloud backup.
