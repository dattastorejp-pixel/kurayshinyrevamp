# Android port work

## Current target

Build a standalone ARM64 Android launcher for Kuray Infinite Fusion (KIF), using an Android-capable mkxp-z runtime. Keep the game data in an external app-managed directory for the first milestone; do not bundle the full sprite collection in the APK.

## Findings from the KIF source

- `Game.ini` declares `Library=RGSS100J.dll` and `Scripts=Data\\Scripts.rxdata`, identifying this as an RGSS1/RPG Maker XP game.
- `mkxp.json` is present at the repository root.
- The existing Windows installer/updater and Windows DLL/EXE files are not Android launch components and must not be invoked by the Android launcher.
- KIF's README describes a sprite installer that downloads a very large sprite collection. The Android port will leave that out of the base build; sprite download behavior is a later milestone.

## Runtime direction

Use an Android build of mkxp-z rather than attempting to run the Windows executable. The candidate runtime project is:

- https://github.com/BookerRues9/mkxp-z-android-reworked

Its published Android ARM64 package is useful as a runtime reference and smoke-test candidate, but it has not yet been verified against KIF. This repository is the game source; the Android runtime is a separate project and must be integrated deliberately.

## Milestones

1. **Base runtime smoke test** — verify the Android runtime launches a minimal RGSS1 project on ARM64.
2. **KIF file loading** — point the runtime at a KIF game directory containing `Game.ini`, `Data/`, `Graphics/`, `Audio/`, and required game resources.
3. **Compatibility pass** — identify and replace Windows-only calls used by KIF scripts (including updater/installer integration) with Android-safe behavior or disable those desktop-only features.
4. **Gameplay validation** — reach the title screen, start a new game, save, reload, and test audio/input.
5. **Sprite manager** — add an optional in-game bulk sprite download manager; do not preload the full sprite archive into the APK.

## Important validation notes

- The KIF source has not yet been demonstrated to run on Android.
- A runtime APK by itself is not a KIF APK.
- Do not claim a successful KIF build until the game reaches its title screen on an Android device and the basic input/audio/save checks pass.


## Findings from runtime/source inspection

- The Android launcher analyzes a game's `Game.ini` and can apply a per-game `mkxpz-compat.json` override. It supports explicit `rgssVersion` and `scripts` fields.
- Added a root `mkxpz-compat.json` selecting RGSS1 and `Data/Scripts.rxdata`. This is a launcher profile, not a code patch.
- KIF's current `mkxp.json` explicitly sets `"pathCache": false`. That is a potential Android/Linux issue because Windows-origin RPG Maker projects commonly rely on case-insensitive asset lookup. The Android launcher generates its own launch config, so we need to confirm how its native engine combines that config with the game's `mkxp.json` before changing this setting.
- KIF's MKXP compatibility script calls `System.set_window_title`, uses filesystem operations such as `Dir[]`, `File.rename` and `File.delete`, and checks `System::VERSION`. These are not by themselves proof of incompatibility; the runtime must be tested before patching them.
- The sprite installer in `(Source)/INSTALL_OR_UPDATE_SPRITES.py` invokes Windows-specific `7z.exe` and `git.exe`. It is a desktop maintenance tool, not something the Android app should launch. Sprite installation will need an Android-native implementation later.

