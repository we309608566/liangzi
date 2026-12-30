#pragma once
#include <cstdint>
#include <string>

enum class MirPreviewMessage : std::uint16_t {
    MagicEffect = 0x7F01,
    MonsterAppearance = 0x7F02
};

struct MirSimPacket {
    MirPreviewMessage type;
    std::uint32_t id;
};

struct ProtoResolvedAnim {
    std::string wilName;
    std::uint32_t startRawIdx = 0;
    std::uint32_t frameCount = 0;
    int blendMode = 0;
    bool loop = true;
    int frameDelayMs = 100;
    int offsetX = 0;
    int offsetY = 0;
};

struct MirMappedPacket {
    MirSimPacket header;
    ProtoResolvedAnim appearance;
};

class MirProtocolSim {
public:
    static bool feedPacket(const MirSimPacket& packet, ProtoResolvedAnim& out);
    static bool feedMappedPacket(const MirMappedPacket& packet, ProtoResolvedAnim& out);
};
