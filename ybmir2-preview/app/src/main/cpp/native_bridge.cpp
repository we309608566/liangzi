#include <jni.h>
#include <android/log.h>
#include <mutex>
#include <algorithm>
#include <vector>
#include <utility>
#include <string>
#include "sprite/wil_parser.h"
#include "render/mir_canvas.h"
#define LOG_TAG "YBMir2Preview"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
namespace {
ybmir2::WilParser parser;
ybmir2::MirCanvas canvas;
std::mutex parserMutex;
ybmir2::DecodedSprite currentSprite;
uint32_t currentIndex = UINT32_MAX;
}
extern "C" JNIEXPORT jboolean JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeOpen(JNIEnv* env, jclass, jstring wil, jstring wix) {
    const char* w = env->GetStringUTFChars(wil, nullptr);
    const char* x = env->GetStringUTFChars(wix, nullptr);
    if (!w || !x) { if (w) env->ReleaseStringUTFChars(wil, w); if (x) env->ReleaseStringUTFChars(wix, x); return JNI_FALSE; }
    std::lock_guard<std::mutex> lock(parserMutex);
    const bool ok = parser.open(w, x);
    currentIndex = UINT32_MAX; currentSprite = {};
    if (!ok) LOGE("WIL open failed: %s", parser.error().c_str());
    env->ReleaseStringUTFChars(wil, w); env->ReleaseStringUTFChars(wix, x);
    return ok ? JNI_TRUE : JNI_FALSE;
}
extern "C" JNIEXPORT jint JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeImageCount(JNIEnv*, jclass) {
    std::lock_guard<std::mutex> lock(parserMutex);
    return static_cast<jint>(parser.imageCount());
}
extern "C" JNIEXPORT jstring JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeLastError(JNIEnv* env, jclass) {
    std::lock_guard<std::mutex> lock(parserMutex);
    return env->NewStringUTF(parser.error().c_str());
}
extern "C" JNIEXPORT jboolean JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativePreloadFrames(JNIEnv* env, jclass, jintArray frames) {
    if (!frames) return JNI_FALSE;
    const jsize count = env->GetArrayLength(frames);
    jint* indices = env->GetIntArrayElements(frames, nullptr);
    if (!indices) return JNI_FALSE;
    bool ok = true;
    {
        std::lock_guard<std::mutex> lock(parserMutex);
        for (jsize i = 0; i < count; ++i) {
            if (indices[i] < 0) { ok = false; continue; }
            const uint32_t index = static_cast<uint32_t>(indices[i]);
            if (canvas.hasCachedFrame(index)) {
                // Reuse and pin a texture already owned by an overlapping group.
                ybmir2::DecodedSprite unused;
                if (!canvas.preloadFrame(index, unused)) ok = false;
            } else {
                ybmir2::DecodedSprite sprite;
                if (!parser.decodeFrame(index, sprite) || !canvas.preloadFrame(index, sprite)) ok = false;
            }
        }
        // A group is admitted to GroupWindowCache only when every frame was
        // prepared. Roll back partial uploads so failed groups cannot leak.
        if (!ok) {
            for (jsize i = 0; i < count; ++i) {
                if (indices[i] >= 0) canvas.releaseFrame(static_cast<uint32_t>(indices[i]));
            }
        }
    }
    env->ReleaseIntArrayElements(frames, indices, JNI_ABORT);
    return ok ? JNI_TRUE : JNI_FALSE;
}
extern "C" JNIEXPORT void JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeReleaseFrames(JNIEnv* env, jclass, jintArray frames) {
    if (!frames) return;
    const jsize count = env->GetArrayLength(frames);
    jint* indices = env->GetIntArrayElements(frames, nullptr);
    if (!indices) return;
    {
        std::lock_guard<std::mutex> lock(parserMutex);
        for (jsize i = 0; i < count; ++i) {
            if (indices[i] >= 0) canvas.releaseFrame(static_cast<uint32_t>(indices[i]));
        }
    }
    env->ReleaseIntArrayElements(frames, indices, JNI_ABORT);
}
extern "C" JNIEXPORT jboolean JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeDecodeAndRender(JNIEnv*, jclass, jint index, jfloat x, jfloat y) {
    if (index < 0) return JNI_FALSE;
    std::lock_guard<std::mutex> lock(parserMutex);
    if (canvas.hasCachedFrame(static_cast<uint32_t>(index))) {
        currentIndex = UINT32_MAX;
        currentSprite = {};
        canvas.renderCached(static_cast<uint32_t>(index), x, y);
        return JNI_TRUE;
    }
    if (currentIndex != static_cast<uint32_t>(index)) {
        if (!parser.decodeFrame(static_cast<uint32_t>(index), currentSprite)) {
            canvas.render(UINT32_MAX, {}, 0, 0);
            return JNI_FALSE;
        }
        currentIndex = static_cast<uint32_t>(index);
    }
    canvas.render(currentIndex, currentSprite, x, y);
    return JNI_TRUE;
}
extern "C" JNIEXPORT jboolean JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeRenderScene(
    JNIEnv* env, jclass, jintArray frameIndices, jfloatArray offsetsXY, jfloat anchorX, jfloat anchorY) {
    if (!frameIndices || !offsetsXY) return JNI_FALSE;
    const jsize count = env->GetArrayLength(frameIndices);
    if (env->GetArrayLength(offsetsXY) != count * 2) return JNI_FALSE;
    jint* indices = env->GetIntArrayElements(frameIndices, nullptr);
    jfloat* offsets = env->GetFloatArrayElements(offsetsXY, nullptr);
    if (!indices || !offsets) {
        if (indices) env->ReleaseIntArrayElements(frameIndices, indices, JNI_ABORT);
        if (offsets) env->ReleaseFloatArrayElements(offsetsXY, offsets, JNI_ABORT);
        return JNI_FALSE;
    }
    bool ok = true;
    {
        std::lock_guard<std::mutex> lock(parserMutex);
        std::vector<ybmir2::SpriteDrawCommand> commands;
        commands.reserve(static_cast<size_t>(count));
        for (jsize i = 0; i < count; ++i) {
            if (indices[i] < 0) { ok = false; continue; }
            ybmir2::SpriteDrawCommand command;
            command.frameIndex = static_cast<uint32_t>(indices[i]);
            command.offsetX = offsets[i * 2];
            command.offsetY = offsets[i * 2 + 1];
            command.useCachedTexture = canvas.hasCachedFrame(command.frameIndex);
            if (!command.useCachedTexture &&
                !parser.decodeFrame(command.frameIndex, command.sprite)) {
                ok = false;
                continue;
            }
            commands.emplace_back(std::move(command));
        }
        canvas.renderScene(commands, anchorX, anchorY);
    }
    env->ReleaseIntArrayElements(frameIndices, indices, JNI_ABORT);
    env->ReleaseFloatArrayElements(offsetsXY, offsets, JNI_ABORT);
    return ok ? JNI_TRUE : JNI_FALSE;
}
extern "C" JNIEXPORT void JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeSurfaceCreated(JNIEnv*, jclass) {
    std::lock_guard<std::mutex> lock(parserMutex);
    canvas.release();
    if (!canvas.setup()) LOGE("OpenGL renderer initialization failed");
    currentIndex = UINT32_MAX;
}
extern "C" JNIEXPORT void JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeSurfaceChanged(JNIEnv*, jclass, jint w, jint h) {
    std::lock_guard<std::mutex> lock(parserMutex);
    canvas.resize(w, h);
}
extern "C" JNIEXPORT void JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeResetTextures(JNIEnv*, jclass) {
    std::lock_guard<std::mutex> lock(parserMutex);
    canvas.clearTextures();
}
extern "C" JNIEXPORT void JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeClear(JNIEnv*, jclass) {
    std::lock_guard<std::mutex> lock(parserMutex);
    canvas.render(UINT32_MAX, {}, 0, 0);
}
