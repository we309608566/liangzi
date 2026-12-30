#include "dbf_reader.h"
#include <algorithm>
#include <cctype>
#include <fstream>
#include <map>
#include <set>

namespace {
std::uint32_t u16(const unsigned char* p) { return p[0] | (std::uint32_t(p[1]) << 8); }
std::uint32_t u32(const unsigned char* p) {
    return p[0] | (std::uint32_t(p[1]) << 8) | (std::uint32_t(p[2]) << 16) | (std::uint32_t(p[3]) << 24);
}
std::string upper(std::string s) {
    std::transform(s.begin(), s.end(), s.begin(), [](unsigned char c){ return static_cast<char>(std::toupper(c)); });
    return s;
}
std::string trim(std::string s) {
    const auto first = s.find_first_not_of(" \t\r\n\0", 0);
    if (first == std::string::npos) return {};
    const auto last = s.find_last_not_of(" \t\r\n\0");
    return s.substr(first, last - first + 1);
}
struct Field { std::string name; std::uint32_t length = 0; std::uint32_t offset = 0; };
bool readDbf(const std::string& path, const std::vector<std::string>& nameFields,
             const std::vector<std::string>& idFields,
             std::vector<std::pair<std::string, std::uint32_t>>& out) {
    out.clear();
    std::ifstream f(path, std::ios::binary);
    if (!f) return false;
    unsigned char header[32]{};
    f.read(reinterpret_cast<char*>(header), sizeof(header));
    if (f.gcount() != sizeof(header)) return false;
    const std::uint32_t records = u32(header + 4);
    const std::uint32_t headerLen = u16(header + 8);
    const std::uint32_t recordLen = u16(header + 10);
    if (headerLen < 33 || recordLen < 2 || records > 2000000) return false;

    std::vector<Field> fields;
    std::uint32_t offset = 1;
    while (f.tellg() >= 0 && static_cast<std::uint32_t>(f.tellg()) + 32 <= headerLen) {
        unsigned char d[32]{};
        f.read(reinterpret_cast<char*>(d), sizeof(d));
        if (!f || d[0] == 0x0D) break;
        std::string name(reinterpret_cast<char*>(d), 11);
        const auto zero = name.find('\0');
        if (zero != std::string::npos) name.resize(zero);
        Field field{upper(trim(name)), d[16], offset};
        if (field.length == 0 || offset + field.length > recordLen) return false;
        fields.push_back(field);
        offset += field.length;
    }
    auto findField = [&](const std::vector<std::string>& candidates) -> const Field* {
        for (const auto& candidate : candidates) {
            const auto wanted = upper(candidate);
            for (const auto& field : fields) if (field.name == wanted) return &field;
        }
        return nullptr;
    };
    const Field* nameField = findField(nameFields);
    const Field* idField = findField(idFields);
    if (!nameField || !idField) return false;
    f.clear();
    f.seekg(headerLen, std::ios::beg);
    std::vector<unsigned char> record(recordLen);
    for (std::uint32_t i = 0; i < records; ++i) {
        f.read(reinterpret_cast<char*>(record.data()), recordLen);
        if (!f) break;
        if (record[0] == '*') continue;
        std::string name(reinterpret_cast<char*>(record.data() + nameField->offset), nameField->length);
        name = trim(name);
        std::string rawId(reinterpret_cast<char*>(record.data() + idField->offset), idField->length);
        rawId = trim(rawId);
        if (name.empty() || rawId.empty()) continue;
        try {
            std::size_t used = 0;
            const auto id = std::stoul(rawId, &used, 10);
            if (used == rawId.size() && id <= 0xFFFFFFFFul)
                out.emplace_back(std::move(name), static_cast<std::uint32_t>(id));
        } catch (...) { /* unsupported or malformed DBF cell: skip row */ }
    }
    return !out.empty();
}
}

bool DbcReader::readMagicDB(const std::string& path, std::vector<MagicDbRow>& out) {
    std::vector<std::pair<std::string, std::uint32_t>> rows;
    if (!readDbf(path, {"MAGNAME", "MAGICNAME", "NAME", "MAG"}, {"EFFECT", "EFFECTID"}, rows)) return false;
    out.clear();
    for (auto& row : rows) out.push_back({std::move(row.first), row.second});
    return true;
}
bool DbcReader::readMonsterDB(const std::string& path, std::vector<MonsterDbRow>& out) {
    std::vector<std::pair<std::string, std::uint32_t>> rows;
    if (!readDbf(path, {"MONNAME", "MONSTER", "NAME", "CNAME"}, {"APPR", "APPERANCE", "APPEARANCE"}, rows)) return false;
    out.clear();
    for (auto& row : rows) out.push_back({std::move(row.first), row.second});
    return true;
}
