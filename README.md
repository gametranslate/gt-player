# GT Player

Android app from [Game Translate](https://gametranslate.us/) to play fan translations of retro games.

Pick a translation from the site's catalog, add **your own copy** of the original game, and GT Player checks the ROM, applies the translation patch and starts the game. No ROMs are included or downloaded, ever.

| Library | My games | Settings | Wrong ROM | Right ROM |
|---|---|---|---|---|
| ![Library](docs/screenshots/library.png) | ![My games](docs/screenshots/my-games.png) | ![Settings](docs/screenshots/settings.png) | ![Wrong ROM](docs/screenshots/wrong-rom.png) | ![Right ROM](docs/screenshots/right-rom.png) |

![Controller themes](docs/screenshots/controller-themes.png)

## Features

- **Translation catalog** from gametranslate.us: search, filter by system, card art, "Add your ROM" / "Ready to play" / "Update" status.
- **ROM check** by CRC32 and size before anything is downloaded. A SNES copier header (512 bytes) is removed automatically. A wrong file shows what you have and what is needed.
- **Patching** with BPS, UPS and IPS (IPS with RLE), written in plain Kotlin. BPS and UPS checksums are verified for the source, the patch and the result.
- **My games**: translated games are kept inside the app. The original ROM is kept too, so a newer patch version can be applied with one tap (**Update**) without picking the file again. In-game saves carry over.
- **Player** built on libretro cores, landscape, touch controls laid out per system, original aspect ratio (SNES 8:7, GBA 3:2, GB 10:9…).
  - Save to 4 slots, **Load needs a 0.5 s hold** so you can't load by accident, and every save or load can be undone for 5 seconds.
  - Fast forward at ×2, ×4, ×6, ×8 or ×10 (set in Settings or the game menu), optional FPS counter, hide the controls, Bluetooth and USB gamepads.
- **Controller themes and your own layout**: 4 retro themes (Night Gold, Classic Gray, Super 16, Famicom Red). In a game, open the menu and choose **Edit layout** to drag and resize every control; each system keeps its own layout. Layouts can be exported to a file and imported, to share them.
- **Settings**: controller theme, export / import / reset layouts, controls opacity, vibrate on press, back up and restore all saves to one zip file.
- No ads, no analytics, no tracking. Only the `INTERNET` permission; files are picked with the Android file picker, with no storage permission.

## Systems

| System | Files | libretro core | Core license |
|---|---|---|---|
| Game Boy Advance | `.gba` | mGBA | MPL-2.0 |
| Super Nintendo | `.sfc` `.smc` | Snes9x | Snes9x license (non-commercial) |
| NES | `.nes` | FCEUmm | GPL-2.0-or-later |
| Game Boy / Color | `.gb` `.gbc` | Gambatte | GPL-2.0 |
| WonderSwan / Color | `.ws` `.wsc` | Beetle WonderSwan | GPL-2.0-or-later |

A `.zip` holding one game file is accepted too.

## Build

Requirements: JDK 21, Android SDK with platform `android-37.2` (compileSdk 37.2, targetSdk 36, minSdk 24), Git Bash or another POSIX shell for the core script.

```sh
git clone https://github.com/gametranslate/gt-player.git
cd gt-player
# 1. Download the libretro cores (arm64-v8a and x86_64) into app/src/main/jniLibs
bash tools/fetch-cores.sh
# 2. Build and install a debug build on a phone or emulator
./gradlew installDebug
# 3. Unit tests (patcher)
./gradlew testDebugUnitTest
```

The cores are not committed: they come from the [libretro buildbot](https://buildbot.libretro.com/nightly/android/latest/) nightlies. The app runs without them but cannot start a game.

### Testing against a local site

`tools/mock_site.py` serves the two site endpoints on `127.0.0.1:8765` from a folder of patch files (never ROMs). Debug builds can point at it:

```sh
python tools/mock_site.py /path/to/patches
adb shell am start -n us.gametranslate.player/.MainActivity --es server http://10.0.2.2:8765
```

Release builds always use `https://gametranslate.us` over HTTPS.

## Site API

The catalog comes from two WordPress REST routes on gametranslate.us:

- `GET /wp-json/gt/v1/app-catalog` returns `{ "games": [ … ] }`. Each game has `id`, `name`, `version`, `system` (`gba`, `snes`, `nes`, `gb`, `gbc`, `ws`, `wsc`), `thumb`, `link`, `date`, `rom { crc32, size, name }` and `patch { format, target_crc32, size, sha256, url }`.
- `GET /wp-json/gt/v1/app-patch/{id}` returns the patch file itself. The app checks its size and SHA-256 against the catalog.

Unknown systems or patch formats are skipped, so older app versions keep working when the site adds more.

## Project layout

```
app/src/main/java/us/gametranslate/player/
  catalog/   site catalog and patch download (HttpURLConnection, no extra libraries)
  emu/       systems, installed games, saves, save backup, settings
  patch/     BPS / UPS / IPS patcher and ROM check
  play/      player screen, touch controls, save/load/undo
  ui/        Compose screens: Library, game page, My games, Settings
tools/       core download script, test patch generator, local mock site
docs/        test guides per milestone (Vietnamese)
```

## Legal

- GT Player contains **no games and no ROMs**, and never downloads one. You need your own copy of each game.
- Translation patches are downloaded from gametranslate.us, where they are published by their authors.
- The Snes9x license forbids commercial use, so GT Player is and must stay **free, with no ads**.

## License

GT Player is licensed under the **GNU General Public License v3.0** (see [LICENSE](LICENSE)), because it is built on [LibretroDroid](https://github.com/Swordfish90/LibretroDroid) (GPL-3.0).
Third-party components and their licenses are listed in [THIRD_PARTY.md](THIRD_PARTY.md). Fonts: Inter and Press Start 2P, SIL Open Font License 1.1.
