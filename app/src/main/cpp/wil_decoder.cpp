#include "wil_decoder.h"
#include <array>
#include <cstring>
#include <fstream>
#include <limits>
#include <vector>

namespace {
constexpr std::uint64_t kWilHeader = 56, kWixHeader = 48;
constexpr std::uint32_t kMaxDimension = 8192;
constexpr std::uint64_t kMaxRgbaBytes = 64ULL * 1024ULL * 1024ULL;
constexpr char kWilMagic[] = "#ILIB v1.0-WEMADE Entertainment inc.";
constexpr char kWixMagic[] = "#INDX v1.0-WEMADE Entertainment inc.";

bool u32(std::ifstream& s, std::uint32_t& v) {
    unsigned char b[4]{}; s.read(reinterpret_cast<char*>(b), 4); if (!s) return false;
    v = std::uint32_t(b[0]) | (std::uint32_t(b[1]) << 8U) |
        (std::uint32_t(b[2]) << 16U) | (std::uint32_t(b[3]) << 24U); return true;
}
bool i16(std::ifstream& s, std::int16_t& v) {
    unsigned char b[2]{}; s.read(reinterpret_cast<char*>(b), 2); if (!s) return false;
    const std::uint16_t n = std::uint16_t(b[0]) | (std::uint16_t(b[1]) << 8U);
    v = static_cast<std::int16_t>(n); return true;
}
bool sizeOf(std::ifstream& s, std::uint64_t& n) {
    s.seekg(0, std::ios::end); const auto p = s.tellg(); if (p < 0) return false;
    n = static_cast<std::uint64_t>(p); return true;
}
bool headers(const std::string& wp, const std::string& xp, std::ifstream& w,
             std::ifstream& x, std::uint32_t& count, std::uint32_t& colorCount, std::uint32_t& palSize,
             std::uint64_t& wSize, std::string& error) {
    w.open(wp, std::ios::binary); if (!w) { error = "Cannot open WIL"; return false; }
    x.open(xp, std::ios::binary); if (!x) { error = "Cannot open WIX"; return false; }
    char wm[36]{}, xm[36]{};
    w.read(wm, 36); x.read(xm, 36);
    if (!w || std::memcmp(wm, kWilMagic, 36) != 0) { error = "Invalid WIL signature (#ILIB expected)"; return false; }
    if (!x || std::memcmp(xm, kWixMagic, 36) != 0) { error = "Invalid WIX signature (#INDX expected)"; return false; }
    w.seekg(44, std::ios::beg);
    if (!u32(w, count) || !u32(w, colorCount) || !u32(w, palSize)) { error = "Truncated WIL header"; return false; }
    x.seekg(44, std::ios::beg);
    std::uint32_t ixCount = 0;
    if (!u32(x, ixCount)) { error = "Truncated WIX header"; return false; }
    if (count == 0 || count != ixCount) { error = "WIL/WIX frame count mismatch"; return false; }
    const bool indexed8 = colorCount == 256 && (palSize == 1024 || palSize == 768);
    const bool rgb565 = colorCount == 65536 && palSize == 1024;
    if (!indexed8 && !rgb565) {
        error = "Unsupported pixel format: expected indexed 8-bit or RGB565 16-bit"; return false;
    }
    std::uint64_t xSize = 0;
    if (!sizeOf(w, wSize) || !sizeOf(x, xSize)) { error = "Cannot read resource file size"; return false; }
    if (wSize < kWilHeader + palSize || xSize < kWixHeader + std::uint64_t(count) * 4ULL) {
        error = "Truncated WIL/WIX file"; return false;
    }
    return true;
}
bool frameOffset(std::ifstream& x, std::uint32_t index, std::uint32_t& offset) {
    const std::uint64_t p = kWixHeader + std::uint64_t(index) * 4ULL;
    if (p > std::uint64_t(std::numeric_limits<std::streamoff>::max())) return false;
    x.clear(); x.seekg(static_cast<std::streamoff>(p), std::ios::beg); return u32(x, offset);
}
}

WilVariant WilDecoder::detectVariant(const std::string& path) {
    std::ifstream in(path, std::ios::binary); if (!in) return WilVariant::Unknown;
    std::array<char, 4> m{}; in.read(m.data(), 4);
    if (in.gcount() != 4) return WilVariant::Unknown;
    if (m == std::array<char, 4>{'W','I','L','I'}) return WilVariant::Wili;
    if (m == std::array<char, 4>{'#','I','L','I'}) {
        char b = 0; in.read(&b, 1); return in && b == 'B' ? WilVariant::Legacy : WilVariant::Unknown;
    }
    return WilVariant::Unknown;
}

bool WilDecoder::getFrameCount(const std::string& wp, const std::string& xp,
                               std::uint32_t& count, std::string& error) {
    std::ifstream w, x; std::uint32_t colors = 0, pal = 0; std::uint64_t ws = 0;
    return headers(wp, xp, w, x, count, colors, pal, ws, error);
}

bool WilDecoder::decodeFrame(const std::string& wp, const std::string& xp,
                             std::uint32_t index, WilDecodedFrame& out, std::string& error) {
    std::ifstream w, x; std::uint32_t count = 0, colorCount = 0, palSize = 0; std::uint64_t ws = 0;
    if (!headers(wp, xp, w, x, count, colorCount, palSize, ws, error)) return false;
    if (index >= count) { error = "Frame index out of range"; return false; }
    std::uint32_t offset = 0;
    if (!frameOffset(x, index, offset)) { error = "Cannot read WIX frame offset"; return false; }
    if (offset < kWilHeader + palSize || std::uint64_t(offset) + 8ULL > ws) {
        error = "WIX offset outside WIL data"; return false;
    }
    // WIX entries are not guaranteed to be sorted (observed in ui1.wix).
    // Find the next physical frame boundary by scanning all table entries,
    // not by assuming index + 1 is the next frame in the WIL file.
    std::uint64_t frameLimit = ws;
    for (std::uint32_t i = 0; i < count; ++i) {
        std::uint32_t candidate = 0;
        if (!frameOffset(x, i, candidate)) {
            error = "Cannot read WIX frame offset table"; return false;
        }
        if (candidate > offset && std::uint64_t(candidate) < frameLimit) {
            frameLimit = candidate;
        }
    }
    w.clear(); w.seekg(static_cast<std::streamoff>(offset), std::ios::beg);
    std::int16_t width = 0, height = 0, hotX = 0, hotY = 0;
    if (!i16(w,width) || !i16(w,height) || !i16(w,hotX) || !i16(w,hotY)) {
        error = "Truncated WIL frame header"; return false;
    }
    if (width <= 0 || height <= 0 || std::uint32_t(width) > kMaxDimension ||
        std::uint32_t(height) > kMaxDimension) { error = "Invalid WIL frame dimensions"; return false; }
    const std::uint64_t pixels = std::uint64_t(width) * std::uint64_t(height);
    const bool indexed8 = colorCount == 256;
    const std::uint64_t sourceBytes = pixels * (indexed8 ? 1ULL : 2ULL);
    const std::uint64_t dataAt = std::uint64_t(offset) + 8ULL;
    if (pixels > kMaxRgbaBytes / 4ULL || dataAt > frameLimit || sourceBytes > frameLimit - dataAt) {
        error = "WIL pixel data truncated or exceeds decode limit"; return false;
    }
    std::vector<std::uint8_t> source(static_cast<std::size_t>(sourceBytes));
    w.clear(); w.seekg(static_cast<std::streamoff>(dataAt), std::ios::beg);
    w.read(reinterpret_cast<char*>(source.data()), static_cast<std::streamsize>(source.size()));
    if (!w) { error = "Cannot read WIL pixel data"; return false; }
    std::vector<std::uint8_t> palette;
    if (indexed8) {
        palette.resize(palSize);
        w.clear(); w.seekg(static_cast<std::streamoff>(kWilHeader), std::ios::beg);
        w.read(reinterpret_cast<char*>(palette.data()), static_cast<std::streamsize>(palette.size()));
        if (!w) { error = "Cannot read WIL palette"; return false; }
    }
    out.width = width; out.height = height; out.hotX = hotX; out.hotY = hotY;
    out.rgba.resize(static_cast<std::size_t>(pixels * 4ULL));
    if (indexed8) {
        const bool quad = palSize == 1024; const std::size_t step = quad ? 4U : 3U;
        for (std::size_t i = 0; i < source.size(); ++i) {
            const std::size_t p = std::size_t(source[i]) * step, d = i * 4U;
            out.rgba[d] = palette[p + 2U];
            out.rgba[d + 1U] = palette[p + 1U];
            out.rgba[d + 2U] = palette[p];
            out.rgba[d + 3U] = source[i] == 0 ? 0U : 255U;
        }
    } else {
        for (std::size_t i = 0; i < pixels; ++i) {
            const std::uint16_t packed = std::uint16_t(source[i * 2U]) |
                                         (std::uint16_t(source[i * 2U + 1U]) << 8U);
            const std::uint8_t r5 = static_cast<std::uint8_t>((packed >> 11U) & 0x1fU);
            const std::uint8_t g6 = static_cast<std::uint8_t>((packed >> 5U) & 0x3fU);
            const std::uint8_t b5 = static_cast<std::uint8_t>(packed & 0x1fU);
            const std::size_t d = i * 4U;
            out.rgba[d] = static_cast<std::uint8_t>((std::uint16_t(r5) * 255U + 15U) / 31U);
            out.rgba[d + 1U] = static_cast<std::uint8_t>((std::uint16_t(g6) * 255U + 31U) / 63U);
            out.rgba[d + 2U] = static_cast<std::uint8_t>((std::uint16_t(b5) * 255U + 15U) / 31U);
            out.rgba[d + 3U] = packed == 0 ? 0U : 255U;
        }
    }
    return true;
}
