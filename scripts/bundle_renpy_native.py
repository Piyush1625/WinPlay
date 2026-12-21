#!/usr/bin/env python3
"""
WinPlay All-In-One Native Ren'Py 8.6.1 ARM64 Bundler.

Downloads official open-source MIT-licensed Ren'Py 8.6.1 RAPT + SDK packages
from renpy.org and embeds the ARM64 SDL2/Python 3.12 native runtime directly
into the `:renpy-native` Android library module so WinPlay Core runs PC Ren'Py
visual novels natively inside WinPlay with:
  - Zero separate app installed
  - Zero game.zip packing
  - Zero WebView OOM crashes
"""

import os
import shutil
import sys
import tarfile
import tempfile
import urllib.request
import zipfile

RENPY_VERSION = "8.6.1"
RAPT_URL = f"https://www.renpy.org/dl/{RENPY_VERSION}/renpy-{RENPY_VERSION}-rapt.zip"
SDK_URL = f"https://www.renpy.org/dl/{RENPY_VERSION}/renpy-{RENPY_VERSION}-sdk.tar.bz2"

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
MODULE_DIR = os.path.join(REPO_ROOT, "renpy-native", "src", "main")
JAVA_OUT = os.path.join(MODULE_DIR, "java")
JNILIBS_OUT = os.path.join(MODULE_DIR, "jniLibs", "arm64-v8a")
ASSETS_OUT = os.path.join(MODULE_DIR, "assets")
RES_VALUES_OUT = os.path.join(MODULE_DIR, "res", "values")

WINPLAY_MAIN_PY = r'''#!/usr/bin/env python
# WinPlay Native ARM64 Ren'Py 8.6.1 Bootstrap (MIT License, derived from renpy.py)

from __future__ import print_function, absolute_import
import os
import sys
import warnings

try:
    import android
except ImportError:
    android = None


def path_to_gamedir(basedir, name):
    env_game = os.environ.get("WINPLAY_GAME_SUBDIR") or os.environ.get("RENPY_PROJECT_GAME_DIR")
    if env_game and os.path.isdir(env_game):
        return env_game
    env_base = os.environ.get("WINPLAY_GAME_DIR")
    if env_base:
        cand = os.path.join(env_base, "game")
        if os.path.isdir(cand):
            return cand
        if os.path.isdir(env_base):
            return env_base
    return os.path.join(basedir, "game")


def path_to_common(renpy_base):
    common = os.path.join(renpy_base, "renpy", "common")
    if os.path.isdir(common):
        return common
    return os.path.join(renpy_base, "common")


def path_to_saves(gamedir, save_directory=None):
    env_save = os.environ.get("WINPLAY_SAVE_DIR")
    if env_save:
        try:
            os.makedirs(env_save, exist_ok=True)
            return env_save
        except Exception:
            pass
    default_save = os.path.join(gamedir, "saves")
    try:
        os.makedirs(default_save, exist_ok=True)
    except Exception:
        pass
    return default_save


def path_to_logdir(basedir):
    env_save = os.environ.get("WINPLAY_SAVE_DIR")
    if env_save and os.path.isdir(env_save):
        return env_save
    return os.environ.get("ANDROID_PUBLIC") or basedir


def main():
    renpy_base = os.path.dirname(os.path.abspath(__file__))
    game_base = os.environ.get("WINPLAY_GAME_DIR") or renpy_base

    # Ensure pure-python runtime packages and renpy engine are importable.
    for p in (
        renpy_base,
        os.path.join(renpy_base, "lib", "python3.12"),
        os.path.join(renpy_base, "lib", "python3.12", "site-packages"),
    ):
        if os.path.isdir(p) and p not in sys.path:
            sys.path.insert(0, p)

    # Point sys.argv at the target PC visual novel directory.
    if os.path.isdir(game_base):
        sys.argv = [sys.argv[0] if sys.argv else "main.py", game_base]

    warnings.simplefilter("ignore", DeprecationWarning)

    import renpy.bootstrap
    renpy.bootstrap.bootstrap(renpy_base)


if __name__ == "__main__":
    main()
'''


def download(url: str, dest: str) -> None:
    if os.path.isfile(dest) and os.path.getsize(dest) > 1024 * 1024:
        print(f"[cache] {os.path.basename(dest)}")
        return
    print(f"[download] {url}")
    req = urllib.request.Request(url, headers={"User-Agent": "WinPlay-CI/5.0"})
    with urllib.request.urlopen(req, timeout=180) as r, open(dest, "wb") as f:
        shutil.copyfileobj(r, f, length=1024 * 1024)
    print(f"[ok] {os.path.basename(dest)} ({os.path.getsize(dest) / (1024 * 1024):.1f} MB)")


def find_first_dir(root: str, predicate):
    for dp, dns, fns in os.walk(root):
        if predicate(dp, dns, fns):
            return dp
    return None


def patch_file(path: str, old: str, new: str, label: str) -> None:
    if not os.path.isfile(path):
        print(f"[warn] Patch target missing: {path}")
        return
    txt = open(path, "r", encoding="utf-8").read()
    if new in txt:
        print(f"[patch] Already applied: {label}")
        return
    if old not in txt:
        print(f"[warn] Anchor not found for {label} in {os.path.basename(path)} (continuing)")
        return
    txt = txt.replace(old, new, 1)
    with open(path, "w", encoding="utf-8") as f:
        f.write(txt)
    print(f"[patch] Applied: {label}")


def main() -> None:
    work = os.environ.get("WINPLAY_RENPY_WORK") or os.path.join(tempfile.gettempdir(), "winplay_renpy_bundle")
    os.makedirs(work, exist_ok=True)

    rapt_zip = os.path.join(work, f"renpy-{RENPY_VERSION}-rapt.zip")
    sdk_tar = os.path.join(work, f"renpy-{RENPY_VERSION}-sdk.tar.bz2")
    download(RAPT_URL, rapt_zip)
    download(SDK_URL, sdk_tar)

    rapt_dir = os.path.join(work, "rapt_extracted")
    sdk_dir = os.path.join(work, "sdk_extracted")
    if not os.path.isdir(rapt_dir):
        print("[extract] RAPT zip...")
        with zipfile.ZipFile(rapt_zip, "r") as zf:
            zf.extractall(rapt_dir)
    if not os.path.isdir(sdk_dir):
        print("[extract] SDK tar.bz2...")
        with tarfile.open(sdk_tar, "r:bz2") as tf:
            tf.extractall(sdk_dir)

    # 1. Locate RAPT Java sources & arm64-v8a native .so libraries
    rapt_java_src = find_first_dir(
        rapt_dir,
        lambda dp, dns, fns: os.path.isfile(os.path.join(dp, "org", "renpy", "android", "PythonSDLActivity.java"))
    )
    assert rapt_java_src, "Could not locate PythonSDLActivity.java inside RAPT archive!"
    print(f"[found] RAPT Java src: {rapt_java_src}")

    arm64_so_dir = find_first_dir(
        rapt_dir,
        lambda dp, dns, fns: os.path.basename(dp) == "arm64-v8a" and any(fn.endswith(".so") for fn in fns)
    )
    assert arm64_so_dir, "Could not locate arm64-v8a native .so libraries inside RAPT archive!"
    print(f"[found] arm64-v8a .so dir: {arm64_so_dir}")

    # Copy RAPT Java sources into :renpy-native
    if os.path.isdir(JAVA_OUT):
        shutil.rmtree(JAVA_OUT)
    shutil.copytree(rapt_java_src, JAVA_OUT)

    # Keep RenPyFileProvider as a clean FileProvider subclass without requiring R.xml.file_paths
    fp_java = os.path.join(JAVA_OUT, "org", "renpy", "android", "RenPyFileProvider.java")
    with open(fp_java, "w", encoding="utf-8") as f:
        f.write(
            "package org.renpy.android;\n\n"
            "import androidx.core.content.FileProvider;\n\n"
            "public class RenPyFileProvider extends FileProvider {\n"
            "    public RenPyFileProvider() { super(); }\n"
            "}\n"
        )

    # Disable Play Store IAP & Play Asset Packs in Constants.java
    constants_java = os.path.join(JAVA_OUT, "org", "renpy", "android", "Constants.java")
    with open(constants_java, "w", encoding="utf-8") as f:
        f.write(
            "package org.renpy.android;\n\n"
            "public class Constants {\n"
            "    public static String store = \"none\";\n"
            "    public static String assetPacks[] = new String[0];\n"
            "}\n"
        )

    # Emit WinPlayRenPyBuildInfo.java with IS_BUNDLED = true
    build_info_java = os.path.join(JAVA_OUT, "org", "renpy", "android", "WinPlayRenPyBuildInfo.java")
    with open(build_info_java, "w", encoding="utf-8") as f:
        f.write(
            "package org.renpy.android;\n\n"
            "public final class WinPlayRenPyBuildInfo {\n"
            "    public static final boolean IS_BUNDLED = true;\n"
            f"    public static final String RENPY_VERSION = \"{RENPY_VERSION}\";\n"
            "    private WinPlayRenPyBuildInfo() {}\n"
            "}\n"
        )

    # Copy arm64-v8a .so files into :renpy-native/src/main/jniLibs/arm64-v8a
    if os.path.isdir(JNILIBS_OUT):
        shutil.rmtree(JNILIBS_OUT)
    os.makedirs(JNILIBS_OUT, exist_ok=True)
    so_count = 0
    for fn in sorted(os.listdir(arm64_so_dir)):
        if fn.endswith(".so"):
            src_so = os.path.join(arm64_so_dir, fn)
            dst_so = os.path.join(JNILIBS_OUT, fn)
            shutil.copy2(src_so, dst_so)
            so_count += 1
            print(f"  [jniLibs/arm64-v8a] {fn} ({os.path.getsize(dst_so) / (1024 * 1024):.2f} MB)")
    assert so_count > 0, "No .so files copied!"

    # 2. Build private.mp3 (tar.gz of renpy/ + lib/python3.12 + main.py)
    sdk_renpy_dir = find_first_dir(
        sdk_dir,
        lambda dp, dns, fns: os.path.basename(dp) == "renpy" and "bootstrap.py" in fns
    )
    assert sdk_renpy_dir, "Could not locate renpy/ in SDK!"
    sdk_root = os.path.dirname(sdk_renpy_dir)

    # Find RAPT Android Python packages (android/, jnius/) & SDK Python 3.12 stdlib
    rapt_android_pkg_parent = find_first_dir(
        rapt_dir,
        lambda dp, dns, fns: "android" in dns and os.path.isfile(os.path.join(dp, "android", "apk.py"))
    )
    rapt_pylib_dir = rapt_android_pkg_parent or find_first_dir(
        rapt_dir,
        lambda dp, dns, fns: os.path.basename(dp).startswith("python3.") and ("android" in dns or "jnius" in dns or "os.py" in fns or "os.pyc" in fns)
    )
    sdk_pylib_dir = find_first_dir(
        sdk_root,
        lambda dp, dns, fns: os.path.basename(dp).startswith("python3.") and ("os.py" in fns or "os.pyc" in fns or "encodings" in dns)
    )
    print(f"[found] RAPT android/jnius pylib: {rapt_pylib_dir}")
    print(f"[found] SDK pylib:                {sdk_pylib_dir}")

    private_stage = os.path.join(work, "private_stage")
    if os.path.isdir(private_stage):
        shutil.rmtree(private_stage)
    os.makedirs(private_stage, exist_ok=True)

    # Copy renpy/ engine (pure Python + common/, skip desktop .so/.pyd/.dll)
    dst_renpy = os.path.join(private_stage, "renpy")
    shutil.copytree(
        sdk_renpy_dir,
        dst_renpy,
        ignore=shutil.ignore_patterns("*.pyd", "*.dll", "*.dylib", "*.so", "__pycache__", "*.pyo")
    )

    # Patch renpy/loader.py & renpy/bootstrap.py so on-device external game folders load cleanly
    patch_file(
        os.path.join(dst_renpy, "loader.py"),
        "    if renpy.config.renpy_base == renpy.config.basedir:",
        "    if renpy.config.renpy_base == renpy.config.basedir and not os.environ.get('RENPY_PROJECT_GAME_DIR'):",
        "loader.py RENPY_PROJECT_GAME_DIR guard"
    )
    patch_file(
        os.path.join(dst_renpy, "bootstrap.py"),
        "                renpy.config.basedir = basedir\n",
        "                renpy.config.basedir = os.path.abspath(getattr(renpy.game.args, 'basedir', None) or basedir)\n",
        "bootstrap.py args.basedir support"
    )

    # Copy Python 3.12 stdlib + android/jnius packages
    dst_pylib = os.path.join(private_stage, "lib", "python3.12")
    os.makedirs(dst_pylib, exist_ok=True)
    for src_py in (sdk_pylib_dir, rapt_pylib_dir):
        if src_py and os.path.isdir(src_py):
            shutil.copytree(
                src_py,
                dst_pylib,
                dirs_exist_ok=True,
                ignore=shutil.ignore_patterns("*.pyd", "*.dll", "*.dylib", "*.so", "test", "tests", "idlelib", "tkinter", "turtledemo", "ensurepip")
            )

    # Write WinPlay custom main.py bootstrap
    with open(os.path.join(private_stage, "main.py"), "w", encoding="utf-8") as f:
        f.write(WINPLAY_MAIN_PY)

    # Pack private.mp3 (gzipped tar archive read by RAPT AssetExtract)
    os.makedirs(ASSETS_OUT, exist_ok=True)
    private_mp3 = os.path.join(ASSETS_OUT, "private.mp3")
    print(f"[pack] Creating {private_mp3} ...")
    with tarfile.open(private_mp3, "w:gz", compresslevel=6) as tf:
        for entry in sorted(os.listdir(private_stage)):
            tf.add(os.path.join(private_stage, entry), arcname=entry)
    print(f"[ok] private.mp3 ({os.path.getsize(private_mp3) / (1024 * 1024):.2f} MB)")

    # Write private_version resource string required by RAPT ResourceManager
    os.makedirs(RES_VALUES_OUT, exist_ok=True)
    with open(os.path.join(RES_VALUES_OUT, "renpy_version.xml"), "w", encoding="utf-8") as f:
        f.write(
            '<?xml version="1.0" encoding="utf-8"?>\n'
            '<resources>\n'
            f'    <string name="private_version">{RENPY_VERSION}-winplay</string>\n'
            '</resources>\n'
        )

    print("[DONE] Official open-source Ren'Py 8.6.1 ARM64 native engine bundled into :renpy-native!")


if __name__ == "__main__":
    main()
