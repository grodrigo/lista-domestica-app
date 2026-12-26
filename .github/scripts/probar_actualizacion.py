"""Instala la versión publicada, la usa, instala la nueva encima y verifica que los datos sigan."""
import pathlib, re, subprocess, sys, time
import xml.etree.ElementTree as ET

APP = re.search(r'applicationId = "(.+?)"', pathlib.Path("app/build.gradle.kts").read_text()).group(1)
OUT = pathlib.Path("pantallas")
OUT.mkdir(exist_ok=True)


def adb(*args):
    return subprocess.run(["adb", *args], check=True, capture_output=True, timeout=120).stdout


def find(text):
    try:
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        root = ET.fromstring(adb("exec-out", "cat", "/sdcard/ui.xml"))
    except (subprocess.CalledProcessError, ET.ParseError):
        return None  # la pantalla todavía se está moviendo
    for node in root.iter("node"):
        if text in (node.get("text"), node.get("content-desc")):
            x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
            return (x1 + x2) // 2, (y1 + y2) // 2
    return None


def wait(text, seconds=60):
    end = time.time() + seconds
    while time.time() < end:
        point = find(text)
        if point:
            print("ok:", text)
            return point
        time.sleep(1)
    shot("error")
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    root = ET.fromstring(adb("exec-out", "cat", "/sdcard/ui.xml"))
    print("En pantalla:", [n.get("text") or n.get("content-desc") for n in root.iter("node")
                           if n.get("text") or n.get("content-desc")])
    print(adb("logcat", "-d", "-t", "60", "AndroidRuntime:E", "ActivityManager:E", "*:S").decode(errors="replace"))
    sys.exit(f"No apareció: {text}")


def tap(text):
    x, y = wait(text)
    adb("shell", "input", "tap", str(x), str(y))


def shot(name):
    (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p"))


def start():
    adb("shell", "am", "start", "-W", "-n", f"{APP}/ar.com.listadomestica.MainActivity")


old, new = sys.argv[1:]
subprocess.run(["adb", "uninstall", APP], capture_output=True)
adb("shell", "settings", "put", "secure", "show_ime_with_hard_keyboard", "1")
# Los avisos del propio emulador, cuando la máquina va lenta, tapan la app.
adb("shell", "settings", "put", "global", "hide_error_dialogs", "1")
adb("install", old)
start()
wait("Falta comprar · 7")
tap("Huevos")
wait("Ya tenemos · 1")
adb("shell", "am", "force-stop", APP)

adb("install", "-r", new)
start()
wait("Ya tenemos · 1")
wait("Falta comprar · 6")
shot("1-actualizada")
tap("Café")
wait("Deshacer")
shot("2-deshacer")
tap("Más opciones")
wait("Guardar respaldo")
shot("3-menu")
tap("Pegar una lista")
time.sleep(2)
shot("4-pegar")
adb("shell", "input", "keyevent", "BACK")
time.sleep(1)
tap("Buscar o agregar…")
time.sleep(3)
shot("5-teclado")
adb("shell", "input", "keyevent", "BACK")
adb("shell", "input", "keyevent", "HOME")

# El widget, en la pantalla de inicio de verdad y con la app cerrada.
start()
tap("Más opciones")
tap("Poner en la pantalla de inicio")
time.sleep(4)
shot("6-agregar-widget")
tap("Add to home screen")
time.sleep(4)
adb("shell", "input", "keyevent", "HOME")
wait("Supermercado · 5")
shot("7-widget")
adb("shell", "am", "kill", APP)
time.sleep(2)
if subprocess.run(["adb", "shell", "pidof", APP], capture_output=True).stdout.strip():
    sys.exit("La app seguía abierta: no se probó el widget con la app cerrada")
tap("Azúcar")
wait("Supermercado · 4")
shot("8-tildado")
time.sleep(12)
if find("Azúcar"):
    sys.exit("Lo tildado tenía que salir del widget")
tap("Agregar")
wait("Ya tenemos · 3")
time.sleep(3)
shot("9-agregar")
