"""Installs the small release build on the emulator and uses it like a person would.

The other phone tests run the debug build. Only this one can notice when
shrinking the app removed something that it needs, such as an SSH algorithm.
"""
import glob, os, re, subprocess, sys, time
import xml.etree.ElementTree as ET

APP = "io.github.abdelrahmanzaher74.showrun"
password = sys.argv[1]


def adb(*args, check=True):
    done = subprocess.run(["adb", *args], capture_output=True, text=True, timeout=120)
    if check and done.returncode:
        raise SystemExit(f"adb {' '.join(args[:3])} failed: {done.stdout}{done.stderr}")
    return done.stdout


def nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml", check=False)
    text = adb("exec-out", "cat", "/sdcard/ui.xml", check=False)
    adb("shell", "rm", "-f", "/sdcard/ui.xml", check=False)
    try:
        return [n.attrib for n in ET.fromstring(text).iter("node")]
    except ET.ParseError:
        return []  # the screen was still moving


def words(node):
    return f"{node['text']} {node['content-desc']}"


def wait(text, seconds=60):
    end = time.time() + seconds
    while time.time() < end:
        seen = nodes()
        for node in seen:
            if text in words(node):
                print("saw:", text, flush=True)
                return node
        time.sleep(1)
    raise SystemExit(f"never saw {text!r}. On the screen: {[words(n) for n in seen if words(n).strip()]}")


def tap(node):
    left, top, right, bottom = map(int, re.findall(r"\d+", node["bounds"]))
    adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))
    time.sleep(1)


def fill(number, text, erase=0):
    tap([n for n in nodes() if n["class"] == "android.widget.EditText"][number])
    if erase:
        adb("shell", "input", "keyevent", "123", *["67"] * erase)  # end of the line, then backspace
    adb("shell", "input", "text", text)
    if "mInputShown=true" in adb("shell", "dumpsys", "input_method"):
        adb("shell", "input", "keyevent", "4")  # closes the keyboard
        time.sleep(1)


def sign_and_install():
    apksigner = sorted(glob.glob(os.path.join(os.environ["ANDROID_HOME"], "build-tools", "*", "apksigner")))[-1]
    # A key that exists only for this run. Without one, Android refuses to install the app
    subprocess.run(["keytool", "-genkeypair", "-keystore", "try.jks", "-storepass", password, "-alias", "try",
                    "-keyalg", "RSA", "-keysize", "2048", "-dname", "CN=try"], check=True)
    subprocess.run([apksigner, "sign", "--ks", "try.jks", "--ks-pass", f"pass:{password}", "--out", "release.apk",
                    "app/build/outputs/apk/release/app-release-unsigned.apk"], check=True)
    adb("uninstall", APP, check=False)
    adb("install", "release.apk")


sign_and_install()
adb("logcat", "-c", check=False)
adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity")

tap(wait("Add my own router"))
wait("Test and save")
fill(0, "LAB")
fill(1, "10.0.2.2")
fill(2, "2222", erase=5)
fill(3, "admin")
fill(4, password)
tap(wait("Test and save"))
wait("This router has only old encryption")
tap(wait("Allow it for this router only"))
tap(wait("Test and save"))
wait("Is this your router?")
tap(wait("Trust this router"))
wait("7206VXR")
wait("Port 1/1: Shut down")

# After a restart it still knows the router, and can still open the saved password
adb("shell", "am", "force-stop", APP)
adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity")
tap(wait("LAB"))
tap(wait("Backups"))
wait("First backup")
same = "Nothing changed since the last backup"  # shown only after another good read
assert not any(same in words(n) for n in nodes())
tap(wait("Read again"))
wait(same)

if f"Process: {APP}" in adb("logcat", "-d", "-s", "AndroidRuntime:E", check=False):
    raise SystemExit("the app crashed")
print("The release build reads a router.")
