#pragma once
#include <cstdint>
#include <string>
#include <vector>
struct Paradox7Field { std::uint8_t type=0; std::uint8_t declaredSize=0; std::uint16_t storageSize=0; };
struct Paradox7Header {
 std::uint16_t recordSize=0, headerSize=0;
 std::uint8_t tableType=0, blockSizeKiB=0;
 std::uint32_t recordCount=0;
 std::uint16_t fieldCount=0;
 std::uint8_t version=0;
 std::vector<Paradox7Field> fields;
 std::vector<std::string> fieldNames;
};
// Header and field directory only; source is opened read-only.
bool ReadParadox7Header(const std::string& path, Paradox7Header* header);
