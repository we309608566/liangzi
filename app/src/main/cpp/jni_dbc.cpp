#include <jni.h>
#include <string>
#include "dbc_loader.h"

namespace {
jstring NewDatabaseJsonString(JNIEnv* env, const std::string& bytes) {
    // On Android the native Paradox reader deliberately keeps Alpha field
    // bytes untouched. Decode the complete JSON byte stream with the table's
    // legacy GBK-compatible charset so ASCII JSON syntax remains unchanged
    // while Chinese field values become valid UTF-16 Java characters.
    jclass stringClass = env->FindClass("java/lang/String");
    if (stringClass == nullptr) return nullptr;
    jmethodID constructor = env->GetMethodID(stringClass, "<init>", "([BLjava/lang/String;)V");
    if (constructor == nullptr) return nullptr;
    jbyteArray byteArray = env->NewByteArray(static_cast<jsize>(bytes.size()));
    if (byteArray == nullptr) return nullptr;
    env->SetByteArrayRegion(byteArray, 0, static_cast<jsize>(bytes.size()),
                            reinterpret_cast<const jbyte*>(bytes.data()));
    jstring charset = env->NewStringUTF("GBK");
    if (charset == nullptr) return nullptr;
    return static_cast<jstring>(env->NewObject(stringClass, constructor, byteArray, charset));
}
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_ybmir2_preview_dbc_DbcJniWrapper_nativeLoadDbf(
    JNIEnv* env, jobject, jstring path, jint kind) {
    if (path == nullptr) {
        return env->NewStringUTF("{\\"rows\\":[],\\"error\\":\\"empty path\\"}");
    }
    const char* utfPath = env->GetStringUTFChars(path, nullptr);
    if (utfPath == nullptr) {
        return env->NewStringUTF("{\\"rows\\":[],\\"error\\":\\"path conversion failed\\"}");
    }
    const auto tableKind = kind == 1 ? DbcTableKind::Magic : DbcTableKind::Monster;
    const std::string result = LoadDbcTableJson(utfPath, tableKind);
    env->ReleaseStringUTFChars(path, utfPath);
    jstring decoded = NewDatabaseJsonString(env, result);
    if (decoded != nullptr) return decoded;
    if (env->ExceptionCheck()) env->ExceptionClear();
    return env->NewStringUTF("{\\"rows\\":[],\\"error\\":\\"database text decoding failed\\"}");
}
