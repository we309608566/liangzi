#pragma once
#include <cstdint>
#include <string>
#include <vector>

struct MagicDbRow {
    std::string magName;
    std::uint32_t effect = 0;
};
struct MonsterDbRow {
    std::string monName;
    std::uint32_t appr = 0;
};

class DbcReader {
public:
    static bool readMagicDB(const std::string& path, std::vector<MagicDbRow>& out);
    static bool readMonsterDB(const std::string& path, std::vector<MonsterDbRow>& out);
};
