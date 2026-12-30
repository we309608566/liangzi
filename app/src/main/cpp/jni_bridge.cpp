#include <jni.h>
#include "wil_decoder.h"
#include "protocol/mir_proto.h"
#include "mapping/effect_appr_mapping.h"
#include <string>
#include <vector>
#include <algorithm>
#include <limits>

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
std::string javaString(JNIEnv* env, jstring value) {
    if (!value) return {};
    const char* chars = env->GetStringUTFChars(value, nullptr);
    if (!chars) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}
}

extern "C" JNIEXPORT jint JNICALL
Java_com_ybmir2_preview_index_NativeDecoder_nativeDetectVariant(JNIEnv* env, jobject, jstring path) {
    if (!path) return static_cast<jint>(WilVariant::Unknown);
    return static_cast<jint>(WilDecoder::detectVariant(javaString(env, path)));
}

extern "C" JNIEXPORT jint JNICALL
Java_com_ybmir2_preview_index_NativeDecoder_nativeGetFrameCount(
        JNIEnv* env, jobject, jstring wilPath, jstring wixPath) {
    std::uint32_t count = 0; std::string error;
    if (!WilDecoder::getFrameCount(javaString(env, wilPath), javaString(env, wixPath), count, error) ||
        count > static_cast<std::uint32_t>(std::numeric_limits<jint>::max())) return -1;
    return static_cast<jint>(count);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_ybmir2_preview_index_NativeDecoder_nativeDecodeFrame(
        JNIEnv* env, jobject, jstring wilPath, jstring wixPath, jint frameIndex) {
    if (frameIndex < 0) return nullptr;
    WilDecodedFrame frame; std::string error;
    if (!WilDecoder::decodeFrame(javaString(env, wilPath), javaString(env, wixPath),
                                 static_cast<std::uint32_t>(frameIndex), frame, error)) return nullptr;
    const std::uint64_t total = 16ULL + frame.rgba.size();
    if (total > static_cast<std::uint64_t>(std::numeric_limits<jsize>::max())) return nullptr;
    std::vector<std::uint8_t> packed(static_cast<std::size_t>(total));
    const std::uint32_t meta[4] = {
        static_cast<std::uint32_t>(frame.width), static_cast<std::uint32_t>(frame.height),
        static_cast<std::uint32_t>(frame.hotX), static_cast<std::uint32_t>(frame.hotY)
    };
    for (int n = 0; n < 4; ++n) {
        const auto v = meta[n];
        packed[static_cast<std::size_t>(n) * 4U] = static_cast<std::uint8_t>(v);
        packed[static_cast<std::size_t>(n) * 4U + 1U] = static_cast<std::uint8_t>(v >> 8U);
        packed[static_cast<std::size_t>(n) * 4U + 2U] = static_cast<std::uint8_t>(v >> 16U);
        packed[static_cast<std::size_t>(n) * 4U + 3U] = static_cast<std::uint8_t>(v >> 24U);
    }
    std::copy(frame.rgba.begin(), frame.rgba.end(), packed.begin() + 16);
    jbyteArray out = env->NewByteArray(static_cast<jsize>(packed.size()));
    if (!out) return nullptr;
    env->SetByteArrayRegion(out, 0, static_cast<jsize>(packed.size()),
                            reinterpret_cast<const jbyte*>(packed.data()));
    return out;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_ybmir2_preview_index_AnimIndexLoader_nativeLoadMapping(JNIEnv* env, jobject, jstring baseDir) {
    if (!baseDir) return JNI_FALSE;
    return EffectApprMapping::loadMapping(javaString(env, baseDir)) ? JNI_TRUE : JNI_FALSE;
}
extern "C" JNIEXPORT jstring JNICALL
Java_com_ybmir2_preview_index_AnimIndexLoader_nativeFeedMagic(JNIEnv* env, jobject, jint effectId) {
    return feed(env, MirPreviewMessage::MagicEffect, effectId);
}
extern "C" JNIEXPORT jstring JNICALL
Java_com_ybmir2_preview_index_AnimIndexLoader_nativeFeedMonster(JNIEnv* env, jobject, jint apprId) {
    return feed(env, MirPreviewMessage::MonsterAppearance, apprId);
}
extern "C" JNIEXPORT jstring JNICALL
Java_com_ybmir2_preview_mapping_MirProtocolJni_nativeParseMappedPacket(
        JNIEnv* env, jobject, jint kind, jint id, jstring wilName,
        jint startFrame, jint frameCount, jint blendMode, jboolean loop, jint delayMs) {
    if (id <= 0 || !wilName || startFrame < 0 || frameCount <= 0) return nullptr;
    MirMappedPacket packet{};
    packet.header.type = kind == 1 ? MirPreviewMessage::MagicEffect : MirPreviewMessage::MonsterAppearance;
    packet.header.id = static_cast<std::uint32_t>(id);
    packet.appearance.wilName = javaString(env, wilName);
    packet.appearance.startRawIdx = static_cast<std::uint32_t>(startFrame);
    packet.appearance.frameCount = static_cast<std::uint32_t>(frameCount);
    packet.appearance.blendMode = blendMode;
    packet.appearance.loop = loop == JNI_TRUE;
    packet.appearance.frameDelayMs = delayMs;
    ProtoResolvedAnim result;
    if (!MirProtocolSim::feedMappedPacket(packet, result)) return nullptr;
    return toJavaString(env, result);
}
