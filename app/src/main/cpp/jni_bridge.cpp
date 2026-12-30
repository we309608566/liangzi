#include <jni.h>
#include "wil_decoder.h"
#include <string>

extern "C" JNIEXPORT jint JNICALL
Java_com_ybmir2_preview_index_NativeDecoder_nativeDetectVariant(
        JNIEnv* env, jobject, jstring path) {
    if (path == nullptr) return static_cast<jint>(WilVariant::Unknown);
    const char* chars = env->GetStringUTFChars(path, nullptr);
    if (chars == nullptr) return static_cast<jint>(WilVariant::Unknown);
    const std::string nativePath(chars);
    env->ReleaseStringUTFChars(path, chars);
    return static_cast<jint>(WilDecoder::detectVariant(nativePath));
}
