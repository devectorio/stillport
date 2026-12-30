# Contributing to Stillport

Start with the [build](README.md#build) and [hardware-free checks](docs/TESTING.md). A clean checkout uses the Android SDK directly. The simulator has a separate package ID and its own development key. Use a disposable emulator with generated photos. Keep your personal phone out of fixture runs.

## Small changes are easier to verify

- Name the user-visible problem. Include a minimal synthetic case that fails before the change.
- Separate what you observed on a camera from what you modeled. For a new model, include only the model, firmware version if available, Android version, camera mode and outcome.
- Keep pairing explicit. Never replace an owner registration automatically, wake a switched-off camera or move it into Playback during a shot.
- Keep credential handling, GPS, publication and receipts conservative. Preserve full originals, user removal choices and the ability to retry partial transfers. Avoid idle polling.
- Exercise the affected screen on a narrow phone and a wide display, including large text. Check the notification and the recovery action with the screen locked.
- Run `bash regression.sh`, build `Stillport.apk`, and report which checks ran and which hardware was unavailable.

## Privacy and provenance

Use synthetic test files. Exclude real photographs, EXIF dumps, credentials, camera identities, addresses, coordinates, raw logs, packet captures and signing material. Neither the APK nor the simulator key belongs in a source change.

Cite public protocol references and distinguish documented behavior from observations. Submit only code and assets you have the right to share. Do not contribute proprietary software, decompiled source or camera vendor artwork. The comparison in the README links to the publisher’s listing.

For a security or privacy report use a private channel with the maintainers. Never post credentials or a private capture in a public issue.
