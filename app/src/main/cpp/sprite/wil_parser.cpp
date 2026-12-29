#include "wil_parser.h"

#include <cerrno>
#include <climits>
#include <cstring>
#include <fcntl.h>
#include <limits>
#include <sys/stat.h>
#include <unistd.h>

namespace {
constexpr uint64_t kWilHeaderBytes = 56;
constexpr uint64_t kPaletteBytes = 1024;
constexpr uint32_t kPaletteEntries = 256;
constexpr uint64_t kFrameHeaderBytes = 8;
const char kWilSignature[] = "#ILIB v1.0-WEMADE Entertainment inc.";

bool readExactAt(int fd, void* dst, size_t bytes, uint64_t offset) {
    auto* out = static_cast<uint8_t*>(dst);
    size_t done = 0;
    while (done < bytes) {
        const ssize_t n = pread(fd, out + done, bytes - done,
                                static_cast<off_t>(offset + done));
        if (n < 0 && errno == EINTR) continue;
        if (n <= 0) return false;
        done += static_cast<size_t>(n);
    }
    return true;
}
uint32_t u32le(const uint8_t* p) {
    return static_cast<uint32_t>(p[0]) |
           (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) |
           (static_cast<uint32_t>(p[3]) << 24);
}
int16_t i16le(const uint8_t* p) {
    const uint16_t value = static_cast<uint16_t>(p[0]) |
                           (static_cast<uint16_t>(p[1]) << 8);
    int16_t result;
    std::memcpy(&result, &value, sizeof(result));
    return result;
}
void setError(std::string* error, const char* message) {
    if (error) *error = message;
}
}

WilParser::~WilParser() { close(); }

void WilParser::close() {
    if (fd_ >= 0) ::close(fd_);
    fd_ = -1;
    fileLength_ = 0;
    offsets_.clear();
    palette_.clear();
}

bool WilParser::openFd(int fd, uint64_t wilLength,
                       const std::vector<uint64_t>& wixOffsets,
                       std::string* error) {
    close();
    if (fd < 0 || wilLength < kWilHeaderBytes + kPaletteBytes) {
        setError(error, "WIL descriptor or file length is invalid");
        return false;
    }
    if (wixOffsets.empty()) {
        setError(error, "WIX index contains no frame offsets");
        return false;
    }
    int owned = ::dup(fd);
    if (owned < 0) {
        setError(error, "could not duplicate WIL file descriptor");
        return false;
    }

    uint8_t header[kWilHeaderBytes]{};
    if (!readExactAt(owned, header, sizeof(header), 0)) {
        ::close(owned);
        setError(error, "WIL header is truncated");
        return false;
    }
    if (std::memcmp(header, kWilSignature, sizeof(kWilSignature) - 1) != 0) {
        ::close(owned);
        setError(error, "unsupported WIL signature (WILI is not accepted)");
        return false;
    }

    const uint32_t declaredFrames = u32le(header + 44);
    const uint32_t paletteCount = u32le(header + 48);
    const uint32_t paletteLength = u32le(header + 52);
    if (declaredFrames == 0 || declaredFrames != wixOffsets.size()) {
        ::close(owned);
        setError(error, "WIL/WIX frame count mismatch");
        return false;
    }
    if (paletteCount != kPaletteEntries || paletteLength != kPaletteBytes) {
        ::close(owned);
        setError(error, "unsupported embedded WIL palette metadata");
        return false;
    }
    const uint64_t firstFrame = kWilHeaderBytes + kPaletteBytes;
    const uint64_t firstFrame = kWilHeaderBytes + kPaletteBytes;
    if (wixOffsets.front() != firstFrame) {
        ::close(owned);
        setError(error, "first WIX offset does not match header plus embedded palette");
        return false;
    }
    std::vector<uint64_t> checked;
    checked.reserve(wixOffsets.size());
    uint64_t previous = 0;
    for (size_t i = 0; i < wixOffsets.size(); ++i) {
        const uint64_t offset = wixOffsets[i];
        if (offset < firstFrame || offset >= wilLength || (i && offset <= previous)) {
            ::close(owned);
            setError(error, "WIX frame offsets are out of range or not strictly increasing");
            return false;
        }
        checked.push_back(offset);
        previous = offset;
    }

    std::vector<WilPaletteEntry> palette(kPaletteEntries);
    if (!readExactAt(owned, palette.data(), kPaletteBytes, kWilHeaderBytes)) {
        ::close(owned);
        setError(error, "embedded WIL palette is truncated");
        return false;
    }

    fd_ = owned;
    fileLength_ = wilLength;
    offsets_ = std::move(checked);
    palette_ = std::move(palette);
    return true;
}

bool WilParser::decodeIndexedFrame(size_t index, WilDecodedFrame* out,
                                   std::string* error) const {
    if (!out || fd_ < 0 || index >= offsets_.size()) {
        setError(error, "frame index or parser state is invalid");
        return false;
    }
    const uint64_t begin = offsets_[index];
    const uint64_t end = index + 1 < offsets_.size() ? offsets_[index + 1] : fileLength_;
    if (end <= begin || end - begin < kFrameHeaderBytes) {
        setError(error, "frame record is truncated");
        return false;
    }
    uint8_t meta[kFrameHeaderBytes]{};
    if (!readExactAt(fd_, meta, sizeof(meta), begin)) {
        setError(error, "could not read frame metadata");
        return false;
    }
    const int16_t width = i16le(meta);
    const int16_t height = i16le(meta + 2);
    const int16_t hotX = i16le(meta + 4);
    const int16_t hotY = i16le(meta + 6);
    if (width <= 0 || height <= 0) {
        setError(error, "frame dimensions are not positive");
        return false;
    }
    const uint64_t pixelBytes = static_cast<uint64_t>(width) *
                                static_cast<uint64_t>(height);
    if (pixelBytes > static_cast<uint64_t>(INT_MAX) ||
        kFrameHeaderBytes + pixelBytes != end - begin) {
        setError(error, "frame pixel length does not match its WIX boundary");
        return false;
    }
    WilDecodedFrame decoded;
    decoded.width = width;
    decoded.height = height;
    decoded.hotX = hotX;
    decoded.hotY = hotY;
    decoded.indices.resize(static_cast<size_t>(pixelBytes));
    if (!readExactAt(fd_, decoded.indices.data(), decoded.indices.size(),
                     begin + kFrameHeaderBytes)) {
        setError(error, "frame pixel payload is truncated");
        return false;
    }
    *out = std::move(decoded);
    return true;
}
