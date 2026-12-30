# Privacy and file integrity

There is no account, analytics SDK, or Stillport cloud upload. Stillport uses Bluetooth and the paired camera's local network. The legacy camera protocol uses HTTP. Use a private, password-protected direct connection. Android Keystore protects saved Wi-Fi credentials and the paired advertisement identity. The app keeps a local import ledger, local media references and diagnostics. Do not share app storage, logs, bug reports, network captures or signing keys.

The camera can request location while a verified link is active, including when the phone is locked if Android permits. Precise location is optional. At startup the app can check a very recent fix, request one fused fix for up to 12 seconds and receive live GPS. The extra request is canceled after acknowledgment or when GPS stops. There is no idle route tracking. GPS information in a photo can disclose a sensitive place when backed up or shared.

## File behavior

By default, Stillport stages a validated original, compares pending MediaStore bytes with the staged file, then publishes. The ledger checks published size and ownership on retry. Smaller files remain pending. A camera can remove an item from its send queue independently of app confirmation. Keep the card until you verify every original and backup you need.

**Fill early GPS gaps** is a separate opt-in. It keeps the first acceptable phone fix in memory during one Bluetooth connection and clears it on disconnect or when switched off. No track is saved. It only runs on new full-size JPEG imports through that link. It requires a valid EXIF capture time no more than 60 seconds before the fix and no more than 45 seconds before detection. The camera time offset is used if present, otherwise the phone time zone at the fix. A camera clock set incorrectly can give the wrong result. The phone may already have moved. Other photo apps may show a normal map pin even when the tag was estimated.

The option adds a GPS directory marked STILLPORT APPROXIMATE to the phone copy. Its bytes and size change. The card file, compressed pixels, original timestamps and trailing bytes are preserved. No photo is routinely duplicated. Files with an existing GPS directory, unsupported multi-image layouts, insufficient EXIF space, ambiguous local times or failed tag verification keep the original bytes. Already published photos are never edited. If no suitable fix exists by import, the photo remains untagged. Nothing is inferred from the later download location.

Deleting a Google Photos backup, removing an app permission or stopping the link does not remove location already embedded in photos. Review metadata before sharing.

## Selected card files and GPS review

Recover from card uses Android Files with a local-only request. Stillport asks for individual JPEGs and never takes persistent access or writes back through the selected URI. It checks pending identities before saving unchanged files. No card tags are edited. Recovery can work with the radio disconnected. A previously pending file may still be offered by the camera later.

GPS review only reads this installation's published, ledger-matched JPEGs in Pictures/Lumix, at the user's request. Compatible camera make, model, serial when present, time zone offset when present, calendar day and a later camera-tagged photo within 60 seconds are required. An existing approximate copy cannot act as the reference. Two possible references at the same nearest second are rejected. Camera clocks can be wrong. Even matching times cannot prove two images were captured at the same location. Only the person reviewing can confirm that.

Selected copies go to Pictures/Lumix GPS with the suffix _GPS and an EXIF processing method of STILLPORT APPROXIMATE. Original compressed image data, capture time and trailing bytes are retained. The application stores a local copy receipt and size. It does not save a location track or use today's phone location to repair an older photo. No added storage or location permission is required. Other apps may read, share or back up embedded location.

## Phone removals and cleanup review

The local history stores a hash of the camera file identity, a MediaStore reference, completion and removal status, sizes and a SHA-256 fingerprint for verified copies. A fingerprint is computed during normal publication readback. It protects against accidental changes. It cannot prove Google Photos has a backup. A held item is never counted as a currently verified copy or used to issue a false transfer receipt. A reviewed pre-upgrade copy may be compared to the camera's original stream. Review numbers and times are shown locally. Verification does not publish or delete a file.

Restore once is a separate foreground action. It creates new files only for the selected camera entries, each of which must still exist and match the removal history. A new capture, loss of the authenticated session or leaving the review interrupts further review work. A save already committing may complete. Leaving the screen clears the list of verified items.

## Optional camera Wi-Fi hint

If enabled, Android may mark location access when it discloses the requested network's access point address. Stillport only considers the expected name on its requested Wi-Fi link. It remembers the encrypted name, hardware address and up to three recently verified channels locally after verifying the camera session. It never sends the address to a cloud service, scans surrounding networks itself or records the address in diagnostics. Turning off Quick Wi-Fi or forgetting the camera clears the learned record. This needs no new permission. The operating system manages its own connection history and consent separately.


## Preview JPEGs and display copies

Early GPS can update the length field in an eligible two-image MP index while preserving both compressed images, padding and the relative preview pointer. Existing GPS, unknown indices and recognized gain maps still prevent metadata changes.

On Android 14 and later, making a display copy is a separate choice for one photo at a time. The picker uses only this installation’s ledger-matched originals or reviewed GPS copies. Processing happens on the phone. The copy in Pictures/Lumix HDR preserves EXIF and location information. It contains a synthetic gain map derived from the JPEG. This replaces the embedded full-HD preview in the copy. Its SDR base stays at the original resolution. It has its own local export receipt. It does not count toward card verification or trigger automatic cloud backup through Stillport.

The display copy can also retain the camera's standard XMP metadata. The new gain map description shares that packet. Review location and other metadata before sharing a derivative. XML processing is local, with document types and external references rejected.

**View original** and **View HDR copy** grant your chosen viewing app temporary read access to the selected JPEG, including its metadata. The viewer may have its own sharing and backup settings.

## Diagnostics

Quick Wi-Fi records a local timing summary. The older single channel hint can still be used when Quick Wi-Fi is off. Timing diagnostics omit network names, device addresses and GPS values. Turning off Quick Wi-Fi clears its connection record and timing summary. Review information before copying it into a support conversation. Never share raw Android bug reports.
