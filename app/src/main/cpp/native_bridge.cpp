#include <jni.h>
#include <android/log.h>
#include <mutex>
#include <algorithm>
#include <vector>
#include <utility>
#include <string>
#include <memory>
#include <unordered_map>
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
std::unordered_map<uint32_t, std::unique_ptr<ybmir2::WilParser>> libraryParsers;
ybmir2::WilParser* parserFor(uint32_t libraryId) {
    if (libraryId == 0u) return &parser;
    const auto it = libraryParsers.find(libraryId);
    return it == libraryParsers.end() ? nullptr : it->second.get();
}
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
    std::vector<uint32_t> pinnedFrames;
    {
        std::lock_guard<std::mutex> lock(parserMutex);
        for (jsize i = 0; ok && i < count; ++i) {
            if (indices[i] < 0) { ok = false; break; }
            const uint32_t index = static_cast<uint32_t>(indices[i]);
            bool prepared = false;
            if (canvas.hasCachedFrame(index)) {
                // Reuse and pin a texture already owned by an overlapping group.
                ybmir2::DecodedSprite unused;
                prepared = canvas.preloadFrame(index, unused);
            } else {
                ybmir2::DecodedSprite sprite;
                prepared = parser.decodeFrame(index, sprite) && canvas.preloadFrame(index, sprite);
            }
            if (!prepared) { ok = false; break; }
            pinnedFrames.push_back(index);
        }
        // Roll back only references acquired by this attempt. Never decrement
        // pins owned by an overlapping group whose frames were not reached.
        if (!ok) {
            for (const uint32_t index : pinnedFrames) canvas.releaseFrame(index);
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
            command.sortY = command.offsetY;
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

extern "C" JNIEXPORT jboolean JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeOpenLibrary(JNIEnv* env, jclass, jint libraryId, jstring wil, jstring wix) {
    if (libraryId <= 0 || !wil || !wix) return JNI_FALSE;
    const char* w = env->GetStringUTFChars(wil, nullptr);
    const char* x = env->GetStringUTFChars(wix, nullptr);
    if (!w || !x) { if (w) env->ReleaseStringUTFChars(wil, w); if (x) env->ReleaseStringUTFChars(wix, x); return JNI_FALSE; }
    std::lock_guard<std::mutex> lock(parserMutex);
    auto candidate = std::make_unique<ybmir2::WilParser>();
    bool ok = candidate->open(w, x);
    if (ok && libraryParsers.find(static_cast<uint32_t>(libraryId)) == libraryParsers.end()) {
        libraryParsers[static_cast<uint32_t>(libraryId)] = std::move(candidate);
    } else if (ok) {
        LOGE("WIL library id %d is already open; release its GL textures and close it before reuse", libraryId);
        ok = false;
    }
    else LOGE("WIL library %d open failed: %s", libraryId, candidate->error().c_str());
    env->ReleaseStringUTFChars(wil, w); env->ReleaseStringUTFChars(wix, x);
    return ok ? JNI_TRUE : JNI_FALSE;
}
extern "C" JNIEXPORT jint JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeLibraryImageCount(JNIEnv*, jclass, jint libraryId) {
    if (libraryId < 0) return 0;
    std::lock_guard<std::mutex> lock(parserMutex);
    auto* selected = parserFor(static_cast<uint32_t>(libraryId));
    return selected ? static_cast<jint>(selected->imageCount()) : 0;
}
extern "C" JNIEXPORT void JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeCloseLibrary(JNIEnv*, jclass, jint libraryId) {
    if (libraryId <= 0) return;
    std::lock_guard<std::mutex> lock(parserMutex);
    const auto it = libraryParsers.find(static_cast<uint32_t>(libraryId));
    if (it == libraryParsers.end()) return;
    // Parser lifetime is independent from GL texture lifetime. This method may run off the GL thread.
    libraryParsers.erase(it);
}
extern "C" JNIEXPORT void JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeReleaseLibraryTextures(JNIEnv*, jclass, jint libraryId) {
    if (libraryId <= 0) return;
    // Must be invoked on the GLSurfaceView renderer thread with its EGL context current.
    std::lock_guard<std::mutex> lock(parserMutex);
    canvas.releaseLibrary(static_cast<uint32_t>(libraryId));
}
extern "C" JNIEXPORT jboolean JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativePreloadLibraryFrames(JNIEnv* env, jclass, jint libraryId, jintArray frames) {
    if (libraryId < 0 || !frames) return JNI_FALSE;
    const jsize count = env->GetArrayLength(frames);
    jint* indices = env->GetIntArrayElements(frames, nullptr);
    if (!indices) return JNI_FALSE;
    bool ok = true;
    std::vector<uint32_t> pinnedFrames;
    {
        std::lock_guard<std::mutex> lock(parserMutex);
        auto* selected = parserFor(static_cast<uint32_t>(libraryId));
        if (!selected) ok = false;
        for (jsize i = 0; ok && i < count; ++i) {
            if (indices[i] < 0) { ok = false; break; }
            const uint32_t frame = static_cast<uint32_t>(indices[i]);
            bool prepared = false;
            if (canvas.hasCachedLibraryFrame(static_cast<uint32_t>(libraryId), frame)) {
                ybmir2::DecodedSprite unused;
                prepared = canvas.preloadLibraryFrame(static_cast<uint32_t>(libraryId), frame, unused);
            } else {
                ybmir2::DecodedSprite sprite;
                prepared = selected->decodeFrame(frame, sprite) &&
                    canvas.preloadLibraryFrame(static_cast<uint32_t>(libraryId), frame, sprite);
            }
            if (!prepared) { ok = false; break; }
            pinnedFrames.push_back(frame);
        }
        if (!ok) for (const uint32_t frame : pinnedFrames)
            canvas.releaseLibraryFrame(static_cast<uint32_t>(libraryId), frame);
    }
    env->ReleaseIntArrayElements(frames, indices, JNI_ABORT);
    return ok ? JNI_TRUE : JNI_FALSE;
}
extern "C" JNIEXPORT void JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeReleaseLibraryFrames(JNIEnv* env, jclass, jint libraryId, jintArray frames) {
    if (libraryId < 0 || !frames) return;
    const jsize count = env->GetArrayLength(frames);
    jint* indices = env->GetIntArrayElements(frames, nullptr);
    if (!indices) return;
    {
        std::lock_guard<std::mutex> lock(parserMutex);
        for (jsize i = 0; i < count; ++i)
            if (indices[i] >= 0) canvas.releaseLibraryFrame(static_cast<uint32_t>(libraryId), static_cast<uint32_t>(indices[i]));
    }
    env->ReleaseIntArrayElements(frames, indices, JNI_ABORT);
}
extern "C" JNIEXPORT jboolean JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeRenderLibraryScene(JNIEnv* env, jclass, jintArray libraryIds, jintArray frameIndices, jfloatArray offsetsXY, jfloat anchorX, jfloat anchorY) {
    if (!libraryIds || !frameIndices || !offsetsXY) return JNI_FALSE;
    const jsize count = env->GetArrayLength(frameIndices);
    if (env->GetArrayLength(libraryIds) != count || env->GetArrayLength(offsetsXY) != count * 2) return JNI_FALSE;
    jint* libs = env->GetIntArrayElements(libraryIds, nullptr);
    jint* frames = env->GetIntArrayElements(frameIndices, nullptr);
    jfloat* offsets = env->GetFloatArrayElements(offsetsXY, nullptr);
    if (!libs || !frames || !offsets) {
        if (libs) env->ReleaseIntArrayElements(libraryIds, libs, JNI_ABORT);
        if (frames) env->ReleaseIntArrayElements(frameIndices, frames, JNI_ABORT);
        if (offsets) env->ReleaseFloatArrayElements(offsetsXY, offsets, JNI_ABORT);
        return JNI_FALSE;
    }
    bool ok = true;
    {
        std::lock_guard<std::mutex> lock(parserMutex);
        std::vector<ybmir2::SpriteDrawCommand> commands;
        commands.reserve(static_cast<size_t>(count));
        for (jsize i = 0; i < count; ++i) {
            if (libs[i] < 0 || frames[i] < 0) { ok = false; continue; }
            auto* selected = parserFor(static_cast<uint32_t>(libs[i]));
            if (!selected) { ok = false; continue; }
            ybmir2::SpriteDrawCommand command;
            command.libraryId = static_cast<uint32_t>(libs[i]);
            command.frameIndex = static_cast<uint32_t>(frames[i]);
            command.offsetX = offsets[i * 2];
            command.offsetY = offsets[i * 2 + 1];
            // All parts in this call belong to one Hum actor: preserve WORDER insertion order.
            command.sortY = anchorY;
            command.useCachedTexture = canvas.hasCachedLibraryFrame(command.libraryId, command.frameIndex);
            if (!command.useCachedTexture && !selected->decodeFrame(command.frameIndex, command.sprite)) { ok = false; continue; }
            commands.emplace_back(std::move(command));
        }
        canvas.renderScene(commands, anchorX, anchorY);
    }
    env->ReleaseIntArrayElements(libraryIds, libs, JNI_ABORT);
    env->ReleaseIntArrayElements(frameIndices, frames, JNI_ABORT);
    env->ReleaseFloatArrayElements(offsetsXY, offsets, JNI_ABORT);
    return ok ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeRenderMagicScene(
    JNIEnv* env, jclass, jintArray libraryIds, jintArray frameIndices,
    jfloatArray offsetsXY, jfloat anchorX, jfloat anchorY) {
    if (!libraryIds || !frameIndices || !offsetsXY) return JNI_FALSE;
    const jsize count = env->GetArrayLength(frameIndices);
    if (env->GetArrayLength(libraryIds) != count || env->GetArrayLength(offsetsXY) != count * 2)
        return JNI_FALSE;
    jint* libs = env->GetIntArrayElements(libraryIds, nullptr);
    jint* frames = env->GetIntArrayElements(frameIndices, nullptr);
    jfloat* offsets = env->GetFloatArrayElements(offsetsXY, nullptr);
    if (!libs || !frames || !offsets) {
        if (libs) env->ReleaseIntArrayElements(libraryIds, libs, JNI_ABORT);
        if (frames) env->ReleaseIntArrayElements(frameIndices, frames, JNI_ABORT);
        if (offsets) env->ReleaseFloatArrayElements(offsetsXY, offsets, JNI_ABORT);
        return JNI_FALSE;
    }
    bool ok = true;
    {
        std::lock_guard<std::mutex> lock(parserMutex);
        std::vector<ybmir2::SpriteDrawCommand> commands;
        commands.reserve(static_cast<size_t>(count));
        for (jsize i = 0; i < count; ++i) {
            if (libs[i] <= 0 || frames[i] < 0) { ok = false; continue; }
            auto* selected = parserFor(static_cast<uint32_t>(libs[i]));
            if (!selected) { ok = false; continue; }
            ybmir2::SpriteDrawCommand command;
            command.libraryId = static_cast<uint32_t>(libs[i]);
            command.frameIndex = static_cast<uint32_t>(frames[i]);
            command.offsetX = offsets[i * 2];
            command.offsetY = offsets[i * 2 + 1];
            // Kotlin has already ordered Magic by layer, then world Y, then X.
            // A monotonically increasing sort key preserves that exact order.
            command.sortY = static_cast<float>(i);
            command.useCachedTexture = canvas.hasCachedLibraryFrame(command.libraryId, command.frameIndex);
            if (!command.useCachedTexture &&
                !selected->decodeFrame(command.frameIndex, command.sprite)) {
                ok = false;
                continue;
            }
            commands.emplace_back(std::move(command));
        }
        // Independent Magic pass: retain the actor pass already drawn this frame.
        canvas.renderScene(commands, anchorX, anchorY, false);
    }
    env->ReleaseIntArrayElements(libraryIds, libs, JNI_ABORT);
    env->ReleaseIntArrayElements(frameIndices, frames, JNI_ABORT);
    env->ReleaseFloatArrayElements(offsetsXY, offsets, JNI_ABORT);
    return ok ? JNI_TRUE : JNI_FALSE;
}


extern "C" JNIEXPORT jboolean JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeRenderCombinedScene(
    JNIEnv* env, jclass, jintArray libraryIds, jintArray frameIndices,
    jfloatArray offsetsXY, jintArray layerOrders, jfloatArray sortYs,
    jfloat anchorX, jfloat anchorY) {
    if (!libraryIds || !frameIndices || !offsetsXY || !layerOrders || !sortYs) return JNI_FALSE;
    const jsize count = env->GetArrayLength(frameIndices);
    if (env->GetArrayLength(libraryIds) != count ||
        env->GetArrayLength(offsetsXY) != count * 2 ||
        env->GetArrayLength(layerOrders) != count ||
        env->GetArrayLength(sortYs) != count) return JNI_FALSE;
    jint* libs = env->GetIntArrayElements(libraryIds, nullptr);
    jint* frames = env->GetIntArrayElements(frameIndices, nullptr);
    jfloat* offsets = env->GetFloatArrayElements(offsetsXY, nullptr);
    jint* layers = env->GetIntArrayElements(layerOrders, nullptr);
    jfloat* ys = env->GetFloatArrayElements(sortYs, nullptr);
    if (!libs || !frames || !offsets || !layers || !ys) {
        if (libs) env->ReleaseIntArrayElements(libraryIds, libs, JNI_ABORT);
        if (frames) env->ReleaseIntArrayElements(frameIndices, frames, JNI_ABORT);
        if (offsets) env->ReleaseFloatArrayElements(offsetsXY, offsets, JNI_ABORT);
        if (layers) env->ReleaseIntArrayElements(layerOrders, layers, JNI_ABORT);
        if (ys) env->ReleaseFloatArrayElements(sortYs, ys, JNI_ABORT);
        return JNI_FALSE;
    }
    bool ok = true;
    {
        std::lock_guard<std::mutex> lock(parserMutex);
        std::vector<ybmir2::SpriteDrawCommand> commands;
        commands.reserve(static_cast<size_t>(count));
        for (jsize i = 0; i < count; ++i) {
            if (libs[i] <= 0 || frames[i] < 0) { ok = false; continue; }
            auto* selected = parserFor(static_cast<uint32_t>(libs[i]));
            if (!selected) { ok = false; continue; }
            ybmir2::SpriteDrawCommand command;
            command.libraryId = static_cast<uint32_t>(libs[i]);
            command.frameIndex = static_cast<uint32_t>(frames[i]);
            command.offsetX = offsets[i * 2];
            command.offsetY = offsets[i * 2 + 1];
            command.layerOrder = layers[i];
            command.sortY = ys[i];
            command.useCachedTexture = canvas.hasCachedLibraryFrame(command.libraryId, command.frameIndex);
            if (!command.useCachedTexture &&
                !selected->decodeFrame(command.frameIndex, command.sprite)) {
                ok = false;
                continue;
            }
            commands.emplace_back(std::move(command));
        }
        // One ordered scene submission: Hum parts and independent Magic sprites
        // share the same layer/Y painter pass without entering Hum spell runtime.
        canvas.renderScene(commands, anchorX, anchorY);
    }
    env->ReleaseIntArrayElements(libraryIds, libs, JNI_ABORT);
    env->ReleaseIntArrayElements(frameIndices, frames, JNI_ABORT);
    env->ReleaseFloatArrayElements(offsetsXY, offsets, JNI_ABORT);
    env->ReleaseIntArrayElements(layerOrders, layers, JNI_ABORT);
    env->ReleaseFloatArrayElements(sortYs, ys, JNI_ABORT);
    return ok ? JNI_TRUE : JNI_FALSE;
}
