#include "effect_appr_mapping.h"
#include <fstream>
#include <sstream>
#include <vector>
#include <algorithm>
#include <cctype>

std::map<std::uint32_t, ProtoResolvedAnim> EffectApprMapping::effectMap;
std::map<std::uint32_t, ProtoResolvedAnim> EffectApprMapping::apprMap;

namespace {
std::string trim(std::string value) {
    const auto first = value.find_first_not_of(" \t\r\n");
    if (first == std::string::npos) return {};
    const auto last = value.find_last_not_of(" \t\r\n");
    return value.substr(first, last - first + 1);
}
std::string lower(std::string value) {
    std::transform(value.begin(), value.end(), value.begin(),
        [](unsigned char c) { return static_cast<char>(std::tolower(c)); });
    return value;
}
std::vector<std::string> csv(const std::string& line) {
    std::vector<std::string> cells;
    std::string cell;
    bool quoted = false;
    for (std::size_t i = 0; i < line.size(); ++i) {
        const char c = line[i];
        if (c == '"' && quoted && i + 1 < line.size() && line[i + 1] == '"') { cell += '"'; ++i; }
        else if (c == '"') quoted = !quoted;
        else if (c == ',' && !quoted) { cells.push_back(cell); cell.clear(); }
        else cell += c;
    }
    cells.push_back(cell);
    return cells;
}
bool number(const std::string& s, std::uint32_t& out) {
    try { const auto value = trim(s); if (value.empty() || value.front() == '-') return false; std::size_t n = 0; auto v = std::stoul(value, &n); if (n != value.size() || v > 0xFFFFFFFFul) return false; out = static_cast<std::uint32_t>(v); return true; }
    catch (...) { return false; }
}
bool load(const std::string& path, std::map<std::uint32_t, ProtoResolvedAnim>& target) {
    target.clear();
    std::ifstream file(path);
    if (!file) return false;
    std::string line;
    if (!std::getline(file, line)) return false;
    while (std::getline(file, line)) {
        if (line.empty()) continue;
        auto c = csv(line);
        if (c.size() < 7) continue;
        std::uint32_t id = 0, start = 0, count = 0;
        if (!number(c[0], id) || !number(c[2], start) || !number(c[3], count) || count == 0) continue;
        ProtoResolvedAnim a;
        a.wilName = trim(c[1]);
        a.startRawIdx = start;
        a.frameCount = count;
        const auto blend = lower(trim(c[4]));
        a.blendMode = (blend == "1" || blend == "additive") ? 1 : 0;
        const auto loop = lower(trim(c[5]));
        a.loop = (loop == "true" || loop == "1");
        try { const auto delay = trim(c[6]); std::size_t n = 0; a.frameDelayMs = std::stoi(delay, &n); if (n != delay.size()) continue; } catch (...) { continue; }
        if (a.frameDelayMs < 1 || a.frameDelayMs > 10000 || a.wilName.empty()) continue;
        target[id] = std::move(a);
    }
    return true;
}
}
bool EffectApprMapping::loadMapping(const std::string& baseDir) {
    const bool effects = load(baseDir + "/preview_config/effect_mapping.csv", effectMap);
    const bool apprs = load(baseDir + "/preview_config/appr_mapping.csv", apprMap);
    return effects && apprs;
}
bool EffectApprMapping::lookupEffect(std::uint32_t id, ProtoResolvedAnim& out) {
    const auto it = effectMap.find(id); if (it == effectMap.end()) return false; out = it->second; return true;
}
bool EffectApprMapping::lookupAppr(std::uint32_t id, ProtoResolvedAnim& out) {
    const auto it = apprMap.find(id); if (it == apprMap.end()) return false; out = it->second; return true;
}
