package org.renpy.android;

import android.app.Activity;
import android.os.Bundle;

/**
 * Lightweight compile-time stub for local development without RAPT binaries.
 * Replaced automatically by scripts/bundle_renpy_native.py with official
 * Ren'Py 8.6.1 PythonSDLActivity + SDLActivity + librenpython.so in CI.
 */
public class PythonSDLActivity extends Activity {
    public static PythonSDLActivity mActivity = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mActivity = this;
    }

    public void nativeSetEnv(String variable, String value) {
        // Implemented by native librenpython.so when bundled.
    }

    public void preparePython() {
        // Replaced by official Ren'Py 8.6.1 PythonSDLActivity in CI.
    }
}
