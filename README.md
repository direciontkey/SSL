# Scheme Size Lite

A Mindustry mod that does one thing: it raises the schematic size limit to **512 x 512**
and makes the game able to load, save, import and export schematics that large.

No HUD, no buttons, no keybinds, no admin/building/renderer tools, no updater, no welcome dialog.

## What it contains

| File | Job |
| --- | --- |
| `SchemeSizeLite` | Sets `maxSchematicSize = 512` and swaps in the loader below. |
| `LargeSchematics` | Reads schematics bigger than 128x128 (the vanilla reader refuses them). Files are kept as `.mtls`, which the vanilla loader skips. |
| `LargeSchematicsDialog` | The vanilla schematics dialog, but *import* (clipboard and file) uses the reader above. |

### How large schematics are stored

* Saving or importing a schematic with a side longer than 128 writes it, then renames the file to `.mtls` right away.
* On startup every `.mtls` file is loaded. Any oversized `.msch` file (for example one written by an older build) is renamed to `.mtls` and loaded, and you get a one-time dialog about it.
* Files from the original Scheme Size mod keep working, because the format and the extension are the same.
* With the mod disabled the vanilla game ignores `.mtls` files. They stay in the schematics folder untouched.

## What was left out on purpose

* Everything with a GUI or a keybind (admin, building, renderer tools, AI, rule setter, console, shortcuts, HUD buttons).
* Cursed schematics and schematic layers.
* Always-512 deconstruct selection (needs a custom input handler; vanilla rules apply).
* Map editor resize unlock.

## Building

Requires JDK 17+ and, for the Android part, an Android SDK (`ANDROID_HOME`) with platform 35 and build-tools 35.0.0.

```
./gradlew deploy
```

The result is `build/libs/scheme-size-lite.jar` (desktop and Android in one file).
The GitHub workflow in `.github/workflows/build.yml` does the same and uploads the jar as an artifact.

Only one mod should replace the schematic loader. Disable or remove the other Scheme Size mods before installing this one.

## Credits and license

Based on Scheme Size by xzxADIxzx and the port by 00SunRay00 and RE2b2m22.
Licensed under GPL-3.0, see `LICENSE`.
