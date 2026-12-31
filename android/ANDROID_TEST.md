# KIF on Android — first runtime test

This is a test profile for the Android-capable mkxp-z launcher. It is not a replacement game executable and it does not contain KIF game assets.

## Runtime

Use the Android ARM64 build from the upstream runtime project:

https://github.com/BookerRues9/mkxp-z-android-reworked/releases

The runtime project documents support for RPG Maker XP / RGSS1 on Android and supports importing a game folder through Android's Storage Access Framework (SAF). KIF's `Game.ini` identifies it as RGSS1.

## First test procedure

1. Install the ARM64 Android release of mkxp-z.
2. Extract a complete KIF game folder on the phone. The selected folder must contain `Game.ini`, `Data/`, `Graphics/`, and `Audio/` (plus the other original game folders/files).
3. In mkxp-z, use **Choose game folder (SAF)** and select the KIF folder. Let the app copy it into its private game storage.
4. Launch KIF from the library.
5. Record the first error or screenshot if it does not reach the title screen. Do not delete the desktop files from the source folder yet; compatibility work needs the scripts and data intact.

## Expected first-pass issues

- KIF is a Windows-first RPG Maker XP project. The engine can load RGSS1, but that alone does not guarantee every KIF script works on Android.
- Windows-only integrations (auto-updater, sprite installer, executable helpers, Win32API calls) need to be disabled or replaced.
- The initial test should use the game folder as-is. Do not remove assets or rewrite scripts before collecting the first error, because doing so can hide the actual incompatibility.
- The complete sprite library is not required in the APK. Keep sprite downloads as a later, optional feature.

## Current status

- [x] Android port branch created.
- [x] KIF source type confirmed from `Game.ini` (RGSS1).
- [x] Android runtime candidate identified; its project documents Android support for RPG Maker XP.
- [ ] Install and launch KIF on a physical ARM64 Android device.
- [ ] Verify title screen, new game, touch input, audio, save, and reload.
- [ ] Implement KIF-specific compatibility fixes based on observed errors.

**No KIF-on-Android gameplay test has passed yet.** The upstream runtime APK is a generic engine build, not a KIF-branded APK.

## ARM64 runtime package

The candidate runtime's published ARM64 package is:

- [mkxp-z 0.3.0 ARM64 APK (release 1.0.2)](https://github.com/BookerRues9/mkxp-z-android-reworked/releases/download/1.0.2/mkxp-z-0.3.0-arm64-v8a-release.apk)
- [Runtime release notes](https://github.com/BookerRues9/mkxp-z-android-reworked/releases/tag/1.0.2)

This package is the generic RPG Maker runtime. It is suitable for the first KIF compatibility test, but it is not yet branded or packaged as a dedicated KIF app.
