#include "../../main/cpp/sprite/wil_parser.h"

#include <cassert>
#include <cstdint>
#include <cstring>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <string>
#include <vector>

namespace fs = std::filesystem;

static void put16(std::vector<uint8_t>& b, size_t p, int16_t v) {
    const uint16_t n = static_cast<uint16_t>(v);
    b.at(p) = static_cast<uint8_t>(n & 0xffu);
    b.at(p + 1) = static_cast<uint8_t>((n >> 8) & 0xffu);
}
static void put32(std::vector<uint8_t>& b, size_t p, uint32_t v) {
    for (int i = 0; i < 4; ++i) b.at(p + static_cast<size_t>(i)) = static_cast<uint8_t>((v >> (i * 8)) & 0xffu);
}
static void writeFile(const fs::path& path, const std::vector<uint8_t>& bytes) {
    std::ofstream out(path, std::ios::binary);
    assert(out.good());
    out.write(reinterpret_cast<const char*>(bytes.data()), static_cast<std::streamsize>(bytes.size()));
    assert(out.good());
}
static std::vector<uint8_t> makeTitleHeader(size_t size, uint32_t count) {
    std::vector<uint8_t> h(size, 0);
    const std::string title = "WEMADE Entertainment inc.";
    h[0] = static_cast<uint8_t>(title.size());
    for (size_t i = 0; i < title.size(); ++i) h[1 + i] = static_cast<uint8_t>(title[i]);
    put32(h, 44, count);
    return h;
}
static void runLayout(const fs::path& dir, bool legacy) {
    const size_t wilHeader = legacy ? 56u : 60u;
    const size_t wixHeader = legacy ? 48u : 52u;
    const size_t recordSize = legacy ? 8u : 12u;
    const uint32_t recordOffset = static_cast<uint32_t>(wilHeader + 1024u);

    auto wil = makeTitleHeader(wilHeader + 1024u + recordSize + 8u, 1);
    if (!legacy) put32(wil, 56, 1u);
    // Palette entries are BGRA. Index zero is transparent.
    wil[wilHeader + 4] = 30; wil[wilHeader + 5] = 20; wil[wilHeader + 6] = 10;
    wil[wilHeader + 8] = 60; wil[wilHeader + 9] = 50; wil[wilHeader + 10] = 40;
    put16(wil, recordOffset, 2);
    put16(wil, recordOffset + 2, 2);
    put16(wil, recordOffset + 4, -1);
    put16(wil, recordOffset + 6, 2);
    // DWORD-aligned 2x2 indexed pixels, stored bottom row first by Delphi.
    wil[recordOffset + recordSize + 0] = 2;
    wil[recordOffset + recordSize + 1] = 0;
    wil[recordOffset + recordSize + 4] = 1;
    wil[recordOffset + recordSize + 5] = 0;

    auto wix = makeTitleHeader(wixHeader + 4u, 1);
    if (!legacy) put32(wix, 48, 1u);
    put32(wix, wixHeader, recordOffset);

    const fs::path wilPath = dir / (legacy ? "legacy.wil" : "current.wil");
    const fs::path wixPath = dir / (legacy ? "legacy.wix" : "current.wix");
    writeFile(wilPath, wil);
    writeFile(wixPath, wix);

    ybmir2::WilParser parser;
    assert(parser.open(wilPath.string(), wixPath.string()));
    assert(parser.imageCount() == 1u);
    ybmir2::SpriteFrameInfo info;
    assert(parser.getFrameInfo(0, info));
    assert(info.width == 2 && info.height == 2);
    assert(info.hotX == -1 && info.hotY == 2);
    assert(info.recordSize == recordSize);

    ybmir2::DecodedSprite sprite;
    assert(parser.decodeFrame(0, sprite));
    assert(sprite.rgba.size() == 16u);
    // Top row: palette index 1, then transparent index 0.
    assert(sprite.rgba[0] == 10 && sprite.rgba[1] == 20 && sprite.rgba[2] == 30 && sprite.rgba[3] == 255);
    assert(sprite.rgba[7] == 0);
    // Bottom row: palette index 2.
    assert(sprite.rgba[8] == 40 && sprite.rgba[9] == 50 && sprite.rgba[10] == 60 && sprite.rgba[11] == 255);
    std::cout << (legacy ? "legacy" : "current") << " WIL/WIX layout passed\n";
}
static void runAnniversaryLayout(const fs::path& dir, bool rgb565, uint32_t versionFlag = 1u) {
    const size_t wilHeader = 56u, wixHeader = 48u;
    const size_t recordSize = versionFlag == 0u ? 12u : 8u;
    const uint32_t recordOffset = static_cast<uint32_t>(wilHeader + 1024u);
    std::vector<uint8_t> wil(wilHeader + 1024u + recordSize + 8u, 0);
    std::memcpy(wil.data(), "#ILIB", 5);
    put32(wil, 40, versionFlag); // This layout's version field is at +40.
    put32(wil, 44, 1u);
    put32(wil, 48, rgb565 ? 512u : 256u);
    if (rgb565) {
        // Bottom row first: green, transparent; top row: red, transparent.
        put16(wil, recordOffset, 2);
        put16(wil, recordOffset + 2, 2);
        put16(wil, recordOffset + 4, -1);
        put16(wil, recordOffset + 6, 2);
        put16(wil, recordOffset + recordSize + 0, 0x07e0);
        put16(wil, recordOffset + recordSize + 2, 0);
        put16(wil, recordOffset + recordSize + 4, 0xf800);
        put16(wil, recordOffset + recordSize + 6, 0);
    } else {
        put16(wil, recordOffset, 2);
        put16(wil, recordOffset + 2, 2);
        put16(wil, recordOffset + 4, -1);
        put16(wil, recordOffset + 6, 2);
        wil[recordOffset + recordSize + 0] = 2;
        wil[recordOffset + recordSize + 1] = 0;
        wil[recordOffset + recordSize + 4] = 1;
        wil[recordOffset + recordSize + 5] = 0;
        wil[wilHeader + 4] = 30; wil[wilHeader + 5] = 20; wil[wilHeader + 6] = 10;
        wil[wilHeader + 8] = 60; wil[wilHeader + 9] = 50; wil[wilHeader + 10] = 40;
    }
    std::vector<uint8_t> wix(wixHeader + 4u, 0);
    std::memcpy(wix.data(), "#INDX", 5);
    put32(wix, 44, 1u);
    put32(wix, wixHeader, recordOffset);
    const fs::path wilPath = dir / (rgb565 ? "anniversary565.wil" : "anniversary8.wil");
    const fs::path wixPath = dir / (rgb565 ? "anniversary565.wix" : "anniversary8.wix");
    writeFile(wilPath, wil);
    writeFile(wixPath, wix);

    ybmir2::WilParser parser;
    assert(parser.open(wilPath.string(), wixPath.string()));
    ybmir2::SpriteFrameInfo info;
    assert(parser.getFrameInfo(0, info));
    assert(info.width == 2 && info.height == 2 && info.recordSize == recordSize);
    ybmir2::DecodedSprite sprite;
    assert(parser.decodeFrame(0, sprite));
    assert(sprite.rgba.size() == 16u);
    if (rgb565) {
        assert(sprite.rgba[0] == 255 && sprite.rgba[1] == 0 && sprite.rgba[2] == 0 && sprite.rgba[3] == 255);
        assert(sprite.rgba[8] == 0 && sprite.rgba[9] == 255 && sprite.rgba[10] == 0 && sprite.rgba[11] == 255);
        assert(sprite.rgba[7] == 0);
    } else {
        assert(sprite.rgba[0] == 10 && sprite.rgba[1] == 20 && sprite.rgba[2] == 30 && sprite.rgba[3] == 255);
        assert(sprite.rgba[8] == 40 && sprite.rgba[9] == 50 && sprite.rgba[10] == 60 && sprite.rgba[11] == 255);
    }
    std::cout << (rgb565 ? "#ILIB RGB565" : "#ILIB indexed-8") << " layout passed\\n";
}
static void runAnniversaryTruncatedFinalRowPadding(const fs::path& dir) {
    constexpr uint32_t recordOffset = 1080u;
    constexpr size_t recordSize = 8u;
    // The real repository contains #ILIB files whose final 1x1 frame ends
    // after its pixel byte, without the three unused DWORD-alignment bytes.
    std::vector<uint8_t> wil(recordOffset + recordSize + 1u, 0);
    std::memcpy(wil.data(), "#ILIB", 5);
    put32(wil, 40, 1u);
    put32(wil, 44, 1u);
    put32(wil, 48, 256u);
    wil[56u + 4u] = 30; wil[56u + 5u] = 20; wil[56u + 6u] = 10;
    put16(wil, recordOffset, 1);
    put16(wil, recordOffset + 2u, 1);
    wil[recordOffset + recordSize] = 1u;

    std::vector<uint8_t> wix(52u, 0);
    std::memcpy(wix.data(), "#INDX", 5);
    put32(wix, 44, 1u);
    put32(wix, 48, recordOffset);
    const fs::path wilPath = dir / "anniversary-final-row-unpadded.wil";
    const fs::path wixPath = dir / "anniversary-final-row-unpadded.wix";
    writeFile(wilPath, wil);
    writeFile(wixPath, wix);

    ybmir2::WilParser parser;
    assert(parser.open(wilPath.string(), wixPath.string()));
    ybmir2::DecodedSprite sprite;
    assert(parser.decodeFrame(0, sprite));
    assert(sprite.width == 1 && sprite.height == 1);
    assert(sprite.rgba.size() == 4u);
    assert(sprite.rgba[0] == 10 && sprite.rgba[1] == 20 &&
           sprite.rgba[2] == 30 && sprite.rgba[3] == 255);
    std::cout << "#ILIB final-row padding omission passed\\n";
}
static void runRealWemakeIndexHeader(const fs::path& dir) {
    // Mirrors the actual Data/Magic.WIX header bytes observed in
    // we309608566/mir2: 36-byte WEMADE title, reserved words at 36/40,
    // image count 4010 at byte 44, then 4010 little-endian offsets at byte 48.
    constexpr uint32_t imageCount = 4010u;
    constexpr uint32_t recordOffset = 1080u;
    constexpr size_t wilHeader = 56u;
    constexpr size_t recordSize = 8u;

    std::vector<uint8_t> wil(recordOffset + recordSize + 1u, 0);
    std::memcpy(wil.data(), "#ILIB", 5);
    put32(wil, 40, 1u);
    put32(wil, 44, imageCount);
    put32(wil, 48, 256u);
    wil[wilHeader + 4u] = 30u;
    wil[wilHeader + 5u] = 20u;
    wil[wilHeader + 6u] = 10u;
    put16(wil, recordOffset, 1);
    put16(wil, recordOffset + 2u, 1);
    wil[recordOffset + recordSize] = 1u;

    std::vector<uint8_t> wix(48u + size_t(imageCount) * 4u, 0);
    const std::string title = "#INDX v1.0-WEMADE Entertainment inc.";
    assert(title.size() == 36u);
    std::memcpy(wix.data(), title.data(), title.size());
    put32(wix, 36u, 15u);
    put32(wix, 40u, 0x00d94a54u);
    put32(wix, 44u, imageCount);
    put32(wix, 48u, recordOffset);

    const fs::path wilPath = dir / "wemade-real-header.wil";
    const fs::path wixPath = dir / "wemade-real-header.wix";
    writeFile(wilPath, wil);
    writeFile(wixPath, wix);

    ybmir2::WilParser parser;
    assert(parser.open(wilPath.string(), wixPath.string()));
    assert(parser.imageCount() == imageCount);
    ybmir2::DecodedSprite sprite;
    assert(parser.decodeFrame(0u, sprite));
    assert(sprite.width == 1 && sprite.height == 1);
    assert(sprite.rgba.size() == 4u);
    assert(sprite.rgba[0] == 10u && sprite.rgba[1] == 20u &&
           sprite.rgba[2] == 30u && sprite.rgba[3] == 255u);
    std::cout << "WEMADE 4010-entry #INDX header layout passed\\n";
}
int main() {
    const fs::path dir = fs::temp_directory_path() / "ybmir2_wil_parser_test";
    fs::create_directories(dir);
    runLayout(dir, true);
    runLayout(dir, false);
    runAnniversaryLayout(dir, false);
    runAnniversaryLayout(dir, true);
    runAnniversaryLayout(dir, false, 0u);
    runAnniversaryTruncatedFinalRowPadding(dir);
    runRealWemakeIndexHeader(dir);

    const fs::path wiliPath = dir / "wili.wil";
    const fs::path wixPath = dir / "wili.wix";
    std::vector<uint8_t> wili(64u, 0);
    wili[0] = 'W'; wili[1] = 'I'; wili[2] = 'L'; wili[3] = 'I';
    std::vector<uint8_t> wixBytes(52u, 0);
    wixBytes[0] = 'W'; wixBytes[1] = 'I'; wixBytes[2] = 'X'; wixBytes[3] = 'I';
    writeFile(wiliPath, wili);
    writeFile(wixPath, wixBytes);
    ybmir2::WilParser unsupported;
    assert(!unsupported.open(wiliPath.string(), wixPath.string()));
    assert(unsupported.error().find("WILI") != std::string::npos);
    std::cout << "WILI rejection diagnostic passed\n";
    fs::remove_all(dir);
    return 0;
}
