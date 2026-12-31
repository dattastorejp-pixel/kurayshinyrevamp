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
