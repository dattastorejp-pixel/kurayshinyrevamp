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
