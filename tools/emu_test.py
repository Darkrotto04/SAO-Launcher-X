#!/usr/bin/env python3
"""Coba APK seperti pemakai baru di emulator: sambutan, unduh dunia, buat karakter, masuk dunia 3D.

Tangkapan layar dan logcat masuk ke folder emu/. Paket dunia disalin langsung ke HP (belum tentu sudah dirilis),
kecuali SAO_REAL=1: APK rilis terakhir dipakai dan dunianya diunduh oleh aplikasinya sendiri.
"""
import glob, gzip, os, re, shutil, subprocess, sys, time

PKG = "com.aincrad.saolauncherx"
OUT = "emu"
n = 0


def sh(*a, **k):
    return subprocess.run(["adb", *a], capture_output=True, timeout=k.pop("timeout", 180), **k)


def text(*a):
    return sh(*a).stdout.decode(errors="replace")


def shot(name):
    global n
    n += 1
    open(f"{OUT}/{n:02d}_{name}.png", "wb").write(sh("exec-out", "screencap", "-p").stdout)
    print("SHOT", n, name, flush=True)


def nodes():
    for _ in range(6):
        sh("shell", "uiautomator", "dump", "/sdcard/u.xml")
        x = text("shell", "cat", "/sdcard/u.xml")
        r = [(m[0] or m[1], [int(v) for v in re.findall(r"\d+", m[2])]) for m in re.findall(r'text="([^"]*)".*?content-desc="([^"]*)".*?bounds="([^"]*)"', x)]
        wait = [b for t, b in r if t == "Wait"]
        if wait:                  # aplikasi bawaan emulator macet: tutup pesannya
            b = wait[0]
            sh("shell", "input", "tap", str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
            time.sleep(4)
            continue
        if r:
            return r
        time.sleep(2)
    return []


def tap(label, wait=3):
    for _ in range(4):
        l = [x for x in nodes() if label.lower() in x[0].lower()]
        # teks yang persis sama didahulukan, lalu yang digambar paling atas
        for t, b in ([x for x in l if x[0].lower() == label.lower()] or l)[-1:]:
            if True:
                sh("shell", "input", "tap", str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
                time.sleep(wait)
                print("TAP", t, flush=True)
                return True
        time.sleep(3)
    print("TIDAK ADA:", label, "| terlihat:", [t for t, _ in nodes() if t][:40], flush=True)
    return False


def alive(proc=""):
    return bool(text("shell", "pidof", PKG + proc).strip())


def start():
    sh("shell", "am", "start", "-n", f"{PKG}/com.aincrad.launcher.MainActivity")


def guard():
    """Emulatornya sendiri mati? Hentikan, hasilnya tidak berarti."""
    if "device" not in text("get-state"):
        print("EMULATOR MATI", flush=True)
        sys.exit(1)


def main():
    os.makedirs(OUT, exist_ok=True)
    apk = glob.glob("app/build/outputs/apk/debug/*.apk")[0]
    sh("logcat", "-c")
    t = time.time()
    r = sh("install", apk, timeout=900)
    print("PASANG", r.stdout.decode()[-200:], r.stderr.decode()[-300:], f"{time.time() - t:.0f}s", flush=True)
    sh("shell", "settings", "put", "secure", "immersive_mode_confirmations", "confirmed")
    start()
    time.sleep(25)
    guard()
    nodes()
    shot("sambutan")
    for t, b in nodes():          # kolom nama ada tepat di bawah judulnya
        if t == "Nama kamu":
            sh("shell", "input", "tap", str(b[0] + 300), str(b[3] + 80))
            time.sleep(3)
            sh("shell", "input", "text", "Tester")
            if "mInputShown=true" in text("shell", "dumpsys", "input_method"):
                sh("shell", "input", "keyevent", "4")
            break
    time.sleep(2)
    shot("nama")
    if not tap("Masuk SAO World", 8):
        sh("shell", "input", "swipe", "500", "1500", "500", "400")
        tap("Masuk SAO World", 8)
    shot("unduh")
    real = os.environ.get("SAO_REAL") == "1"
    if real:
        tap("UNDUH ", 20)
        for i in range(60):
            if i % 4 == 0:
                shot(f"unduh{i}")
            seen = [t for t, _ in nodes() if t]
            print("UNDUH", [t for t in seen if "%" in t or "MB" in t or "LANJUT" in t], flush=True)
            if not any("dunia 3D" in t for t in seen):
                break
            time.sleep(10)
        shot("unduh_selesai")
    for p in [] if real else glob.glob("world-out/*.gz"):
        q = os.path.basename(p)[:-3]
        with gzip.open(p) as a, open("/tmp/p.bin", "wb") as b:
            shutil.copyfileobj(a, b)
        sh("push", "/tmp/p.bin", "/data/local/tmp/p.bin", timeout=300)
        sh("shell", f"cat /data/local/tmp/p.bin | run-as {PKG} sh -c 'mkdir -p files/world; cat > files/world/{q}'", timeout=300)
    print(text("shell", f"run-as {PKG} du -sh files/world"), flush=True)
    sh("shell", "am", "force-stop", PKG)
    start()
    time.sleep(12)
    shot("layar_utama")
    size = [int(v) for v in re.findall(r"\d+", text("shell", "wm", "size"))[-2:]]
    x, y = size[0] // 2, size[1] // 2
    sh("shell", f"input tap {x} {y} & sleep 0.09; input tap {x} {y}; wait")
    time.sleep(12)
    if not any("SAO World" in t or "akun" in t.lower() for t, _ in nodes()):
        sh("shell", f"input tap {x} {y} & sleep 0.15; input tap {x} {y}; wait")
        time.sleep(12)
    shot("login")
    print("LOGIN:", [t for t, _ in nodes() if t][:60], flush=True)
    for label in ("Buat karakter", "Karakter baru", "Slot kosong", "Kosong", "+"):
        if any(label.lower() in t.lower() for t, _ in nodes()):
            tap(label, 10)
            break
    shot("slot")
    time.sleep(6)
    shot("buat")
    print("BUAT:", [t for t, _ in nodes() if t][:60], flush=True)
    tap("Archer", 5)
    shot("buat_archer")
    tap("BUAT KARAKTER", 10)
    w, h = max(size), min(size)
    killed = 0
    for i in range(20):
        time.sleep(15)
        shot(f"dunia{i}")
        pid = text("shell", "pidof", PKG + ":world3d").strip()
        gl = "opengl3" in text("logcat", "-d", "-s", "Godot:V")
        print("DUNIA3D hidup:", bool(pid), "mode kompatibel:", gl, flush=True)
        if pid and not gl and killed < 2:
            # Vulkan emulator tidak bisa menampilkan gambar: anggap gagal, sampai mode kompatibel dipakai
            time.sleep(10)
            sh("shell", f"run-as {PKG} kill -9 {pid}")
            killed += 1
            time.sleep(8)
            pid = ""
        if not pid:
            start()
            time.sleep(6)
            sh("shell", "input", "tap", str(int(w * .473)), str(int(h * .717)))      # tombol hijau pesan
            time.sleep(3)
            if not tap("LINK START", 6):
                sh("shell", f"input tap {x} {y} & sleep 0.09; input tap {x} {y}; wait")
                time.sleep(6)
                tap("LINK START", 6)
    print("STATUS", text("shell", f"run-as {PKG} cat files/world3d_boot.json files/world3d_spot.json"), flush=True)
    # Aplikasi ditutup paksa tanpa KELUAR: harus langsung lanjut di titik terakhir, tanpa layar login
    sh("shell", "am", "force-stop", PKG)
    start()
    time.sleep(12)
    sh("shell", f"input tap {x} {y} & sleep 0.09; input tap {x} {y}; wait")
    time.sleep(15)
    print("LANJUT hidup:", alive(":world3d"), flush=True)
    for i in range(5):
        shot(f"lanjut{i}")
        time.sleep(40)
    print("STATUS2", text("shell", f"run-as {PKG} cat files/world3d_boot.json files/world3d_spot.json"), flush=True)
    print(text("shell", f"run-as {PKG} tail -n 60 files/logs/godot.log"), flush=True)
    print(text("shell", "dumpsys", "meminfo", PKG + ":world3d")[:1500], flush=True)
    log = text("logcat", "-d", "-v", "time")
    open(f"{OUT}/logcat.txt", "w").write(log[-3_000_000:])
    bad = [l for l in log.splitlines() if re.search(r"FATAL EXCEPTION|AndroidRuntime: |Fatal signal|ClassNotFound|NoSuchMethod|NoClassDef", l) and "D/AndroidRuntime" not in l]
    print("ERROR:", len(bad), *bad[:60], sep="\n", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
