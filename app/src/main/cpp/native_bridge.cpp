#include <jni.h>
#include <android/log.h>
#include <climits>
#include "sprite/wil_parser.h"

namespace {
WilParser gParser;
}
extern "C" JNIEXPORT jint JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeVersion(JNIEnv*, jobject) { return 2; }

extern "C" JNIEXPORT jboolean JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeOpenWilFd(
        JNIEnv* env, jobject, jint fd, jlong wilLength, jlongArray offsetsArray) {
    if (fd < 0 || wilLength <= 0 || offsetsArray == nullptr) return JNI_FALSE;
    const jsize count = env->GetArrayLength(offsetsArray);
    if (count <= 0) return JNI_FALSE;
    jlong* values = env->GetLongArrayElements(offsetsArray, nullptr);
    if (!values) return JNI_FALSE;
    std::vector<uint64_t> offsets;
    offsets.reserve(static_cast<size_t>(count));
    for (jsize i = 0; i < count; ++i) {
        if (values[i] < 0) {
            env->ReleaseLongArrayElements(offsetsArray, values, JNI_ABORT);
            return JNI_FALSE;
        }
        offsets.push_back(static_cast<uint64_t>(values[i]));
    }
    env->ReleaseLongArrayElements(offsetsArray, values, JNI_ABORT);
    std::string error;
    const bool ok = gParser.openFd(fd, static_cast<uint64_t>(wilLength), offsets, &error);
    if (!ok) __android_log_print(ANDROID_LOG_WARN, "WIL", "%s", error.c_str());
    return ok ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeFrameCount(JNIEnv*, jobject) {
    return static_cast<jint>(gParser.frameCount());
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeDecodeIndexedFrame(
        JNIEnv* env, jobject, jint index) {
    if (index < 0) return nullptr;
    WilDecodedFrame frame;
    std::string error;
    if (!gParser.decodeIndexedFrame(static_cast<size_t>(index), &frame, &error)) {
        __android_log_print(ANDROID_LOG_WARN, "WIL", "frame %d skipped: %s", index, error.c_str());
        return nullptr;
    }
    const uint64_t total = 16ULL + frame.indices.size();
    if (total > static_cast<uint64_t>(INT_MAX)) return nullptr;
    jbyteArray result = env->NewByteArray(static_cast<jsize>(total));
    if (!result) return nullptr;
    jint meta[4] = {frame.width, frame.height, frame.hotX, frame.hotY};
    env->SetByteArrayRegion(result, 0, 16, reinterpret_cast<const jbyte*>(meta));
    if (!frame.indices.empty()) {
        env->SetByteArrayRegion(result, 16, static_cast<jsize>(frame.indices.size()),
                                reinterpret_cast<const jbyte*>(frame.indices.data()));
    }
    return result;
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativePaletteBgra(JNIEnv* env, jobject) {
    if (!gParser.isOpen() || !gParser.palette()) return nullptr;
    jbyteArray result = env->NewByteArray(1024);
    if (!result) return nullptr;
    env->SetByteArrayRegion(result, 0, 1024,
                            reinterpret_cast<const jbyte*>(gParser.palette()));
    return result;
}
