#include <jni.h>
#include <cstdlib>
#include <string>
#include "dbc_loader.h"

namespace {
const char* CharsetForCodePage(unsigned long codePage) {
    switch (codePage) {
        case 437: return "IBM437";
        case 850: return "IBM850";
        case 932: return "Shift_JIS";
        case 936: return "GBK";
        case 949: return "x-windows-949";
        case 950: return "Big5";
        case 1250: return "windows-1250";
        case 1251: return "windows-1251";
        case 1252: return "windows-1252";
        default: return "ISO-8859-1";
    }
}

jstring NewDatabaseJsonString(JNIEnv* env, const std::string& bytes) {
    // Paradox Alpha values are raw bytes. The table's DOS code page is emitted
    // in the JSON header; use it here rather than assuming GBK for every DB.
    unsigned long codePage = 0;
    const std::string marker = "\"codePage\":";
    const auto markerPos = bytes.find(marker);
    if (markerPos != std::string::npos) {
        const char* start = bytes.c_str() + markerPos + marker.size();
        codePage = std::strtoul(start, nullptr, 10);
    }

    jclass stringClass = env->FindClass("java/lang/String");
    if (stringClass == nullptr) return nullptr;
    jmethodID constructor = env->GetMethodID(stringClass, "<init>", "([BLjava/lang/String;)V");
    if (constructor == nullptr) return nullptr;
    if (bytes.size() > static_cast<std::size_t>(0x7fffffff)) return nullptr;
    jbyteArray byteArray = env->NewByteArray(static_cast<jsize>(bytes.size()));
    if (byteArray == nullptr) return nullptr;
    env->SetByteArrayRegion(byteArray, 0, static_cast<jsize>(bytes.size()),
                            reinterpret_cast<const jbyte*>(bytes.data()));
    if (env->ExceptionCheck()) return nullptr;
    jstring charset = env->NewStringUTF(CharsetForCodePage(codePage));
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
