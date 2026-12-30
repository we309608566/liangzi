#include "dbc_loader.h"
#include "paradox_probe.h"

#include <iostream>
#include <string>

int main(int argc, char** argv) {
    if (argc != 3) {
        std::cerr << "usage: database_format_probe Monster.DB Magic.DB\n";
        return 2;
    }
    for (int i = 1; i < argc; ++i) {
        Paradox7Header header{};
        if (!ReadParadox7Header(argv[i], &header)) {
            std::cerr << "Paradox 7 header rejected: " << argv[i] << "\n";
            return 1;
        }
        const auto kind = i == 1 ? DbcTableKind::Monster : DbcTableKind::Magic;
        const std::string json = LoadDbcTableJson(argv[i], kind);
        if (json.find("\"format\":\"Paradox 7\"") == std::string::npos ||
            json.find("\"recordCount\":") == std::string::npos ||
            json.find("record decoding not implemented") == std::string::npos) {
            std::cerr << "Paradox metadata not surfaced safely: " << argv[i] << "\n";
            return 1;
        }
        std::cout << argv[i] << ": Paradox 7, recordSize=" << header.recordSize
                  << ", fields=" << static_cast<unsigned>(header.fieldCount)
                  << ", records=" << header.recordCount << "\n";
    }
    return 0;
}
