#pragma once
#include "../sprite/wil_parser.h"
#include "gl_render.h"
#include <vector>
#include <cstdint>

namespace ybmir2 {
struct SpriteDrawCommand {
    uint32_t frameIndex = 0;
    uint32_t libraryId = 0;
    int32_t layerOrder = 0;
    float offsetX = 0.0f;
    float offsetY = 0.0f;
    float sortY = 0.0f;
    DecodedSprite sprite;
    bool useCachedTexture = false;
};

class MirCanvas {
public:
    bool setup();
    void resize(int width, int height);
    bool preloadFrame(uint32_t frameIndex, const DecodedSprite& sprite);
    bool hasCachedFrame(uint32_t frameIndex) const;
    void releaseFrame(uint32_t frameIndex);
    bool preloadLibraryFrame(uint32_t libraryId, uint32_t frameIndex, const DecodedSprite& sprite);
    bool hasCachedLibraryFrame(uint32_t libraryId, uint32_t frameIndex) const;
    void releaseLibraryFrame(uint32_t libraryId, uint32_t frameIndex);
    void releaseLibrary(uint32_t libraryId);
    void renderCached(uint32_t frameIndex, float anchorX, float anchorY);
    void render(uint32_t frameIndex, const DecodedSprite& sprite, float anchorX, float anchorY);
    // Draw multiple independent sprites in stable world-Y order in one canvas frame.
    void renderScene(const std::vector<SpriteDrawCommand>& commands, float anchorX, float anchorY, bool clearBeforeDraw = true);
    void clearTextures();
    void release();
private:
    GLRenderer renderer_;
    bool ready_ = false;
};
}
