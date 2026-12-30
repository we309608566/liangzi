#include "paradox_probe.h"
#include <array>
#include <fstream>

namespace {
std::uint16_t Le16(const std::array<std::uint8_t, 96>& b, std::size_t p) {
    return static_cast<std::uint16_t>(b[p]) |
           static_cast<std::uint16_t>(static_cast<std::uint16_t>(b[p + 1]) << 8);
}
std::uint32_t Le32(const std::array<std::uint8_t, 96>& b, std::size_t p) {
    return static_cast<std::uint32_t>(b[p]) |
           (static_cast<std::uint32_t>(b[p + 1]) << 8) |
           (static_cast<std::uint32_t>(b[p + 2]) << 16) |
           (static_cast<std::uint32_t>(b[p + 3]) << 24);
}
}

bool ReadParadox7Header(const std::string& path, Paradox7Header* header) {
    if (!header) return false;
    std::ifstream in(path, std::ios::binary);
    if (!in) return false;
    std::array<std::uint8_t, 96> b{};
    in.read(reinterpret_cast<char*>(b.data()), static_cast<std::streamsize>(b.size()));
    if (in.gcount() != static_cast<std::streamsize>(b.size())) return false;

    const auto recordSize = Le16(b, 0x00);
    const auto headerSize = Le16(b, 0x02);
    const auto tableType = b[0x04];
    const auto blockSize = b[0x05];
    const auto recordCount = Le32(b, 0x06);
    const auto fieldCount = b[0x21];
    const auto version = b[0x39];

    // Paradox 7 signature: 2 KiB header, table type 0/2, 1..32 KiB
    // blocks, generation 0x0C, and the unencrypted marker at 0x5C.
    if (recordSize == 0 || headerSize != 2048 ||
        (tableType != 0x00 && tableType != 0x02) ||
        blockSize == 0 || blockSize > 32 ||
        fieldCount == 0 || version != 0x0C ||
        b[0x5C] != 0 || b[0x5D] != 0 || b[0x5E] != 0 || b[0x5F] != 0) {
        return false;
    }
    in.seekg(0, std::ios::end);
    if (in.tellg() < static_cast<std::streamoff>(headerSize)) return false;

    header->recordSize = recordSize;
    header->headerSize = headerSize;
    header->tableType = tableType;
    header->blockSizeKiB = blockSize;
    header->recordCount = recordCount;
    header->fieldCount = fieldCount;
    header->version = version;
    return true;
}
