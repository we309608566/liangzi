#include <jni.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <EGL/egl.h>
#include <swappy/swappyGL.h>

namespace {
ANativeWindow* g_swappyWindow = nullptr;
bool g_swappyInitialized = false;
}

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM*, void*) {
    return JNI_VERSION_1_6;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_mir2_preview_SwappyFrameView_nativeInitSwappy(
        JNIEnv* env, jobject, jobject activity, jobject surface) {
    if (!g_swappyInitialized) {
        g_swappyInitialized = SwappyGL_init(env, activity);
    }
    ANativeWindow* window = ANativeWindow_fromSurface(env, surface);
    if (window == nullptr) return JNI_FALSE;

    if (g_swappyWindow != nullptr) {
        ANativeWindow_release(g_swappyWindow);
    }
    g_swappyWindow = window;
    if (g_swappyInitialized) {
        SwappyGL_setWindow(g_swappyWindow);
        return SwappyGL_isEnabled() ? JNI_TRUE : JNI_FALSE;
    }
    return JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_mir2_preview_SwappyFrameView_nativeSwap(JNIEnv*, jobject) {
    const EGLDisplay display = eglGetCurrentDisplay();
    const EGLSurface surface = eglGetCurrentSurface(EGL_DRAW);
    if (display == EGL_NO_DISPLAY || surface == EGL_NO_SURFACE) return JNI_FALSE;

    if (g_swappyInitialized && SwappyGL_isEnabled()) {
        return SwappyGL_swap(display, surface) ? JNI_TRUE : JNI_FALSE;
    }
    return eglSwapBuffers(display, surface) == EGL_TRUE ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_mir2_preview_SwappyFrameView_nativeDestroySwappy(JNIEnv*, jobject) {
    if (g_swappyInitialized) {
        SwappyGL_destroy();
        g_swappyInitialized = false;
    }
    if (g_swappyWindow != nullptr) {
        ANativeWindow_release(g_swappyWindow);
        g_swappyWindow = nullptr;
    }
}
