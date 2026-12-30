#include "mir_proto.h"
#include "../mapping/effect_appr_mapping.h"

bool MirProtocolSim::feedPacket(const MirSimPacket& packet, ProtoResolvedAnim& out) {
    switch (packet.type) {
        case MirPreviewMessage::MagicEffect:
            return EffectApprMapping::lookupEffect(packet.id, out);
        case MirPreviewMessage::MonsterAppearance:
            return EffectApprMapping::lookupAppr(packet.id, out);
        default:
            return false;
    }
}
