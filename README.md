# Wheel Keys

A small offline Android app for editing the FYT/SYU CAN-button override at `/sdcard/keys/keys.txt`. Designed for a wide head-unit display, with a stacked layout on phones.

## Install and use

Install `dist/WheelKeys.apk` on the head unit, open **Wheel Keys**, and tap **Enable file access**. Enable Android's “Allow access to manage all files” switch and return to the app.

If a live file exists, the app loads it. Otherwise it starts with the user's confirmed preset:

| Incoming input | Button name | Destination action |
|---:|---|---:|
| 2 | Joker | 3 — Skip song |
| 26 | Steering skip | 3 — Skip song |

The preset is a draft until **Save to head unit** is tapped. Existing files are not automatically replaced by a preset. The **Files** menu can load the live file, import a file, export a copy, load the last backup, or select a preset.

To edit a button:

1. Select its slot, or tap **+ Add** and enter its known incoming CAN action ID (0–87).
2. Give it a name.
3. Tap **On press** and search for an action, or use a quick pick.
4. Tap **Save to head unit**. The inspected firmware reads the file on each CAN event, so no reboot is needed.

**All 88** shows every input, including entries with their original mapping. Resetting a slot restores its identity mapping and clears its name. Renaming a slot never changes its input ID. The numbers are CAN dispatcher IDs, not raw CAN packet codes and not Android keycodes.

The app cannot detect physical steering-button presses. It edits the IDs already identified by the user. It does not change the MCU, analog learning, CAN profile, or long-press timing.

## Device-specific behavior

Action **3** is labeled **Skip song** because the user confirmed it works on this head unit, despite the firmware constant calling it Previous. Action **4** is labeled **Next / alternate track** and explains that the user reported no response. Other actions retain descriptive firmware labels; actual behavior depends on media source and vehicle configuration.

Action **-1** means original/identity, not disabled. Action **87** is a camera-view command, not Android's media-next keycode. Unknown actions outside -1 and 0–87 are rejected.

## File handling

- Output is UTF-8, with exactly 88 lines in input-ID order.
- Format: `destination: Optional button name -> Action label`.
- Entry 0 is line 1. The number before the colon is the destination; the position is the input ID.
- Named slots round-trip through comments in the file; no extra metadata entries are added.
- Numeric-only files and firmware-compatible labeled files can be imported.
- Short/long files, malformed entries, and unsupported destinations are rejected before modifying the live file.
- Before updating an existing live file, its exact previous bytes are saved to `keys.txt.bak`.
- Writes use a synchronized temporary file and a same-directory move. Atomic move is requested where supported, with a regular replacement fallback on filesystems that do not support it.
- The app checks that the live file still matches the version it loaded. A concurrent edit blocks saving and asks the user to export the draft and reload.
- Repeatedly saving an unchanged configuration does not overwrite the backup.
- Unsaved drafts survive app restarts. Restoring a backup loads a draft and requires Save to apply it.
- Import/export uses Android's document picker when direct shared-storage access is unavailable. Export produces a copy; choose the exact live path only if you intend to replace it.

Direct file access uses Android's all-files permission on Android 11+, and storage runtime permission on Android 8–10. The app has no Internet permission, analytics, third-party libraries, root commands, or system-key signing requirement.

## Build

The tested build uses installed Android SDK platform 35, build-tools 35.0.0, and JDK 11. It needs no downloaded dependencies:

```sh
bash test.sh
bash build.sh
```

Set `ANDROID_HOME`/`ANDROID_SDK_ROOT`, `JAVA_HOME`, `BUILD_TOOLS_VERSION`, or `ANDROID_PLATFORM` if needed. The script uses `aapt2`, `javac`, `d8`, `zipalign`, and `apksigner`. Output: `dist/WheelKeys.apk`.

Minimum Android: 8.0 (API 26). Target API: 34. The app contains no native code and is architecture-independent.

The first build generates a local signing key under `.signing/`, excluded from source archives. Keep that key to install future updates over this APK. It is a local sideload build, not a Play Store release. The Gradle files also allow opening the source in Android Studio (Gradle 8.9 / JDK 17 for AGP 8.7.3); the included APK is built with `build.sh`.

## Verification

`test.sh` exercises the file parser, all 88 default entries, confirmed presets, name round-trips, Unicode/CRLF, invalid lengths and actions, preservation of backups, concurrent edits, and failed-save integrity. Android emulator checks cover permission grant, live save, action selection, backup contents, and responsive UI. Physical CAN behavior is based on the user's confirmed input/action mappings and cannot be tested by an Android emulator.

Firmware basis: `syu.ms` classes `C2204b0` (positional file parser and dispatcher) and `BinderC1516dh` (LUZ Cayenne/Macan decoder). This is an independent editor, not an official vendor app.
