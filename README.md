# FYT Wheel Keys

An offline Android app for remapping steering-wheel buttons through the native FYT/SYU configuration file at `/sdcard/keys/keys.txt`.

Designed for wide Android head-unit displays, with a stacked layout for phones. On compatible firmware, it requires **no ADB debugging, root access, or background intent interception**.

## Why I built this

I started this project because I wanted to reassign the steering-wheel buttons on the FYT 7870 dual-screen head unit in my Porsche Panamera.

Initially, I used FytHWOneKey to intercept the intents sent by the system and redirect them to different actions. In my setup, needing to enable ADB just to skip songs was inconvenient, and the behavior was sometimes unreliable—particularly after restarting the head unit.

By reverse-engineering my unit’s firmware, I discovered a native alternative: the firmware supports a `keys.txt` file at a specific location and in a specific format. Wheel Keys provides a straightforward interface for editing that file.

Instead of intercepting button presses, the app lets the firmware handle the remapping itself. The inspected firmware reads the file on each CAN event, so saved changes take effect on the next relevant button press without restarting the app or head unit.

The research, reverse engineering, and development of this project were assisted by **GPT Astra**.

## Compatibility

This method has been tested successfully on my **FYT 7870 dual-screen unit in a Porsche Panamera**.

Other FYT head units may support the same mechanism, but compatibility has not been confirmed. Having an FYT chipset alone does not guarantee support: behavior depends on the installed firmware, CAN decoder, vehicle profile, and media source.

The app:

- Edits existing CAN-button mappings; it cannot automatically identify physical button presses.
- Requires you to know the incoming button ID you want to remap.
- Does not modify the MCU, analog steering-wheel learning, CAN profile, or long-press timing.
- Is an independent project, not an official FYT, SYU, or Porsche application.

Configure and test mappings while safely parked.

## Install and use

Build the APK using the instructions below, then install the generated `dist/WheelKeys.apk` on your head unit.

1. Open **Wheel Keys** and tap **Enable file access**.
2. Enable Android’s **Allow access to manage all files** permission, then return to the app.
3. Select an existing slot, or tap **+ Add** and enter its known incoming CAN action ID, from **0–87**.
4. Give the button a name.
5. Tap **On press** and choose an action.
6. Tap **Save to head unit**.

On the inspected firmware, no reboot is required.

If a live configuration file exists, the app loads it. Otherwise, it starts with these mappings confirmed on my unit:

| Incoming input ID | Button | Destination action |
|---:|---|---|
| 2 | Joker | 3 — Skip song |
| 26 | Steering skip | 3 — Skip song |

These presets are device-specific and remain drafts until you tap **Save to head unit**. They do not automatically replace an existing file.

The **Files** menu lets you load the live file, import a configuration, export a copy, load the last backup, or select a preset.

**All 88** shows every input, including unchanged mappings. Resetting a slot restores its identity mapping and clears its name. Renaming a slot does not change its input ID.

> These IDs belong to the firmware’s CAN dispatcher. They are not raw CAN message IDs or Android keycodes.

## Action behavior

Some action names in the firmware do not match their observed behavior on my unit:

- **3 — Skip song:** confirmed to skip tracks, although the firmware constant calls it “Previous.”
- **4 — Next / alternate track:** produced no response in my testing.
- **-1 — Original/identity:** preserves the original mapping; it does not disable the button.
- **87 — Camera-view command:** is not Android’s media-next keycode.

Other actions use descriptive firmware labels. Their behavior may vary between vehicles, firmware versions, and media apps.

Only destinations **-1** and **0–87** are accepted.

## Configuration format

The live file is located at:

```text
/sdcard/keys/keys.txt
```

It uses UTF-8 and contains exactly **88 lines**, ordered by incoming input ID.

Each line follows this format:

```text
destination: Optional button name -> Action label
```

The line’s position identifies the input: input **0** is on line **1**. The number before the colon specifies the destination action.

Button names are stored in comments within the file, without adding extra mapping entries. Both numeric-only files and firmware-compatible labeled files can be imported.

## Backups and file safety

- Invalid line counts, malformed entries, and unsupported destinations are rejected before the live file is modified.
- Before replacing an existing configuration, the app saves its exact previous contents to `keys.txt.bak`.
- Writes use a synchronized temporary file and a same-directory move. An atomic move is requested where supported, with a regular replacement fallback otherwise.
- If another process changes the live file after it was loaded, saving is blocked to avoid overwriting those changes.
- Saving an unchanged configuration does not overwrite the backup.
- Unsaved drafts survive app restarts.
- Loading a backup creates a draft; you must tap **Save to head unit** to apply it.

Import and export use Android’s document picker when direct shared-storage access is unavailable. Export creates a copy; select the live configuration path only if you intend to replace it.

## Permissions and privacy

Direct file access requires:

- **Android 11+:** all-files access.
- **Android 8–10:** storage runtime permission.

The app has no Internet permission, analytics, third-party libraries, root commands, or requirement for the firmware’s system signing key.

## Build

The tested standalone build uses:

- Android SDK platform **35**
- Android build-tools **35.0.0**
- **JDK 11**

With these tools installed, the build requires no downloaded dependencies:

```sh
bash test.sh
bash build.sh
```

Output:

```text
dist/WheelKeys.apk
```

You can override the tool locations and versions using `ANDROID_HOME`, `ANDROID_SDK_ROOT`, `JAVA_HOME`, `BUILD_TOOLS_VERSION`, or `ANDROID_PLATFORM`.

The script uses `aapt2`, `javac`, `d8`, `zipalign`, and `apksigner`.

- Minimum Android version: **8.0 / API 26**
- Target API: **34**
- No native code; architecture-independent.

The first build generates a local signing key under `.signing/`, which is excluded from Git. Keep that key if you want future builds to install as updates over your existing APK.

The Gradle files also support opening the project in Android Studio using Gradle **8.9**, JDK **17**, and Android Gradle Plugin **8.7.3**.

### Build a release on GitHub

1. Open [Actions → Build release](https://github.com/htoomyintnaung/fyt-wheelkeys/actions/workflows/release.yml).
2. Click **Run workflow** and select **main**.
3. Optionally enter a version name, such as `1.1.0`. Leave it blank for an automatic `1.0.<build number>` name.
4. Enable **Publish APK as a public GitHub Release** if you want a permanent public download on the Releases page. Otherwise the APK is available as a build artifact for 30 days.
5. Once the run succeeds, download its artifact and unzip it to get `WheelKeys.apk` and its SHA-256 checksum.

Pushing a tag such as `v1.1.0` also builds and publishes that version. The tagged commit must be on `main`. Existing releases are never overwritten; choose a new version for another release.

Each new workflow run automatically sets Android's version code to the workflow run number plus one (the original local APK uses code 1). Re-running the same run retains its version code. Start a **new run** for a newer update; avoid re-running old versions for distribution. Version names do not control Android's update ordering.

Repository maintainers must configure these **Actions secrets** before building:

- `WHEELKEYS_KEYSTORE_BASE64`: the existing signing keystore, Base64-encoded.
- `WHEELKEYS_KEYSTORE_PASSWORD`: its store password.
- `WHEELKEYS_KEY_PASSWORD`: the signing key password.
- `WHEELKEYS_KEY_ALIAS`: the signing key alias.

Keep the keystore backed up privately. Never commit it. Release builds fail if the key or passwords are missing; they never generate a replacement key. Only trusted maintainers should be able to edit or run the release workflow. It does not run on pull requests.

For local versioned release builds, set `RELEASE_BUILD=true`, `VERSION_CODE`, `VERSION_NAME`, `KEYSTORE`, `KEY_ALIAS`, `KEYSTORE_PASSWORD`, and `KEY_PASSWORD` before running `bash build.sh`. Ordinary local builds retain the original defaults.

## Verification and firmware research

The automated tests cover configuration parsing, all 88 default entries, confirmed presets, name round-trips, Unicode and CRLF handling, invalid inputs, backup preservation, concurrent edits, and failed-save integrity.

Android emulator checks cover file-access permission, saving, action selection, backup contents, and responsive layouts. Actual steering-wheel and CAN behavior must be verified on compatible hardware.

The firmware investigation focused on these `syu.ms` classes:

- `C2204b0` — positional configuration parser and dispatcher.
- `BinderC1516dh` — LUZ Cayenne/Macan decoder.
