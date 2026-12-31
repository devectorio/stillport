<div align="center">

# Stillport

**Full-size Lumix photos on your Android phone while you shoot.**

**[Download the Android APK · 0.42](https://github.com/devectorio/stillport/releases/download/v0.42/Stillport-0.42.apk)** &nbsp; · &nbsp; [Release notes and checksum](https://github.com/devectorio/stillport/releases/tag/v0.42)

[Camera compatibility](docs/CAMERAS.md) &nbsp; · &nbsp; [Pair your camera](#first-shoot) &nbsp; · &nbsp; [Build](#build) &nbsp; · &nbsp; [Field guide](docs/GUIDE.md) &nbsp; · &nbsp; [Privacy](PRIVACY.md)

Android 13+ &nbsp; / &nbsp; Native Java &nbsp; / &nbsp; 0.42 developer preview &nbsp; / &nbsp; [MIT License](LICENSE)

</div>

Pair once. Keep the phone in your pocket. When your Lumix asks to send a photo, Stillport joins its local Wi-Fi and saves the full-size JPEG to **Pictures/Lumix**. A smaller rendition stays pending. There’s no Stillport account, server or subscription.

**Trying it for the first time?** Open the APK on Android 13 or newer. Allow installation from your browser or Files only if needed, then turn that permission back off. Keep Play Protect enabled. If Android reports a signing conflict, stop before uninstalling. Existing pairing and import history are stored locally.

**Which camera?** Start with [Auto Transfer](#first-shoot) on the TZ300 or ZS300. For other Lumix cameras, check the [one-photo manual Wi-Fi test](docs/CAMERAS.md#manual-wi-fi) first.

## Two ways to work with a Lumix

<table>
  <thead><tr><th align="center" width="50%">Panasonic Image App</th><th align="center" width="50%">Stillport</th></tr></thead>
  <tbody>
    <tr>
      <td align="center"><a href="https://play.google.com/store/apps/details?id=com.panasonic.avc.cng.imageapp"><img src="https://play-lh.googleusercontent.com/ymdEdF886108njenQuMUp4g7_aG-4zoLNg_uWk-eMv2lvaVyp9HW5hpZO6VmUyb9TD2C6wqcHiw-uo6z5gDNxQ=w540-h960" height="400" alt="Panasonic Image App home screen from its Google Play listing"></a><br><b>Camera controls</b><br>Choose a camera function from the home screen.</td>
      <td align="center"><a href="docs/images/dashboard.png"><img src="docs/images/dashboard.png" height="400" alt="Stillport dashboard with seven saved JPEGs, GPS status and a check for missing photos"></a><br><b>Transfer status</b><br>See what arrived, which photos have GPS and what to do next.</td>
    </tr>
    <tr>
      <td align="center"><a href="https://play.google.com/store/apps/details?id=com.panasonic.avc.cng.imageapp"><img src="https://play-lh.googleusercontent.com/v4iKzMZ8KmOj7D5JclqPdEbzLATg6pyh-MCkTYe-t_1kZZmkkMUY_7_3QU3mkT9stlZnagjtjDx2Bst7vcKx=w540-h960" height="400" loading="lazy" alt="Panasonic Image App playback grid from its Google Play listing"></a><br><b>Playback</b><br>Browse photos in Image App.</td>
      <td align="center"><a href="docs/images/picker.png"><img src="docs/images/picker.png" height="400" loading="lazy" alt="Stillport photo chooser with resolution, capture time and estimated GPS for each item"></a><br><b>Local photo tools</b><br>Pick a saved JPEG by time, dimensions and GPS status to make an Ultra HDR copy.</td>
    </tr>
  </tbody>
</table>

<sub>Left images are linked from Panasonic Holdings Corporation’s [official Google Play listing](https://play.google.com/store/apps/details?id=com.panasonic.avc.cng.imageapp). They may show a different camera or app version. Right images are Stillport emulator captures with generated photos and simulated location. These examples illustrate different workflows. Panasonic retains the rights to its screenshots.</sub>

## What you can do

| Feature | On your phone |
| --- | --- |
| **Auto Transfer** | Receive JPEGs in the background. Check the number saved across reconnects. Wait for the camera’s send icon to clear before switching it off. |
| **Quick Wi-Fi** | Let Android try a previously verified camera address and channels. A first connection can still take 30 seconds or more. |
| **GPS** | Send a live fix to the camera. Opt into approximate tags for eligible early shots, or review missing tags later. |
| **Full originals** | Check the JPEG structure, expected size and available dimensions before saving. Compare stored bytes before publication. Exact imports are the default. |
| **Catch-up** | Check the send queue while shooting. For a gallery check, choose Playback yourself and leave Auto Transfer on. |
| **Restore by choice** | Photos you remove stay off the phone while the local history matches. Restore selected originals or verify copies before reviewing your card. Stillport never deletes camera files. |
| **Ultra HDR** | Create a separate gain-map JPEG locally on Android 14+. It uses the JPEG’s existing highlights and cannot recover clipped detail. |
| **Google Photos** | Choose the Lumix folder for backup in Google Photos. Check backup there after internet access returns. |

<p align="center">
  <a href="docs/images/fold.png"><img src="docs/images/fold.png" width="525" alt="The unfolded layout puts live transfer status beside the camera link, photo tools and latest save"></a>
  <br><em>Open the foldable to see transfer status and photo tools together.</em>
</p>

## First shoot

1. **Pair once.** Close Image App. Leave Remote Wakeup off. In Stillport tap **Pair camera**. On the TZ300 choose **Setup → Bluetooth → Bluetooth → SET → Pairing**. Match the camera name and approve the prompts. Cancel if asked to replace another pairing.
2. **Enable the link.** Turn on **Auto Transfer** in both places. For capture-time GPS, enable **Location Logging** on the camera and **Send GPS to camera** in Stillport. Approve precise location if using GPS. Tap **Keep camera link on** once.
3. **Set the send size.** Stay in shooting mode. When Wi-Fi connects, open the touchscreen **Fn tab → Fn4 (Wi-Fi) → Change Settings for Sending Images → Size → Original → Set**. Selecting **4:3 L** sets capture size only. If Wi-Fi is idle, a first test shot can start the connection.
4. **Take a shot.** Wait for a solid GPS icon if location matters. Leave the camera on until sending finishes. Check the dimensions under **Pictures / Lumix**. For cloud backup, enable **Google Photos → Collections → On this device → Lumix → Backup**.

<table>
  <tr><th>Pair</th><th>Set Original</th><th>Choose GPS behavior</th><th>Compare HDR</th></tr>
  <tr>
    <td><a href="docs/images/initial.png"><img src="docs/images/initial.png" alt="Three steps to pair a Lumix"></a></td>
    <td><a href="docs/images/original.png"><img src="docs/images/original.png" alt="How to choose Original on a TZ300"></a></td>
    <td><a href="docs/images/gps-options.png"><img src="docs/images/gps-options.png" alt="Live GPS and optional approximate geotag controls"></a></td>
    <td><a href="docs/images/export.png"><img src="docs/images/export.png" alt="Open the HDR copy or original in a gallery"></a></td>
  </tr>
</table>

Read the [field guide](docs/GUIDE.md) for missing shots, manual restore, [memory card review](docs/images/card.png) and HDR limits. Optional early GPS changes metadata on the imported phone file. Turn it off for byte-for-byte originals. [How files and location are handled](PRIVACY.md).

## Compatibility

| Camera | What to try in 0.42 |
| --- | --- |
| **DC-TZ300** | Auto Transfer and GPS. Prior builds saved 4864 × 3648 originals on Android 17. The latest burst fix awaits a hardware check. |
| **DC-ZS300** | Pairing and Auto Transfer enabled. Still awaiting a physical test. |
| **TZ99 / ZS99, TZ95 / ZS80, TZ200 / ZS200, GX9, G9, GH5 and others** | Experimental manual Wi-Fi import only. No Stillport hardware confirmation. |

[Full camera list and test steps](docs/CAMERAS.md) · [Report a camera result](https://github.com/devectorio/stillport/issues/new?template=camera-result.yml) · [Verification and limits](RELEASE.md)

- The camera controls when its network starts and stops. Android may ask to connect. A force-stop or a restricted reboot can require reopening the app. There is no remote wake. Images still on a powered-off camera have to wait.
- Native Auto Transfer currently handles JPEGs. Keep the card until you verify your copies and backups. This is an independent project with no Panasonic or Google affiliation.

## Build

Use JDK 17, Android SDK Platform 36 and Build Tools 36.0.0, Bash, Python 3 and zip. Set `JAVA_HOME` and `ANDROID_HOME` to your local installations. From the repository root run

```sh
export PATH="$JAVA_HOME/bin:$PATH"
bash regression.sh
bash build.sh
```

The build produces `Stillport.apk` for Android 13 and newer. It creates a local development key on first build. Keep it private and reuse it for upgrades. A different signing key cannot update an existing installation. Uninstalling clears pairing and removal history.

[Contribute](CONTRIBUTING.md) · [Run the camera simulator](docs/TESTING.md) · [Protocol observations](NATIVE-TRANSFER-RESEARCH.md)

## License

Stillport’s code and documentation are available under the [MIT License](LICENSE). Keep the copyright and permission notices with copies or substantial portions of the software. Panasonic retains the rights to the Image App screenshots linked above.
