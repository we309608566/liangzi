#pragma once
#include <cstdint>
#include <string>

struct Paradox7Header {
    std::uint16_t recordSize = 0;
    std::uint16_t headerSize = 0;
    std::uint8_t tableType = 0;
    std::uint8_t blockSizeKiB = 0;
    std::uint32_t recordCount = 0;
    std::uint8_t fieldCount = 0;
    std::uint8_t version = 0;
};

// Header identification only. Never writes to the source table.
bool ReadParadox7Header(const std::string& path, Paradox7Header* header);
