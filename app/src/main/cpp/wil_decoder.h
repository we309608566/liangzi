#pragma once
#include <cstdint>
#include <string>
#include <vector>

enum class WilVariant : std::int32_t { Unknown = 0, Legacy = 1, Wili = 2 };

struct WilDecodedFrame {
    std::int32_t width = 0, height = 0, hotX = 0, hotY = 0;
    std::vector<std::uint8_t> rgba;
};

class WilDecoder {
public:
    static WilVariant detectVariant(const std::string& path);
    static bool getFrameCount(const std::string& wilPath, const std::string& wixPath,
                              std::uint32_t& count, std::string& error);
    static bool decodeFrame(const std::string& wilPath, const std::string& wixPath,
                            std::uint32_t frameIndex, WilDecodedFrame& frame,
                            std::string& error);
};
