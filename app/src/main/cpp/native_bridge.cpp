#include <jni.h>
#include <android/log.h>
#define LOG_TAG "NativeBridge"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)
extern "C" JNIEXPORT jint JNICALL
Java_com_ybmir2_preview_jni_NativeSpriteBridge_nativeVersion(JNIEnv*, jobject) {
 LOGD("Native preview stub loaded");
 return 1;
}
