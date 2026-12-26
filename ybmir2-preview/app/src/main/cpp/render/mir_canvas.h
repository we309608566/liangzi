#pragma once
#include "../sprite/wil_parser.h"
#include "gl_render.h"
namespace ybmir2 {
class MirCanvas {
public:
    bool setup();
    void resize(int width, int height);
    bool preloadFrame(uint32_t frameIndex, const DecodedSprite& sprite);
    bool hasCachedFrame(uint32_t frameIndex) const;
    void releaseFrame(uint32_t frameIndex);
    void renderCached(uint32_t frameIndex, float anchorX, float anchorY);
    void render(uint32_t frameIndex, const DecodedSprite& sprite, float anchorX, float anchorY);
    void clearTextures();
    void release();
private:
    GLRenderer renderer_;
    bool ready_ = false;
};
}
