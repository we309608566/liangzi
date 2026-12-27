#include "mir_canvas.h"
#include <algorithm>
#include <numeric>
namespace ybmir2 {
bool MirCanvas::setup() { ready_ = renderer_.init(); return ready_; }
void MirCanvas::resize(int width, int height) { if (ready_) renderer_.resize(width, height); }
bool MirCanvas::preloadFrame(uint32_t frameIndex, const DecodedSprite& sprite) {
    return ready_ && renderer_.preloadSprite(frameIndex, sprite, true);
}
bool MirCanvas::preloadLibraryFrame(uint32_t libraryId, uint32_t frameIndex, const DecodedSprite& sprite) {
    const uint64_t key = (uint64_t(libraryId) << 32) | uint64_t(frameIndex);
    return ready_ && renderer_.preloadSprite(key, sprite, true);
}
bool MirCanvas::hasCachedLibraryFrame(uint32_t libraryId, uint32_t frameIndex) const {
    const uint64_t key = (uint64_t(libraryId) << 32) | uint64_t(frameIndex);
    return ready_ && renderer_.hasTexture(key);
}
void MirCanvas::releaseLibraryFrame(uint32_t libraryId, uint32_t frameIndex) {
    const uint64_t key = (uint64_t(libraryId) << 32) | uint64_t(frameIndex);
    if (ready_) renderer_.releaseSprite(key);
}
void MirCanvas::releaseLibrary(uint32_t libraryId) {
    if (ready_) renderer_.releaseLibrary(libraryId);
}
bool MirCanvas::hasCachedFrame(uint32_t frameIndex) const {
    return ready_ && renderer_.hasTexture(frameIndex);
}
void MirCanvas::releaseFrame(uint32_t frameIndex) {
    if (ready_) renderer_.releaseSprite(frameIndex);
}
void MirCanvas::renderCached(uint32_t frameIndex, float anchorX, float anchorY) {
    if (!ready_) return;
    renderer_.clear();
    renderer_.drawCachedSprite(frameIndex, anchorX, anchorY);
}
void MirCanvas::render(uint32_t frameIndex, const DecodedSprite& sprite, float anchorX, float anchorY) {
    if (!ready_) return;
    renderer_.clear();
    renderer_.drawSprite(frameIndex, sprite, anchorX, anchorY);
}
void MirCanvas::renderScene(const std::vector<SpriteDrawCommand>& commands, float anchorX, float anchorY, bool clearBeforeDraw) {
    if (!ready_) return;
    if (clearBeforeDraw) renderer_.clear();
    // Stable sorting preserves insertion order for sprites on the same world-Y.
    std::vector<size_t> order(commands.size());
    std::iota(order.begin(), order.end(), size_t{0});
    std::stable_sort(order.begin(), order.end(), [&commands](size_t a, size_t b) {
        if (commands[a].layerOrder != commands[b].layerOrder)
            return commands[a].layerOrder < commands[b].layerOrder;
        return commands[a].sortY < commands[b].sortY;
    });
    for (const size_t index : order) {
        const auto& command = commands[index];
        const float x = anchorX + command.offsetX;
        const float y = anchorY + command.offsetY;
        const uint64_t key = (uint64_t(command.libraryId) << 32) | uint64_t(command.frameIndex);
        if (command.useCachedTexture) renderer_.drawCachedSpriteAtOrigin(key, x, y);
        else renderer_.drawSpriteAtOrigin(key, command.sprite, x, y);
    }
}
void MirCanvas::clearTextures() { if (ready_) renderer_.clearTextures(); }
void MirCanvas::release() { renderer_.release(); ready_ = false; }
}
