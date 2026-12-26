#include "mir_canvas.h"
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
void MirCanvas::clearTextures() { if (ready_) renderer_.clearTextures(); }
void MirCanvas::release() { renderer_.release(); ready_ = false; }
}
