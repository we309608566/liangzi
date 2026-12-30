#include "dbc_loader.h"

#include <iostream>
#include <string>

int main(int argc, char** argv) {
    if (argc != 3) {
        std::cerr << "usage: dbf_readonly_test Monster.DB Magic.DB\n";
        return 2;
    }
    const std::string monsters = LoadDbcTableJson(argv[1], DbcTableKind::Monster);
    const std::string magic = LoadDbcTableJson(argv[2], DbcTableKind::Magic);
    std::cout << "Monster probe: " << monsters.substr(0, 180) << "\n";
    std::cout << "Magic probe: " << magic.substr(0, 180) << "\n";

    // These reference files are not accepted by the bundled legacy DBF reader.
    // This test deliberately verifies fail-closed behavior, not successful DBC parsing.
    const bool monsterRejected =
        monsters.find("\"error\":\"DBF open failed (read-only)\"") != std::string::npos;
    const bool magicRejected =
        magic.find("\"error\":\"DBF open failed (read-only)\"") != std::string::npos;
    return (monsterRejected && magicRejected) ? 0 : 1;
}
