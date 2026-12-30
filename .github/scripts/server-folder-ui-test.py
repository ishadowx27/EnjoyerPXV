"""Uses the finished app on an emulator the way a person would: adds SMB, SFTP and FTP servers and picks a folder on each."""
import re
import subprocess
import sys
import time

APP = "io.github.ishadowx27.enjoyerpxv"
USER, PASSWORD, HOST = "tester", "pass-word1", "10.0.2.2"


def adb(*args, check=False):
    return subprocess.run(["adb", *args], capture_output=True, text=True, check=check).stdout


def nodes():
    """Everything with text on the screen: (text, x, y)."""
    for _ in range(5):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        xml = adb("shell", "cat", "/sdcard/ui.xml")
        if "<hierarchy" in xml:
            break
        time.sleep(1)
    found = []
    for node in re.findall(r"<node [^>]*>", xml):
        text = re.search(r' text="([^"]*)"', node).group(1) or re.search(r'content-desc="([^"]*)"', node).group(1)
        x1, y1, x2, y2 = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node).groups())
        if text:
            found.append((text, (x1 + x2) // 2, (y1 + y2) // 2))
    # The emulator is slow, and its own apps complain about it.
    if any("isn't responding" in n[0] or "isn&#39;t responding" in n[0] or "keeps stopping" in n[0] for n in found):
        if not any("EnjoyerPXV" in n[0] for n in found):
            for text, x, y in found:
                if text in ("Wait", "Close app"):
                    adb("shell", "input", "tap", str(x), str(y))
            time.sleep(2)
            return nodes()
    return found


def give_up(why):
    print("FAILED:", why)
    print("On screen:", [n[0] for n in nodes()])
    print(adb("logcat", "-d", "-t", "3000", "AndroidRuntime:E", "SavedServers:V", "FolderChooser:V", "*:S")[-8000:])
    sys.exit(1)


def wait(text, seconds=40, exact=True):
    end = time.time() + seconds
    while time.time() < end:
        for node in nodes():
            if node[0] == text or (not exact and text in node[0]):
                return node
        time.sleep(1)
    give_up(f"'{text}' never showed up")


def tap(text, **how):
    _, x, y = wait(text, **how)
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(1)


def fill(label, value):
    # The form scrolls when the screen is short.
    if not any(n[0] == label for n in nodes()):
        _, x, y = wait("User name")
        adb("shell", "input", "swipe", str(x), str(y), str(x), str(max(y - 500, 10)), "400")
        time.sleep(1)
    tap(label)
    adb("shell", "input", "text", value)
    time.sleep(1)


print("ABIs:", adb("shell", "getprop", "ro.product.cpu.abilist").strip(), "SDK", adb("shell", "getprop", "ro.build.version.sdk").strip())
# No on-screen keyboard, so it can't cover the fields.
for ime in adb("shell", "ime", "list", "-s").split():
    adb("shell", "ime", "disable", ime)
print(subprocess.run(["adb", "install", "-r", sys.argv[1]], capture_output=True, text=True))
adb("shell", "settings", "put", "global", "hide_error_dialogs", "1")
adb("logcat", "-c")
adb("shell", "am", "start", "-n", f"{APP}/top.kagg886.pmf.MainActivity")

for _ in range(8):
    wait("Next", seconds=60)
    if any(n[0] == "Select" for n in nodes()):
        break
    tap("Next")

for kind in ("SMB", "SFTP", "FTP"):
    print("==", kind)
    tap("Select")
    wait("Where should pictures go?")
    tap("Add a server")
    tap(kind)
    fill("Address", HOST)
    fill("User name", USER)
    # First a wrong password: the app has to say so and stay on the form.
    fill("Password", "wrong")
    tap("Connect")
    wait("Wrong user name or password")
    for _ in range(5):
        adb("shell", "input", "keyevent", "67")
    tap("Password")
    adb("shell", "input", "keyevent", "123")
    for _ in range(8):
        adb("shell", "input", "keyevent", "67")
    adb("shell", "input", "text", PASSWORD)
    fill("Name (optional)", f"My{kind}")
    tap("Connect")
    wait("Save here")
    print("folders:", [n[0] for n in nodes()])
    if kind == "SMB":
        tap("pictures")
        wait("/pictures")
    tap("New folder")
    fill("Name", f"from-{kind}")
    tap("Make")
    wait(f"from-{kind}", exact=False)
    tap("Save here")
    print("chosen:", wait(f"My{kind} \u203a", exact=False)[0])

# A server that's already there opens with its stored password, also after the app was closed.
adb("shell", "am", "force-stop", APP)
adb("shell", "am", "start", "-n", f"{APP}/top.kagg886.pmf.MainActivity")
for _ in range(8):
    wait("Next", seconds=60)
    if any(n[0] == "Select" for n in nodes()):
        break
    tap("Next")
print("remembered:", wait("MyFTP \u203a", exact=False)[0])
tap("Select")
tap("MySMB")
tap("pictures")
wait("from-SMB")
print("PASSED")
