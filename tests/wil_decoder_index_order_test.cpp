#include "wil_decoder.h"

#include <array>
#include <cstdint>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <string>

namespace {
constexpr char kWilMagic[] = "#ILIB v1.0-WEMADE Entertainment inc.";
constexpr char kWixMagic[] = "#INDX v1.0-WEMADE Entertainment inc.";
static_assert(sizeof(kWilMagic) - 1 == 36, "WIL signature must be 36 bytes");
static_assert(sizeof(kWixMagic) - 1 == 36, "WIX signature must be 36 bytes");

void write16(std::ostream& out, std::uint16_t value) {
    const char bytes[] = {static_cast<char>(value), static_cast<char>(value >> 8U)};
    out.write(bytes, sizeof(bytes));
}

void write32(std::ostream& out, std::uint32_t value) {
    const char bytes[] = {
        static_cast<char>(value), static_cast<char>(value >> 8U),
        static_cast<char>(value >> 16U), static_cast<char>(value >> 24U)
    };
    out.write(bytes, sizeof(bytes));
}

void writeFrame(std::ostream& out, std::uint8_t paletteIndex) {
    write16(out, 1);
    write16(out, 1);
    write16(out, 0);
    write16(out, 0);
    out.put(static_cast<char>(paletteIndex));
}

bool makeFixture(const std::filesystem::path& wil, const std::filesystem::path& wix) {
    constexpr std::uint32_t count = 2;
    constexpr std::uint32_t paletteBytes = 1024;
    constexpr std::uint32_t firstRecord = 56 + paletteBytes;
    constexpr std::uint32_t secondRecord = firstRecord + 9;
    {
        std::ofstream out(wil, std::ios::binary);
        if (!out) return false;
        out.write(kWilMagic, 36);
        std::array<char, 8> reserved{};
        out.write(reserved.data(), reserved.size());
        write32(out, count);
        write32(out, 256);
        write32(out, paletteBytes);
        std::array<char, paletteBytes> palette{};
        // RGBQUAD order: B, G, R, reserved.
        palette[4] = 0; palette[5] = 0; palette[6] = static_cast<char>(255);
        palette[8] = 0; palette[9] = static_cast<char>(255); palette[10] = 0;
        out.write(palette.data(), palette.size());
        writeFrame(out, 1);
        writeFrame(out, 2);
        if (!out) return false;
    }
    {
        std::ofstream out(wix, std::ios::binary);
        if (!out) return false;
        out.write(kWixMagic, 36);
        std::array<char, 8> reserved{};
        out.write(reserved.data(), reserved.size());
        write32(out, count);
        // Reverse the physical WIL record order in the WIX table.
        write32(out, secondRecord);
        write32(out, firstRecord);
        if (!out) return false;
    }
    return true;
}
}

int main() {
    const auto base = std::filesystem::temp_directory_path() / "ybmir2-wix-order-regression";
    const auto wil = base.string() + ".wil";
    const auto wix = base.string() + ".wix";
    std::error_code ignored;
    std::filesystem::remove(wil, ignored);
    std::filesystem::remove(wix, ignored);
    if (!makeFixture(wil, wix)) {
        std::cerr << "could not create unordered-WIX fixture\n";
        return 1;
    }

    std::uint32_t count = 0;
    std::string error;
    if (!WilDecoder::getFrameCount(wil, wix, count, error) || count != 2) {
        std::cerr << "header validation failed: " << error << "\n";
        std::filesystem::remove(wil, ignored);
        std::filesystem::remove(wix, ignored);
        return 2;
    }

    WilDecodedFrame frame0, frame1;
    const bool firstOk = WilDecoder::decodeFrame(wil, wix, 0, frame0, error);
    const bool secondOk = WilDecoder::decodeFrame(wil, wix, 1, frame1, error);
    const bool pixelsOk = firstOk && secondOk &&
        frame0.rgba.size() == 4 && frame0.rgba[0] == 0 &&
        frame0.rgba[1] == 255 && frame0.rgba[2] == 0 && frame0.rgba[3] == 255 &&
        frame1.rgba.size() == 4 && frame1.rgba[0] == 255 &&
        frame1.rgba[1] == 0 && frame1.rgba[2] == 0 && frame1.rgba[3] == 255;

    std::filesystem::remove(wil, ignored);
    std::filesystem::remove(wix, ignored);
    if (!pixelsOk) {
        std::cerr << "unordered WIX offsets did not decode expected frames: " << error << "\n";
        return 3;
    }
    std::cout << "unordered WIX offsets decoded successfully\n";
    return 0;
}
