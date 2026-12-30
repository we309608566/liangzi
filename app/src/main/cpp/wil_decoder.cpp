#include "wil_decoder.h"
#include <fstream>
#include <array>

WilVariant WilDecoder::detectVariant(const std::string& path) {
    std::ifstream input(path, std::ios::binary);
    if (!input) return WilVariant::Unknown;
    std::array<char, 4> magic{};
    input.read(magic.data(), static_cast<std::streamsize>(magic.size()));
    if (input.gcount() != static_cast<std::streamsize>(magic.size())) {
        return WilVariant::Unknown;
    }
    if (magic == std::array<char, 4>{'W', 'I', 'L', 'I'}) return WilVariant::Wili;
    return WilVariant::Legacy;
}
