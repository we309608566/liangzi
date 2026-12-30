#include "dbc_loader.h"

#include <cstdlib>
#include <iostream>
#include <string>

static std::size_t CountRows(const std::string& json) {
    const std::string token = "{\\\"id\\\":";
    std::size_t count = 0;
    std::size_t pos = 0;
    while ((pos = json.find(token, pos)) != std::string::npos) {
        ++count;
        pos += token.size();
    }
    return count;
}

int main(int argc, char** argv) {
    if (argc != 3) {
        std::cerr << "usage: dbf_readonly_test Monster.DB Magic.DB\\n";
        return 2;
    }
    const std::string monsters = LoadDbcTableJson(argv[1], DbcTableKind::Monster);
    const std::string magic = LoadDbcTableJson(argv[2], DbcTableKind::Magic);
    const auto monsterCount = CountRows(monsters);
    const auto magicCount = CountRows(magic);
    std::cout << "Monster: " << monsterCount << " rows; " << monsters.substr(0, 180) << "\\n";
    std::cout << "Magic: " << magicCount << " rows; " << magic.substr(0, 180) << "\\n";
    if (monsters.find("\\\"error\\\":\\\"\\\"") == std::string::npos || monsterCount == 0) return 1;
    if (magic.find("\\\"error\\\":\\\"\\\"") == std::string::npos || magicCount == 0) return 1;
    return 0;
}
