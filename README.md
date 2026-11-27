# Odin Back Buttons

A small Android app for the **AYN Odin 3** that changes the rear **M1 / M2** button mappings from a Quick Settings tile. You don't have to go through the Odin Settings menus.

- **Tap the tile** to switch to the next saved profile. The change takes effect right away.
- **Long-press the tile**, or open the *Back Buttons* app, to edit profiles: rename them, pick the M1/M2 buttons, add or delete profiles, or apply one directly.
- The tile's second line shows the profile that's active now. If the buttons were set some other way, such as in Odin Settings, it shows the current mapping instead, for example `R3 / R3`.

It needs no root, adb or special permissions after it's installed.

## Default profiles

| # | Name   | M1  | M2  |
|---|--------|-----|-----|
| 1 | L3 / B | L3  | B   |
| 2 | A / R3 | A   | R3  |
| 3 | L3 / A | L3  | A   |
| 4 | Off    | –   | –   |

The tile goes through them in order and wraps around. *Reset to defaults* in the app brings this list back.

## How it works

The Odin firmware stores the back-button mappings as Android system settings. Each one holds an Android `KeyEvent` key code:

| Setting (`settings system`) | Meaning |
|---|---|
| `remap_custom_to_m1_value` | key code M1 sends (e.g. `96` = A, `106` = L3, `107` = R3) |
| `remap_custom_to_m2_value` | key code M2 sends |

`0` means *none*. That's the value Odin Settings writes when a button is set to "none".

Normal apps can't write these settings. AYN's stock firmware has a root helper service called `PServerBinder` that runs shell commands for apps. This app calls it over Binder: transaction `0`, with input `String[]{cmd, "1"}`. The only commands it sends are:

```
settings get system remap_custom_to_m{1,2}_value
settings put system remap_custom_to_m{1,2}_value <key code>
```

Before anything is written, the key code is checked against the app's fixed list of buttons. After writing, the app reads the setting back to make sure the change took.

The PServerBinder approach comes from the projects listed under [Credits](#credits).

### Code layout

| File | What it does |
|---|---|
| `PServer.kt` | Binder call to `PServerBinder` |
| `ButtonSettings.kt` | Key list, default profiles, read/apply mapping, profile storage |
| `RemapTileService.kt` | Quick Settings tile (tap = next profile) |
| `MainActivity.kt` | Profile editor; also opened by long-pressing the tile |

## Compatibility

Tested on an Odin 3 with firmware `Odin3_V1.0.0.187` (Android 15). It needs `PServerBinder` to be reachable from normal apps. A later firmware update could block it, as already happened on the Odin 2 Mini. If that happens, the tile shows *Unavailable* and an error message.

## Build and install

Requirements: the Android SDK (compileSdk 36) and a full JDK 17 or newer. The JBR bundled with Android Studio works.

```sh
JAVA_HOME=/opt/android-studio/jbr ./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

If `local.properties` is missing, create it with `sdk.dir=/path/to/Android/Sdk`, or set `ANDROID_HOME`.

Add the tile: pull down Quick Settings, tap the pencil and drag **Back buttons** into place. Or do it over adb:

```sh
adb shell cmd statusbar add-tile com.odinremap/.RemapTileService
```

### Handy adb commands

```sh
# current mapping
adb shell settings get system remap_custom_to_m1_value
adb shell settings get system remap_custom_to_m2_value

# set M1 to A by hand
adb shell settings put system remap_custom_to_m1_value 96
```

## Credits

This app's code is new, but it relies on things the Odin community worked out first:

- **[OdinTools](https://github.com/langerhans/OdinTools)** by Maximilian Keller (langerhans), MIT. Its source shows how an app can reach AYN's `PServerBinder` root helper (transaction `0`, `String[]{cmd, "1"}`). It also documented the `remap_custom_to_m1_value` / `remap_custom_to_m2_value` settings, and its Quick Settings tiles on the Odin 2 inspired this one.
- **[OdinHub](https://github.com/dfdx047/OdinHub)** by dfdx047, MIT. It confirmed that the same settings and PServerBinder access work on the Odin 3. OdinHub also credits P.U.L.S.E. (keiretrogaming) for the PServerBinder technique.

No source code was copied from these projects. If you want macros, per-game profiles or performance tuning, use OdinHub.

AYN, Odin and Odin 3 are trademarks of their owners. This project isn't affiliated with or endorsed by AYN.

## License

[MIT](LICENSE) © 2026 Rivyr
