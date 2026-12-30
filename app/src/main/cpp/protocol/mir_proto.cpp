#include "mir_proto.h"

bool MirProtocolSim::feedMappedPacket(const MirMappedPacket& packet, ProtoResolvedAnim& out) {
    if (packet.header.id == 0) return false;
    switch (packet.header.type) {
        case MirPreviewMessage::MagicEffect:
        case MirPreviewMessage::MonsterAppearance:
            break;
        default:
            return false;
    }
    const auto& rule = packet.appearance;
    if (rule.wilName.empty() || rule.frameCount == 0 ||
        rule.blendMode < 0 || rule.blendMode > 1 ||
        rule.frameDelayMs < 1 || rule.frameDelayMs > 10000) {
        return false;
    }
    out = rule;
    return true;
}
