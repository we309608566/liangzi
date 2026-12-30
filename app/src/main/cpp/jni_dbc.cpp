#include <jni.h>
#include "dbc_loader.h"

extern "C" JNIEXPORT jstring JNICALL
Java_com_ybmir2_preview_dbc_DbcJniWrapper_nativeLoadDbf(
    JNIEnv* env, jobject, jstring path, jint kind) {
    if (path == nullptr) {
        return env->NewStringUTF("{\"rows\":[],\"error\":\"empty path\"}");
    }
    const char* utfPath = env->GetStringUTFChars(path, nullptr);
    if (utfPath == nullptr) {
        return env->NewStringUTF("{\"rows\":[],\"error\":\"path conversion failed\"}");
    }
    const auto tableKind = kind == 1 ? DbcTableKind::Magic : DbcTableKind::Monster;
    const std::string result = LoadDbcTableJson(utfPath, tableKind);
    env->ReleaseStringUTFChars(path, utfPath);
    return env->NewStringUTF(result.c_str());
}
