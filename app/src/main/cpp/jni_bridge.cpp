#include <jni.h>
#include "wil_decoder.h"
#include "protocol/mir_proto.h"
#include "mapping/effect_appr_mapping.h"
#include <string>

namespace {
jstring toJavaString(JNIEnv* env, const ProtoResolvedAnim& anim) {
    const std::string value = anim.wilName + "\t" +
        std::to_string(anim.startRawIdx) + "\t" +
        std::to_string(anim.frameCount) + "\t" +
        std::to_string(anim.blendMode) + "\t" +
        (anim.loop ? "true" : "false") + "\t" +
        std::to_string(anim.frameDelayMs);
    return env->NewStringUTF(value.c_str());
}

jstring feed(JNIEnv* env, MirPreviewMessage type, jint id) {
    if (id < 0) return nullptr;
    const MirSimPacket packet{type, static_cast<std::uint32_t>(id)};
    ProtoResolvedAnim result;
    if (!MirProtocolSim::feedPacket(packet, result)) return nullptr;
    return toJavaString(env, result);
}
}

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

extern "C" JNIEXPORT jboolean JNICALL
Java_com_ybmir2_preview_index_AnimIndexLoader_nativeLoadMapping(
        JNIEnv* env, jobject, jstring baseDir) {
    if (baseDir == nullptr) return JNI_FALSE;
    const char* chars = env->GetStringUTFChars(baseDir, nullptr);
    if (chars == nullptr) return JNI_FALSE;
    const std::string path(chars);
    env->ReleaseStringUTFChars(baseDir, chars);
    return EffectApprMapping::loadMapping(path) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_ybmir2_preview_index_AnimIndexLoader_nativeFeedMagic(
        JNIEnv* env, jobject, jint effectId) {
    return feed(env, MirPreviewMessage::MagicEffect, effectId);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_ybmir2_preview_index_AnimIndexLoader_nativeFeedMonster(
        JNIEnv* env, jobject, jint apprId) {
    return feed(env, MirPreviewMessage::MonsterAppearance, apprId);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_ybmir2_preview_mapping_MirProtocolJni_nativeParseMappedPacket(
        JNIEnv* env, jobject, jint kind, jint id, jstring wilName,
        jint startFrame, jint frameCount, jint blendMode, jboolean loop, jint delayMs) {
    if (id <= 0 || wilName == nullptr || startFrame < 0 || frameCount <= 0) return nullptr;
    const char* wilChars = env->GetStringUTFChars(wilName, nullptr);
    if (wilChars == nullptr) return nullptr;

    MirMappedPacket packet{};
    packet.header.type = kind == 1 ? MirPreviewMessage::MagicEffect
                                   : MirPreviewMessage::MonsterAppearance;
    packet.header.id = static_cast<std::uint32_t>(id);
    packet.appearance.wilName = wilChars;
    packet.appearance.startRawIdx = static_cast<std::uint32_t>(startFrame);
    packet.appearance.frameCount = static_cast<std::uint32_t>(frameCount);
    packet.appearance.blendMode = blendMode;
    packet.appearance.loop = loop == JNI_TRUE;
    packet.appearance.frameDelayMs = delayMs;
    env->ReleaseStringUTFChars(wilName, wilChars);

    ProtoResolvedAnim result;
    if (!MirProtocolSim::feedMappedPacket(packet, result)) return nullptr;
    return toJavaString(env, result);
}
