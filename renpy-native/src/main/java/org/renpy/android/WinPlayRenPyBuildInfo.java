package org.renpy.android;

/**
 * Overwritten at CI build time by scripts/bundle_renpy_native.py when the
 * official open-source Ren'Py 8.6.1 ARM64 RAPT runtime is embedded inside WinPlay.
 */
public final class WinPlayRenPyBuildInfo {
    public static final boolean IS_BUNDLED = false;
    public static final String RENPY_VERSION = "8.6.1";
    private WinPlayRenPyBuildInfo() {}
}
