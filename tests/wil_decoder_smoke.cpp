#include "wil_decoder.h"

#include <cstdint>
#include <iostream>
#include <string>
#include <vector>

int main(int argc, char** argv) {
    if (argc != 3) {
        std::cerr << "usage: wil_decoder_smoke <file.wil> <file.wix>\n";
        return 2;
    }
    const std::string wilPath(argv[1]);
    const std::string wixPath(argv[2]);
    if (WilDecoder::detectVariant(wilPath) != WilVariant::Legacy) {
        std::cerr << "legacy WIL signature was not detected: " << wilPath << "\n";
        return 3;
    }
    std::uint32_t count = 0;
    std::string error;
    if (!WilDecoder::getFrameCount(wilPath, wixPath, count, error) || count == 0) {
        std::cerr << "header/index validation failed: " << error << "\n";
        return 4;
    }
    const std::vector<std::uint32_t> indices = {0U, count / 2U, count - 1U};
    for (const auto index : indices) {
        WilDecodedFrame frame;
        if (!WilDecoder::decodeFrame(wilPath, wixPath, index, frame, error)) {
            std::cerr << "decode failed at frame " << index << ": " << error << "\n";
            return 5;
        }
        const std::uint64_t expected = static_cast<std::uint64_t>(frame.width) *
                                       static_cast<std::uint64_t>(frame.height) * 4ULL;
        if (frame.width <= 0 || frame.height <= 0 || frame.rgba.size() != expected) {
            std::cerr << "decoded frame dimensions/byte count mismatch at " << index << "\n";
            return 6;
        }
    }
    WilDecodedFrame invalid;
    if (WilDecoder::decodeFrame(wilPath, wixPath, count, invalid, error)) {
        std::cerr << "out-of-range frame index unexpectedly decoded\n";
        return 7;
    }
    std::cout << wilPath << ": " << count << " indexed frames; first/middle/last decoded\n";
    return 0;
}
