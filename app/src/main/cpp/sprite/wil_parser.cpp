#include "wil_parser.h"
#include <algorithm>
#include <cstring>
#include <fstream>
#include <limits>
#include <utility>

namespace ybmir2 {
namespace {
uint16_t u16(const uint8_t* p) { return uint16_t(p[0]) | (uint16_t(p[1]) << 8); }
int16_t i16(const uint8_t* p) { return static_cast<int16_t>(u16(p)); }
uint32_t u32(const uint8_t* p) {
    return uint32_t(p[0]) | (uint32_t(p[1]) << 8) |
           (uint32_t(p[2]) << 16) | (uint32_t(p[3]) << 24);
}
bool isHeaderTitle(const uint8_t* header, const char* magic) {
    if (std::memcmp(header, magic, 5) == 0) return true;
    // Delphi String[40] is a Pascal short string: one length byte followed
    // by up to 40 title bytes. Integer fields then align to offset 44.
    const uint8_t length = header[0];
    if (length == 0u || length > 40u) return false;
    for (uint8_t i = 0; i < length; ++i) {
        const uint8_t ch = header[1u + i];
        if (ch < 0x20u || ch > 0x7eu) return false;
    }
    return true;
}
bool readAt(std::ifstream& f, uint64_t offset, uint8_t* dst, size_t size) {
    if (offset > uint64_t(std::numeric_limits<std::streamoff>::max())) return false;
    f.clear();
    f.seekg(static_cast<std::streamoff>(offset), std::ios::beg);
    if (!f.good()) return false;
    f.read(reinterpret_cast<char*>(dst), static_cast<std::streamsize>(size));
    return f.gcount() == static_cast<std::streamsize>(size);
}
}

bool WilParser::open(const std::string& wilPath, const std::string& wixPath) {
    close();
    std::ifstream wil(wilPath, std::ios::binary);
    std::ifstream wix(wixPath, std::ios::binary);
    if (!wil || !wix) { error_ = "WIL/WIX pair cannot be opened"; return false; }

    wil.seekg(0, std::ios::end);
    wix.seekg(0, std::ios::end);
    const auto ws = wil.tellg();
    const auto xs = wix.tellg();
    if (ws == std::streampos(-1) || xs == std::streampos(-1)) {
        error_ = "Cannot determine WIL/WIX size"; return false;
    }
    wilSize_ = static_cast<uint64_t>(ws);
    const uint64_t wixSize = static_cast<uint64_t>(xs);
    // Diagnose the observed WILI variant before applying size rules belonging
    // to the other formats, so even a short WILI file gets the correct message.
    uint8_t signature[4]{};
    if (wilSize_ >= sizeof(signature) && readAt(wil, 0, signature, sizeof(signature)) &&
        std::memcmp(signature, "WILI", 4) == 0) {
        error_ = "WILI header detected; this variant is not yet structurally verified";
        format_ = "WILI (unsupported)";
        return false;
    }
    if (wilSize_ < 56u + 1024u || wixSize < 48u) {
        error_ = "WIL/WIX file is shorter than the minimum supported header"; return false;
    }

    uint8_t wh[60]{};
    if (!readAt(wil, 0, wh, sizeof(wh))) {
        error_ = "Cannot read WIL header"; return false;
    }

    // Two distinct supported families are deliberately kept separate:
    // 1) the literal #ILIB/#INDX anniversary layout used by the existing Android
    //    engine, and 2) Delphi TWMImageHeader/TWMIndexHeader Pascal short strings.
    const bool anniversary = std::memcmp(wh, "#ILIB", 5) == 0;
    const uint32_t count = u32(wh + 44);
    if (count == 0 || count > 1000000u) {
        error_ = "Invalid WIL image count"; return false;
    }

    uint32_t wixHeaderSize = 0;
    uint64_t pixelDataStart = 0;
    if (anniversary) {
        // Preserve the existing NativeEngine.cpp #ILIB rules exactly: the
        // version field is at +40; WIL/WIX headers are 56/48 bytes; records
        // are 12 bytes for version 0 and 8 bytes otherwise.
        const uint32_t colorCountRaw = u32(wh + 48);
        const uint32_t colorCount = (colorCountRaw < 1u || colorCountRaw > 65536u)
            ? 256u : colorCountRaw;
        const uint32_t versionFlag = u32(wh + 40);
        wilHeaderSize_ = 56u;
        wixHeaderSize = 48u;
        recordSize_ = versionFlag == 0u ? 12u : 8u;
        bytesPerPixel_ = colorCount > 256u ? 2u : 1u;
        pixelDataStart = 1080u;
        format_ = "#ILIB/#INDX anniversary";
    } else {
        // Delphi String[40] is a Pascal short string (length byte + text),
        // with integer fields aligned so ImageCount is at byte 44.
        if (!isHeaderTitle(wh, "#ILIB")) {
            error_ = "Unsupported WIL title; expected #ILIB or a Delphi String[40] title";
            format_ = "unknown";
            return false;
        }
        const uint32_t versionFlag = u32(wh + 56);
        const bool legacy = versionFlag == 0u;
        wilHeaderSize_ = legacy ? 56u : 60u;
        wixHeaderSize = legacy ? 48u : 52u;
        recordSize_ = legacy ? 8u : 12u;
        bytesPerPixel_ = 1u;
        pixelDataStart = uint64_t(wilHeaderSize_) + 1024u;
        format_ = legacy ? "Delphi WIL/WIX legacy layout" : "Delphi WIL/WIX current layout";
    }

    if (wilSize_ < pixelDataStart || wixSize < wixHeaderSize + 4u) {
        error_ = "WIL palette or WIX index header is truncated"; return false;
    }
    uint8_t xh[52]{};
    if (!readAt(wix, 0, xh, wixHeaderSize)) {
        error_ = "Cannot read WIX header"; return false;
    }
    if (anniversary) {
        if (std::memcmp(xh, "#INDX", 5) != 0) {
            error_ = "Anniversary WIL requires a paired #INDX WIX file"; return false;
        }
    } else if (!isHeaderTitle(xh, "#INDX")) {
        error_ = "Unsupported WIX title; expected #INDX or a Delphi String[40] title";
        return false;
    }

    const uint32_t indexCount = u32(xh + 44);
    if ((anniversary ? indexCount != count : indexCount < count) ||
        indexCount > 1000000u ||
        uint64_t(wixHeaderSize) + uint64_t(indexCount) * 4u > wixSize) {
        error_ = "WIX index count or table length does not match WIL"; return false;
    }
    if (!readAt(wil, wilHeaderSize_, palette_.data(), palette_.size())) {
        error_ = "Cannot read WIL palette"; return false;
    }

    std::vector<uint32_t> parsed(indexCount);
    for (uint32_t i = 0; i < indexCount; ++i) {
        uint8_t b[4]{};
        if (!readAt(wix, uint64_t(wixHeaderSize) + uint64_t(i) * 4u, b, sizeof(b))) {
            error_ = "Truncated WIX offset table"; return false;
        }
        const uint32_t offset = u32(b);
        parsed[i] = offset;
        if (i >= count) continue;
        if (offset == 0u || (anniversary && offset < pixelDataStart)) continue;
        if (offset < pixelDataStart || uint64_t(offset) + recordSize_ > wilSize_) {
            error_ = "WIX contains an offset outside the WIL image-data region"; return false;
        }
        uint8_t info[12]{};
        if (!readAt(wil, offset, info, recordSize_)) {
            error_ = "Cannot read sprite record"; return false;
        }
        const int w = i16(info), h = i16(info + 2);
        if (w == 0 && h == 0) continue;
        if (w <= 0 || h <= 0 || w > 8192 || h > 8192) {
            error_ = "Invalid sprite dimensions in WIL record"; return false;
        }
        const uint64_t stride = ((uint64_t(w) * bytesPerPixel_ * 8u + 31u) / 32u) * 4u;
        const uint64_t rowBytes = uint64_t(w) * bytesPerPixel_;
        // Some verified WEMADE libraries omit only the final row's trailing
        // DWORD padding at end-of-file. All pixel bytes must still be present.
        const uint64_t minimumPixelBytes = stride * uint64_t(h - 1) + rowBytes;
        if (uint64_t(offset) + recordSize_ + minimumPixelBytes > wilSize_) {
            error_ = "Sprite pixel payload extends beyond WIL file"; return false;
        }
    }
    offsets_ = std::move(parsed);
    imageCount_ = count;
    wilPath_ = wilPath;
    error_.clear();
    return true;
}

void WilParser::close() {
    wilPath_.clear(); offsets_.clear(); wilSize_ = 0; imageCount_ = 0;
    wilHeaderSize_ = recordSize_ = bytesPerPixel_ = 0;
    palette_.fill(0); error_.clear(); format_.clear();
}

uint32_t WilParser::imageCount() const { return imageCount_; }

bool WilParser::getFrameInfo(uint32_t index, SpriteFrameInfo& out) const {
    if (index >= imageCount_ || index >= offsets_.size() || offsets_[index] < 1080u || wilPath_.empty()) return false;
    std::ifstream wil(wilPath_, std::ios::binary);
    if (!wil) return false;
    uint8_t info[12]{};
    const uint32_t offset = offsets_[index];
    if (!readAt(wil, offset, info, recordSize_)) return false;
    out = {offset, i16(info), i16(info + 2), i16(info + 4), i16(info + 6), recordSize_};
    return out.width > 0 && out.height > 0;
}

bool WilParser::decodeFrame(uint32_t index, DecodedSprite& out) const {
    SpriteFrameInfo meta;
    if (!getFrameInfo(index, meta)) return false;
    const uint64_t stride = ((uint64_t(meta.width) * bytesPerPixel_ * 8u + 31u) / 32u) * 4u;
    const uint64_t payloadSize = stride * uint64_t(meta.height);
    const uint64_t rowBytes = uint64_t(meta.width) * bytesPerPixel_;
    const uint64_t minimumPayloadSize = stride * uint64_t(meta.height - 1) + rowBytes;
    if (payloadSize > 16ull * 1024ull * 1024ull) return false;
    std::ifstream wil(wilPath_, std::ios::binary);
    if (!wil) return false;
    const uint64_t payloadOffset = uint64_t(meta.offset) + meta.recordSize;
    if (payloadOffset > wilSize_ || wilSize_ - payloadOffset < minimumPayloadSize) return false;
    const uint64_t availablePayloadSize = std::min(payloadSize, wilSize_ - payloadOffset);
    // Zero-fill absent trailing row padding; pixel bytes remain mandatory.
    std::vector<uint8_t> indexed(static_cast<size_t>(payloadSize), 0);
    if (!readAt(wil, payloadOffset, indexed.data(), static_cast<size_t>(availablePayloadSize))) return false;

    out = {};
    out.width = meta.width; out.height = meta.height; out.hotX = meta.hotX; out.hotY = meta.hotY;
    const uint64_t pixels = uint64_t(meta.width) * uint64_t(meta.height);
    if (pixels > 4ull * 1024ull * 1024ull) return false;
    out.rgba.resize(static_cast<size_t>(pixels * 4u));
    for (int y = 0; y < meta.height; ++y) {
        for (int x = 0; x < meta.width; ++x) {
            const size_t src = size_t(meta.height - 1 - y) * static_cast<size_t>(stride) +
                               size_t(x) * bytesPerPixel_;
            const size_t dst = (size_t(y) * size_t(meta.width) + size_t(x)) * 4u;
            if (bytesPerPixel_ == 1u) {
                const uint8_t pi = indexed[src];
                const size_t p = size_t(pi) * 4u;
                out.rgba[dst] = palette_[p + 2];
                out.rgba[dst + 1] = palette_[p + 1];
                out.rgba[dst + 2] = palette_[p];
                out.rgba[dst + 3] = pi == 0 ? 0 : 255;
            } else {
                const uint16_t value = u16(indexed.data() + src);
                if (value == 0) {
                    out.rgba[dst] = out.rgba[dst + 1] = out.rgba[dst + 2] = out.rgba[dst + 3] = 0;
                } else {
                    const uint8_t r5 = uint8_t((value >> 11) & 31u);
                    const uint8_t g6 = uint8_t((value >> 5) & 63u);
                    const uint8_t b5 = uint8_t(value & 31u);
                    out.rgba[dst] = uint8_t((r5 << 3) | (r5 >> 2));
                    out.rgba[dst + 1] = uint8_t((g6 << 2) | (g6 >> 4));
                    out.rgba[dst + 2] = uint8_t((b5 << 3) | (b5 >> 2));
                    out.rgba[dst + 3] = 255;
                }
            }
        }
    }
    return true;
}
} // namespace ybmir2
