"""Adds the KIF start screen to a checkout of the Android port: python3 patch.py <dir>"""
import pathlib, shutil, sys

port = pathlib.Path(sys.argv[1])
here = pathlib.Path(__file__).parent

def replace(path, old, new):
    f = port / path
    text = f.read_text()
    if text.count(old) != 1:
        sys.exit(f"{path}: expected exactly one match for {old!r}")
    f.write_text(text.replace(old, new))

dest = port / "app/src/main/java/com/hatkid/mkxpz/kif"
dest.mkdir(parents=True, exist_ok=True)
for f in (here / "overlay").glob("*.java"):
    shutil.copy(f, dest)

manifest = "app/src/main/AndroidManifest.xml"
# The KIF screen takes over the home-screen icon from the game library
replace(manifest, 'android:name=".launcher.LauncherActivity"', 'android:name=".kif.KifActivity"')
replace("app/build.gradle", "applicationId = 'com.hatkid.mkxpz'", "applicationId = 'io.kif.standalone'")
strings = port / "app/src/main/res/values/strings.xml"
import re
text, n = re.subn(r'(<string name="app_name"[^>]*>)[^<]*', r'\1Kuray Infinite Fusion', strings.read_text())
if n != 1:
    sys.exit("app_name not found")
strings.write_text(text)

# Phones have no desktop window. The game asks for a 512x384 one, which shrank
# the picture into a corner, so ignore its size and fullscreen requests.
events = "app/jni/mkxp-z/src/eventthread.cpp"
for call in ("setFullscreen(win, static_cast<bool>(event.user.code));",
             "SDL_SetWindowSize(win, event.window.data1, event.window.data2);"):
    replace(events, call, f"\n#ifndef __ANDROID__\n\t\t\t\t\t\t{call}\n#endif\n\t\t\t\t\t\t")

# Tilesets are up to 60000 px tall. The game splits them into columns that fit
# Bitmap.max_size; near a phone GPU's 16384 limit the map drew as stripes.
activity = "app/src/main/java/com/hatkid/mkxpz/MainActivity.java"
replace(activity, 'conf.put("subImageFix", Prefs.gpuFix(this));',
        'conf.put("subImageFix", Prefs.gpuFix(this));\n            conf.put("maxTextureSize", 4096);')

# Case-insensitive file lookups (the game was written for Windows).
assets = port / "app/src/main/assets/kif"
assets.mkdir(parents=True, exist_ok=True)
shutil.copy(here / "overlay/kif_case.rb", assets)
replace(activity, "JSONArray preload = new JSONArray();",
        'JSONArray preload = new JSONArray();\n'
        '            if ("kif".equals(id)) {\n'
        '                File script = extractAsset("kif/kif_case.rb", "kif_case.rb");\n'
        '                if (script != null)\n'
        '                    preload.put(script.getAbsolutePath());\n'
        '            }')

# Portrait sprite viewer
replace(manifest, "<!-- Full file manager for",
        '<activity\n            android:name=".kif.SpriteActivity"\n'
        '            android:screenOrientation="portrait"\n'
        '            android:theme="@style/LauncherTheme"\n'
        '            android:exported="false" />\n\n        <!-- Full file manager for')
