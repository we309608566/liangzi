#pragma once
#include <cstdint>
#include <string>

enum class WilVariant : jint {
    Unknown = 0,
    Legacy = 1,
    Wili = 2
};

class WilDecoder {
public:
    static WilVariant detectVariant(const std::string& path);
};
