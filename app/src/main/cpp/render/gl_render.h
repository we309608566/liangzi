#pragma once
#include "../sprite/wil_parser.h"
#include <GLES2/gl2.h>
#include <unordered_map>
namespace ybmir2 {
class GLRenderer {
public:
    bool init();
    void resize(int width, int height);
    void clear();
    bool preloadSprite(uint32_t index, const DecodedSprite& sprite, bool pinForWindow = false);
    bool hasTexture(uint32_t index) const;
    void releaseSprite(uint32_t index);
    void drawCachedSprite(uint32_t index, float anchorX, float anchorY);
    void drawSprite(uint32_t index, const DecodedSprite& sprite, float anchorX, float anchorY);
    void clearTextures();
    void release();
private:
    struct Texture { GLuint id = 0; int width = 0; int height = 0; int hotX = 0; int hotY = 0; uint32_t pinCount = 0; };
    GLuint program_ = 0;
    GLint position_ = -1, uv_ = -1, sampler_ = -1, viewport_ = -1;
    int width_ = 1, height_ = 1;
    std::unordered_map<uint32_t, Texture> textures_;
};
}
