#include "MirEngineCore.h"

#include <algorithm>
#include <cctype>
#include <utility>

namespace mir2 {
namespace {
std::string normalizeName(std::string value) {
    std::transform(value.begin(), value.end(), value.begin(),
                   [](unsigned char c) { return static_cast<char>(std::tolower(c)); });
    return value;
}
} // namespace

TPalette::TPalette() {
    colors_[TRANSPARENT_INDEX].a = 0;
}

void TPalette::set(const std::array<TColor, COLOR_COUNT>& colors) {
    colors_ = colors;
    colors_[TRANSPARENT_INDEX].a = 0;
}

const TColor& TPalette::at(uint8_t index) const {
    return colors_[index];
}

TSpriteLib::TSpriteLib(std::string libraryName)
    : name_(std::move(libraryName)) {}

void TSpriteLib::setSourcePath(std::string path) {
    std::lock_guard<std::mutex> lock(mutex_);
    sourcePath_ = std::move(path);
    sourceFile_ = std::make_shared<std::ifstream>(sourcePath_, std::ios::binary);
    if (!sourceFile_->good()) sourceFile_.reset();
}

std::string TSpriteLib::sourcePath() const {
    std::lock_guard<std::mutex> lock(mutex_);
    return sourcePath_;
}

TPalette TSpriteLib::palette() const {
    std::lock_guard<std::mutex> lock(mutex_);
    return palette_;
}

bool TSpriteLib::readSourceAt(uint64_t offset, uint8_t* output, size_t size) {
    if (!output || size == 0) return false;
    std::lock_guard<std::mutex> lock(mutex_);
    if (!sourceFile_) return false;
    sourceFile_->clear();
    sourceFile_->seekg(static_cast<std::streamoff>(offset), std::ios::beg);
    if (!sourceFile_->good()) return false;
    sourceFile_->read(reinterpret_cast<char*>(output), static_cast<std::streamsize>(size));
    return sourceFile_->gcount() == static_cast<std::streamsize>(size);
}

void TSpriteLib::setIndex(std::vector<TSprite> index) {
    std::lock_guard<std::mutex> lock(mutex_);
    index_ = std::move(index);
    bitmapCache_.clear();
    lru_.clear();
    cachedBytes_ = 0;
}

size_t TSpriteLib::spriteCount() const {
    std::lock_guard<std::mutex> lock(mutex_);
    return index_.size();
}

bool TSpriteLib::spriteAt(uint32_t index, TSprite& out) const {
    std::lock_guard<std::mutex> lock(mutex_);
    if (index >= index_.size()) return false;
    out = index_[index];
    return true;
}

void TSpriteLib::setPalette(const TPalette& palette) {
    std::lock_guard<std::mutex> lock(mutex_);
    palette_ = palette;
}

bool TSpriteLib::cacheBitmap(
    uint32_t index, std::shared_ptr<const TSpriteBitmap> bitmapValue) {
    if (!bitmapValue || !bitmapValue->valid()) return false;
    std::lock_guard<std::mutex> lock(mutex_);
    if (index >= index_.size()) return false;

    auto found = bitmapCache_.find(index);
    if (found != bitmapCache_.end()) {
        cachedBytes_ -= found->second.bitmap->byteSize();
        lru_.erase(found->second.lru);
        bitmapCache_.erase(found);
    }
    lru_.push_front(index);
    cachedBytes_ += bitmapValue->byteSize();
    bitmapCache_.emplace(index, CacheEntry{std::move(bitmapValue), lru_.begin()});
    return true;
}

std::shared_ptr<const TSpriteBitmap> TSpriteLib::bitmap(uint32_t index) {
    std::lock_guard<std::mutex> lock(mutex_);
    auto found = bitmapCache_.find(index);
    if (found == bitmapCache_.end()) return {};
    lru_.erase(found->second.lru);
    lru_.push_front(index);
    found->second.lru = lru_.begin();
    return found->second.bitmap;
}

size_t TSpriteLib::cachedBitmapBytes() const {
    std::lock_guard<std::mutex> lock(mutex_);
    return cachedBytes_;
}

size_t TSpriteLib::evictBitmapsTo(size_t targetBytes) {
    std::lock_guard<std::mutex> lock(mutex_);
    size_t evicted = 0;
    while (cachedBytes_ > targetBytes && !lru_.empty()) {
        const uint32_t index = lru_.back();
        lru_.pop_back();
        auto found = bitmapCache_.find(index);
        if (found == bitmapCache_.end()) continue;
        cachedBytes_ -= found->second.bitmap->byteSize();
        bitmapCache_.erase(found);
        ++evicted;
    }
    return evicted;
}

void TSpriteLib::clearBitmapCache() {
    std::lock_guard<std::mutex> lock(mutex_);
    bitmapCache_.clear();
    lru_.clear();
    cachedBytes_ = 0;
}

std::shared_ptr<TSpriteLib> TSpriteManager::getOrCreate(
    const std::string& libraryName) {
    const std::string key = normalizeName(libraryName);
    std::lock_guard<std::mutex> lock(mutex_);
    auto& library = libraries_[key];
    if (!library) library = std::make_shared<TSpriteLib>(libraryName);
    return library;
}

std::shared_ptr<TSpriteLib> TSpriteManager::find(
    const std::string& libraryName) const {
    std::lock_guard<std::mutex> lock(mutex_);
    auto found = libraries_.find(normalizeName(libraryName));
    return found == libraries_.end() ? std::shared_ptr<TSpriteLib>{} : found->second;
}

size_t TSpriteManager::libraryCount() const {
    std::lock_guard<std::mutex> lock(mutex_);
    return libraries_.size();
}

size_t TSpriteManager::evictDecodedBitmaps(size_t targetBytesPerLibrary) {
    std::vector<std::shared_ptr<TSpriteLib>> libraries;
    {
        std::lock_guard<std::mutex> lock(mutex_);
        libraries.reserve(libraries_.size());
        for (const auto& item : libraries_) libraries.push_back(item.second);
    }
    size_t evicted = 0;
    for (const auto& library : libraries)
        evicted += library->evictBitmapsTo(targetBytesPerLibrary);
    return evicted;
}

MirViewport::MirViewport(int logicalWidth, int logicalHeight)
    : logicalWidth_(std::max(1, logicalWidth)),
      logicalHeight_(std::max(1, logicalHeight)) {
    resize(1, 1);
}

void MirViewport::resize(int surfaceWidth, int surfaceHeight) {
    surfaceWidth_ = std::max(1, surfaceWidth);
    surfaceHeight_ = std::max(1, surfaceHeight);
    scale_ = std::min(static_cast<float>(surfaceWidth_) / logicalWidth_,
                      static_cast<float>(surfaceHeight_) / logicalHeight_);
    offsetX_ = (surfaceWidth_ - logicalWidth_ * scale_) * 0.5f;
    offsetY_ = (surfaceHeight_ - logicalHeight_ * scale_) * 0.5f;
}

bool MirViewport::toScreen(float logicalX, float logicalY,
                           float& screenX, float& screenY) const {
    screenX = offsetX_ + logicalX * scale_;
    screenY = offsetY_ + logicalY * scale_;
    return logicalX >= 0.0f && logicalY >= 0.0f &&
           logicalX < logicalWidth_ && logicalY < logicalHeight_;
}

bool MirViewport::toLogical(float screenX, float screenY,
                            float& logicalX, float& logicalY) const {
    logicalX = (screenX - offsetX_) / scale_;
    logicalY = (screenY - offsetY_) / scale_;
    return screenX >= offsetX_ && screenY >= offsetY_ &&
           screenX < offsetX_ + logicalWidth_ * scale_ &&
           screenY < offsetY_ + logicalHeight_ * scale_;
}

MirCanvas::MirCanvas(int logicalWidth, int logicalHeight)
    : viewport_(logicalWidth, logicalHeight) {}

void MirCanvas::resize(int surfaceWidth, int surfaceHeight) {
    viewport_.resize(surfaceWidth, surfaceHeight);
}

void MirCanvas::beginFrame() {
    commands_.clear();
    nextOrder_ = 0;
}

void MirCanvas::submit(MirDrawCommand command) {
    command.order = nextOrder_++;
    commands_.push_back(std::move(command));
}

std::vector<MirDrawCommand> MirCanvas::takeOrderedCommands() {
    std::stable_sort(commands_.begin(), commands_.end(),
                     [](const MirDrawCommand& a, const MirDrawCommand& b) {
        if (a.layer != b.layer)
            return static_cast<uint8_t>(a.layer) < static_cast<uint8_t>(b.layer);
        if (a.layer == MirRenderLayer::Actor && a.sortY != b.sortY)
            return a.sortY < b.sortY;
        return a.order < b.order;
    });
    std::vector<MirDrawCommand> ordered;
    ordered.swap(commands_);
    return ordered;
}

} // namespace mir2
