#include "mir_canvas.h"
namespace ybmir2 {
bool MirCanvas::setup() { ready_ = renderer_.init(); return ready_; }
void MirCanvas::resize(int width, int height) { if (ready_) renderer_.resize(width, height); }
void MirCanvas::render(uint32_t frameIndex, const DecodedSprite& sprite, float anchorX, float anchorY) {
    if (!ready_) return;
    renderer_.clear();
    renderer_.drawSprite(frameIndex, sprite, anchorX, anchorY);
}
void MirCanvas::clearTextures() { if (ready_) renderer_.clearTextures(); }
void MirCanvas::release() { renderer_.release(); ready_ = false; }
}
