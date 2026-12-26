#pragma once
#include "../sprite/wil_parser.h"
#include <GLES2/gl2.h>
#include <unordered_map>
#include <cstdint>
namespace ybmir2 {
class GLRenderer {
public:
    bool init();
    void resize(int width, int height);
    void clear();
    bool preloadSprite(uint64_t key, const DecodedSprite& sprite, bool pinForWindow = false);
    bool hasTexture(uint64_t key) const;
    void releaseSprite(uint64_t key);
    void releaseLibrary(uint32_t libraryId);
    void drawCachedSprite(uint64_t key, float anchorX, float anchorY);
    void drawSprite(uint64_t key, const DecodedSprite& sprite, float anchorX, float anchorY);
    // Draw a part relative to one shared actor/world origin using Delphi px/py offsets.
    void drawSpriteAtOrigin(uint64_t key, const DecodedSprite& sprite, float originX, float originY);
    void drawCachedSpriteAtOrigin(uint64_t key, float originX, float originY);
    void clearTextures();
    void release();
private:
    struct Texture { GLuint id = 0; int width = 0; int height = 0; int hotX = 0; int hotY = 0; uint32_t pinCount = 0; };
    GLuint program_ = 0;
    GLint position_ = -1, uv_ = -1, sampler_ = -1, viewport_ = -1;
    int width_ = 1, height_ = 1;
    std::unordered_map<uint64_t, Texture> textures_;
};
}
