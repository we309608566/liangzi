#pragma once
#include <cstdint>
#include <string>
#include <vector>

struct WilPaletteEntry {
    uint8_t b = 0;
    uint8_t g = 0;
    uint8_t r = 0;
    uint8_t reserved = 0;
};

struct WilDecodedFrame {
    int width = 0;
    int height = 0;
    int hotX = 0;
    int hotY = 0;
    std::vector<uint8_t> indices;
};

class WilParser {
public:
    WilParser() = default;
    ~WilParser();
    WilParser(const WilParser&) = delete;
    WilParser& operator=(const WilParser&) = delete;

    // Takes a duplicate of fd; caller retains ownership of the original descriptor.
    // wixOffsets are the validated raw little-endian offsets from the paired WIX.
    bool openFd(int fd, uint64_t wilLength, const std::vector<uint64_t>& wixOffsets,
                std::string* error = nullptr);
    void close();
    size_t frameCount() const { return offsets_.size(); }
    bool decodeIndexedFrame(size_t index, WilDecodedFrame* out,
                            std::string* error = nullptr) const;
    const WilPaletteEntry* palette() const { return palette_.data(); }
    bool isOpen() const { return fd_ >= 0; }

private:
    int fd_ = -1;
    uint64_t fileLength_ = 0;
    std::vector<uint64_t> offsets_;
    std::vector<WilPaletteEntry> palette_;
};
