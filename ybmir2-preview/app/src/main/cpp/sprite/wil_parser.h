#pragma once
#include <array>
#include <cstdint>
#include <string>
#include <vector>

namespace ybmir2 {
struct SpriteFrameInfo {
    uint32_t offset = 0;
    int width = 0;
    int height = 0;
    int hotX = 0;
    int hotY = 0;
    uint32_t recordSize = 0;
};

struct DecodedSprite {
    int width = 0;
    int height = 0;
    int hotX = 0;
    int hotY = 0;
    std::vector<uint8_t> rgba;
};

class WilParser {
public:
    bool open(const std::string& wilPath, const std::string& wixPath);
    void close();
    uint32_t imageCount() const;
    bool getFrameInfo(uint32_t index, SpriteFrameInfo& out) const;
    bool decodeFrame(uint32_t index, DecodedSprite& out) const;
    const std::string& error() const { return error_; }
    const std::string& format() const { return format_; }

private:
    std::string wilPath_;
    std::string error_;
    std::string format_;
    uint64_t wilSize_ = 0;
    uint32_t imageCount_ = 0;
    uint32_t wilHeaderSize_ = 0;
    uint32_t recordSize_ = 0;
    uint32_t bytesPerPixel_ = 0;
    std::array<uint8_t, 1024> palette_{};
    std::vector<uint32_t> offsets_;
};
} // namespace ybmir2
