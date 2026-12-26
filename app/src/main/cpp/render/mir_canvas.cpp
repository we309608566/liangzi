#include "mir_canvas.h"
#include <algorithm>
#include <numeric>
namespace ybmir2 {
bool MirCanvas::setup() { ready_ = renderer_.init(); return ready_; }
void MirCanvas::resize(int width, int height) { if (ready_) renderer_.resize(width, height); }
bool MirCanvas::preloadFrame(uint32_t frameIndex, const DecodedSprite& sprite) {
    return ready_ && renderer_.preloadSprite(frameIndex, sprite, true);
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
void MirCanvas::renderScene(const std::vector<SpriteDrawCommand>& commands, float anchorX, float anchorY) {
    if (!ready_) return;
    renderer_.clear();
    // Stable sorting preserves insertion order for sprites on the same world-Y.
    std::vector<size_t> order(commands.size());
    std::iota(order.begin(), order.end(), size_t{0});
    std::stable_sort(order.begin(), order.end(), [&commands](size_t a, size_t b) {
        return commands[a].offsetY < commands[b].offsetY;
    });
    for (const size_t index : order) {
        const auto& command = commands[index];
        const float x = anchorX + command.offsetX;
        const float y = anchorY + command.offsetY;
        if (command.useCachedTexture) renderer_.drawCachedSprite(command.frameIndex, x, y);
        else renderer_.drawSprite(command.frameIndex, command.sprite, x, y);
    }
}
void MirCanvas::clearTextures() { if (ready_) renderer_.clearTextures(); }
void MirCanvas::release() { renderer_.release(); ready_ = false; }
}
