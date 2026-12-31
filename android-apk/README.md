# Kuray Infinite Fusion standalone APK (untested)

Builds an arm64 Android APK from the GPL-3.0 port
[mkxp-z-android-reworked](https://github.com/BookerRues9/mkxp-z-android-reworked)
plus a start screen that downloads the game and manages mods.
No game files are stored here or inside the APK.

1. The workflow is `.github/workflows/build-apk.yml` on the `Apk-claude` branch.
2. Enable workflows in the **Actions** tab; a push to the branch starts **Build KIF APK**.
3. Download the `kif-apk` artifact, unzip it and install the APK.

Saves stay on the phone. Uninstalling deletes them, so back them up first.
The APK is signed with the port's public debug key: install only your own builds.
