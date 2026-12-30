package com.vertex.shooter.engine;

import android.opengl.GLSurfaceView;
import javax.microedition.khronos.egl.EGL10;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.egl.EGLDisplay;

/** Pide suavizado de bordes (MSAA 4x) y, si el teléfono no lo ofrece, una superficie normal. */
final class SmoothConfig implements GLSurfaceView.EGLConfigChooser {
    private static final int ES3_BIT = 0x40;

    @Override
    public EGLConfig chooseConfig(EGL10 egl, EGLDisplay display) {
        for (int samples : new int[]{4, 2, 0}) {
            int[] spec = {
                    EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_DEPTH_SIZE, 24, EGL10.EGL_RENDERABLE_TYPE, ES3_BIT,
                    EGL10.EGL_SAMPLE_BUFFERS, samples > 0 ? 1 : 0, EGL10.EGL_SAMPLES, samples,
                    EGL10.EGL_NONE};
            EGLConfig[] out = new EGLConfig[1];
            int[] count = new int[1];
            if (egl.eglChooseConfig(display, spec, out, 1, count) && count[0] > 0) return out[0];
        }
        int[] spec = {EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_RENDERABLE_TYPE, ES3_BIT, EGL10.EGL_NONE};
        EGLConfig[] out = new EGLConfig[1];
        int[] count = new int[1];
        if (egl.eglChooseConfig(display, spec, out, 1, count) && count[0] > 0) return out[0];
        throw new IllegalStateException("Sin configuración OpenGL ES 3");
    }
}
