# Telegid · Телегид

**[Русское руководство](README.md)** · [Download APK 1.3.1](https://github.com/shayena84-byte/telegid-cultraview/raw/refs/heads/publish-v1.3.1/distribution/Telegid-1.3.1-release.apk) · [Compatibility](#compat) · [Install](#install) · [GUIDE shortcut](#guide) · [Build](docs/BUILD.md)

**Read the schedule on another channel without interrupting the one you're watching.** Telegid is a remote-controlled electronic programme guide (EPG) for **Topdevice** televisions with a built-in tuner and **Cultraview** firmware.

Imagine watching a match and wondering which film starts this evening. On our test TV the built-in guide retunes as soon as you pause on another channel. In Telegid you can browse the cast and synopsis, then press **Back** to return to the match. If the film looks good, you can schedule a channel change for its start time.

![Sample guide: channel 7 stays on air while the viewer reads a future listing on another channel.](docs/guide-en.png)

*Illustration with fictional listings and translated labels. The ▶ symbol marks the tuned channel. The coloured row is your selection. The app has a Russian interface.*

> **Check your firmware first.** Telegid requires the vendor library `android.cultraview.tv`. The brand, Android version or an Android TV badge alone cannot establish compatibility.

## First minute with the remote

1. Start **Live TV** and tune a channel using the TV's internal tuner. Note its number.
2. Open **Телегид** from Apps, or press **GUIDE** if you enabled the [optional shortcut](#guide).
3. Use **↑ / ↓** on the left. The schedule on the right follows the highlighted channel. The header still identifies the channel being watched.
4. Press **→** to enter the schedule. Use **↑ / ↓** to read other programmes. The bottom panel shows up to **five lines** of description, including cast and genre when provided by the broadcaster.
5. Press **Back** to keep watching, or **OK** on a channel or live programme to tune immediately.

| Key | Focus | Result |
|---|---|---|
| ↑ / ↓ | Channels | Browse channels without retuning. The list wraps around |
| → / ← | Channels / listings | Enter the schedule if data exists / return to channels |
| ↑ / ↓ | Listings | Browse earlier or later entries within the available schedule |
| OK | Channel or programme on air | Tune the channel and close the guide |
| OK | Future programme | Ask whether to schedule a switch. The live channel stays put |
| OK | Future entry marked «Таймер» | Offer to cancel its timer |
| OK | Finished programme | Show a message. There is no catch-up playback |
| Back | Confirmation dialog | Dismiss without making changes |
| Back | Guide | Close without tuning |

For example, keep channel 7 on air and highlight channel 12. Press **→** to see tonight's shows. **OK in the left column** tunes channel 12 immediately. **OK on a future listing on the right** opens a confirmation. Browsing does not send tune commands. A previously confirmed alarm can still fire while you browse.

## Scheduled channel changes

Highlight a future programme, press **OK**, check the channel, date and time in **«Запланировать включение этой передачи?»** (Schedule this programme?), then select **«Запланировать»** (Schedule). You can close the guide. At the scheduled time Telegid attempts to open Live TV and tune the selected channel. This may turn on the screen or interrupt another input. It does not record video.

- To cancel, return to the same listing marked **«Таймер»** (Timer), press **OK**, then choose **«Отменить таймер»** (Cancel timer).
- One channel per start time. Selecting another channel for the same second prompts you to replace the previous one. Different start times coexist.
- Timers follow the TV clock and the original EPG start time. They do not follow later schedule changes. Check the date, time zone and the original entry when listings change.
- The app attempts to restore future alarms after a normal Android boot, app update or reopening. Force-stopping the app, clearing data, background restrictions or an incorrect TV clock may prevent switching. A TV disconnected from mains power cannot wake for the alarm.

**Hardware results.** With Live TV running and the guide closed, the timer changed channel 129 to 134. In a separate 1.3 standby test Android logged the screen turning on at 11:05:01, the guide's `WakeScreen` opening and Live TV resuming. The log confirming the exact channel after wake was no longer available. Test this on your own firmware before relying on it. [Test procedure](docs/TESTING.md).

<a id="compat"></a>
## Supported televisions

| Device or setup | Evidence |
|---|---|
| **Topdevice TDTV65BS05U_BK**, Android 11, internal cable tuner | Tested. The TV supplied 159 channels. A read-only check retrieved listings from seven different frequencies while the same channel stayed tuned |
| Other Topdevice TVs or devices running Cultraview | Check the shared library, methods, tuner access and GUIDE behaviour individually. These models are unverified |
| Standard Android without `android.cultraview.tv`, stock emulator, phones or most streaming boxes | Android normally rejects installation with `INSTALL_FAILED_MISSING_SHARED_LIBRARY` |
| HDMI cable box, IPTV playlist, on-demand streaming apps | Telegid uses the TV's tuner database. It cannot control an external box or import M3U or XMLTV |

The firmware includes **Cultraview Live TV** (`com.cultraview.livetv`) for live viewing and **Cultraview Settings** (`com.cultraview.setting`) for the stock EPG. Telegid reads the manufacturer's library and returns playback to Live TV. Keep both packages installed.

**Before installing**, use [Android Platform Tools](https://developer.android.com/tools/releases/platform-tools) with an already authorised ADB connection:

```sh
adb shell getprop ro.product.model
adb shell getprop ro.build.version.sdk
adb shell pm list libraries
adb shell pm path com.cultraview.livetv
adb shell pm path com.cultraview.setting
```

Look for API **26 or later** and **`library:android.cultraview.tv`**. A matching library is a first check. Methods, data fields and access rules may differ across firmware. Test manual launch before enabling the shortcut. [Compatibility checklist](docs/COMPATIBILITY.md).

<a id="install"></a>
## Installation and first launch

1. Scan digital channels in Live TV. Check that several have a schedule and that the TV's date, time and time zone are correct.
2. [Download Telegid-1.3.1-release.apk](https://github.com/shayena84-byte/telegid-cultraview/raw/refs/heads/publish-v1.3.1/distribution/Telegid-1.3.1-release.apk), copy it to a USB drive and open it with the TV's file manager. No computer or developer mode is needed for USB installation.
3. If prompted, allow installation only from the trusted file manager you chose. You can revoke this after installation.
4. Open Live TV again, launch **Телегид** from Apps and browse a few channels. The D-pad, OK and Back are sufficient. The GUIDE service is optional.

Alternatively, use ADB from a trusted computer. Verify the intended TV first. For multiple devices put `-s <serial>` after `adb`.

```sh
adb devices
adb install -r Telegid-1.3.1-release.apk
adb shell am start -n local.epg.guide/.Guide
```

> **Moving from a test build?** A different signing key prevents an in-place update. Note your timers first: uninstalling the old guide clears them. If the guide is already working, you can keep your existing installation. The release key is separate from CI test keys.

<details>
<summary>SHA-256 · APK and signing certificate</summary>

```text
APK: 5772b222d379cfdda4f1cdf9c03014599d3d9603f5ca81874ffe89907cd4aa15
RSA 3072: 432bc056bf72e3ed582d5bf84e91b854c29ff019685073137f72a09f029d9e9c
```

</details>

Package `local.epg.guide`, source version **1.3.1** (code **5**). Installation requires no root, platform signing key, bootloader unlock or system partition changes. Updates signed with the same key retain data. If signatures conflict, note your timers before uninstalling. [Verify and build](docs/BUILD.md).

<a id="guide"></a>
## Open Telegid with GUIDE

In Android, go to **Settings → Accessibility → Телегид — GUIDE** and enable the service. Some TVs list it under Device Preferences. First test opening the app normally. Enable the service only for a build you trust.

On the tested firmware, GUIDE launches `com.cultraview.setting.EpgActivity`. The service checks the window package and class, requests Back and opens Telegid only after a confirmed Live TV window event. If no confirmation arrives, launch it normally from Apps. You may see a brief glimpse of the stock guide. Opening that same activity from a menu can trigger the same redirection. The service cannot retrieve window content or request key filtering. [Service configuration](app/src/main/res/xml/shortcut.xml) · [Implementation](app/src/main/java/local/epg/guide/GuideShortcut.java)

To restore the original shortcut, **disable just «Телегид — GUIDE»**. You can still launch Telegid from Apps. To remove the app go to Settings → Apps → Телегид → Uninstall or use `adb uninstall local.epg.guide`. This deletes its timers.

## Troubleshooting

| Symptom | What to try |
|---|---|
| Empty channel list | Select the internal tuner in Live TV, finish a channel scan, then reopen the guide. |
| Some listings missing | Compare the same channel with the stock EPG. The tuner might not have received data for that frequency yet. Only listings supplied by the broadcaster and firmware are available. |
| Incorrect times or “Now” marker | Check the TV clock and time zone, then reopen the guide. |
| GUIDE still opens stock EPG | Verify the service, then test from Apps. A different EPG activity on other firmware can prevent redirection. Disable the service if it loops. |
| Sound but black screen on wake | Press INFO. If the banner appears, switching to HDMI and back to TV restored video on the test device. |
| OK does not tune | Compare tuning the same channel manually in Live TV and in the guide. Include model and firmware in a [report](https://github.com/shayena84-byte/telegid-cultraview/issues/new/choose). |

## Privacy, code and participation

The app has no internet permission. Timer start times and channel identifiers stay in app storage. Local Android logs may include channel numbers and times. Redact logs and network details before posting.

- [Build](docs/BUILD.md) · [Architecture](docs/ARCHITECTURE.md) · [Test plan](docs/TESTING.md) · [Changelog](CHANGELOG.md)
- [Report a device or bug](https://github.com/shayena84-byte/telegid-cultraview/issues/new/choose) · [Contribute](CONTRIBUTING.md) · [Security](SECURITY.md)

Independent community project for Topdevice TVs with Cultraview. This build is not issued or supported by the manufacturer. Firmware, vendor APKs, vendor libraries, signing keys and broadcast data are excluded. [Source usage](NOTICE.md).
