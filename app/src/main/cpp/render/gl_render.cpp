#include "gl_render.h"
#include <algorithm>
#include <cstddef>
namespace ybmir2 {
namespace {
const char* VERTEX =
    "attribute vec2 aPosition; attribute vec2 aUv; varying vec2 vUv; "
    "uniform vec2 uViewport; void main(){ vec2 p=aPosition/uViewport*2.0-1.0; "
    "gl_Position=vec4(p.x,-p.y,0.0,1.0); vUv=aUv; }";
const char* FRAGMENT =
    "precision mediump float; varying vec2 vUv; uniform sampler2D uTexture; "
    "void main(){ gl_FragColor=texture2D(uTexture,vUv); }";
GLuint compile(GLenum type, const char* source) {
    GLuint shader = glCreateShader(type);
    glShaderSource(shader, 1, &source, nullptr);
    glCompileShader(shader);
    GLint ok = GL_FALSE; glGetShaderiv(shader, GL_COMPILE_STATUS, &ok);
    if (ok != GL_TRUE) { glDeleteShader(shader); return 0; }
    return shader;
}
}
bool GLRenderer::init() {
    GLuint vs = compile(GL_VERTEX_SHADER, VERTEX), fs = compile(GL_FRAGMENT_SHADER, FRAGMENT);
    if (!vs || !fs) { if (vs) glDeleteShader(vs); if (fs) glDeleteShader(fs); return false; }
    program_ = glCreateProgram();
    glAttachShader(program_, vs); glAttachShader(program_, fs);
    glBindAttribLocation(program_, 0, "aPosition"); glBindAttribLocation(program_, 1, "aUv");
    glLinkProgram(program_); glDeleteShader(vs); glDeleteShader(fs);
    GLint ok = GL_FALSE; glGetProgramiv(program_, GL_LINK_STATUS, &ok);
    if (ok != GL_TRUE) { release(); return false; }
    position_ = 0; uv_ = 1;
    sampler_ = glGetUniformLocation(program_, "uTexture");
    viewport_ = glGetUniformLocation(program_, "uViewport");
    glDisable(GL_DEPTH_TEST); glEnable(GL_BLEND); glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
    return true;
}
void GLRenderer::resize(int width, int height) {
    width_ = width > 0 ? width : 1; height_ = height > 0 ? height : 1;
    glViewport(0, 0, width_, height_);
}
void GLRenderer::clear() {
    glClearColor(0.08f, 0.08f, 0.08f, 1.0f);
    glClear(GL_COLOR_BUFFER_BIT);
}
bool GLRenderer::preloadSprite(uint64_t key, const DecodedSprite& sprite, bool pinForWindow) {
    if (!program_) return false;
    auto existing = textures_.find(key);
    if (existing != textures_.end()) {
        if (pinForWindow) ++existing->second.pinCount;
        return true;
    }
    if (sprite.width <= 0 || sprite.height <= 0 || sprite.rgba.empty()) return false;
    // Evict only unpinned raw-index textures. Group-window textures stay resident
    // until GroupWindowCache explicitly releases their action group.
    if (textures_.size() >= 64u) {
        auto victim = std::find_if(textures_.begin(), textures_.end(),
            [](const auto& item) { return item.second.pinCount == 0u; });
        if (victim != textures_.end()) {
            if (victim->second.id) glDeleteTextures(1, &victim->second.id);
            textures_.erase(victim);
        }
    }
    Texture texture;
    glGenTextures(1, &texture.id);
    if (!texture.id) return false;
    glBindTexture(GL_TEXTURE_2D, texture.id);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, sprite.width, sprite.height, 0,
                 GL_RGBA, GL_UNSIGNED_BYTE, sprite.rgba.data());
    texture.width = sprite.width; texture.height = sprite.height;
    texture.hotX = sprite.hotX; texture.hotY = sprite.hotY; texture.pinCount = pinForWindow ? 1u : 0u;
    textures_.emplace(key, texture);
    return true;
}
bool GLRenderer::hasTexture(uint64_t key) const {
    return textures_.find(key) != textures_.end();
}
void GLRenderer::releaseSprite(uint64_t key) {
    const auto it = textures_.find(key);
    if (it == textures_.end()) return;
    if (it->second.pinCount > 0u) --it->second.pinCount;
    if (it->second.pinCount == 0u) {
        if (it->second.id) glDeleteTextures(1, &it->second.id);
        textures_.erase(it);
    }
}
void GLRenderer::releaseLibrary(uint32_t libraryId) {
    for (auto it = textures_.begin(); it != textures_.end();) {
        if (static_cast<uint32_t>(it->first >> 32) == libraryId) {
            if (it->second.id) glDeleteTextures(1, &it->second.id);
            it = textures_.erase(it);
        } else ++it;
    }
}
void GLRenderer::drawCachedSprite(uint64_t key, float anchorX, float anchorY) {
    if (!program_) return;
    const auto it = textures_.find(key);
    if (it == textures_.end()) return;
    const Texture& t = it->second;
    // Delphi DrawChr places the bitmap at baseX + px, baseY + py.
    // Fit oversized sprites inside either portrait or landscape preview surfaces.
    // Keep the original pixel size whenever it already fits; never distort aspect ratio.
    const float fitX = (float(width_) * 0.90f) / float(t.width);
    const float fitY = (float(height_) * 0.90f) / float(t.height);
    const float scale = std::min(1.0f, std::min(fitX, fitY));
    // Center the sprite bounds in the preview while retaining Delphi's
    // positive bitmap drawing offset.
    const float left = anchorX - float(t.width) * scale * 0.5f + float(t.hotX) * scale;
    const float top = anchorY - float(t.height) * scale * 0.5f + float(t.hotY) * scale;
    const float right = left + float(t.width) * scale;
    const float bottom = top + float(t.height) * scale;
    const GLfloat vertices[] = {
        left, top, 0.f, 0.f, right, top, 1.f, 0.f,
        left, bottom, 0.f, 1.f, right, bottom, 1.f, 1.f
    };
    glUseProgram(program_);
    glUniform2f(viewport_, float(width_), float(height_));
    glUniform1i(sampler_, 0);
    glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, t.id);
    glEnableVertexAttribArray(position_); glEnableVertexAttribArray(uv_);
    glVertexAttribPointer(position_, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(GLfloat), vertices);
    glVertexAttribPointer(uv_, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(GLfloat), vertices + 2);
    glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    glDisableVertexAttribArray(position_); glDisableVertexAttribArray(uv_);
}
void GLRenderer::drawSprite(uint64_t key, const DecodedSprite& sprite, float anchorX, float anchorY) {
    if (preloadSprite(key, sprite)) drawCachedSprite(key, anchorX, anchorY);
}
void GLRenderer::drawCachedSpriteAtOrigin(uint64_t key, float originX, float originY) {
    if (!program_) return;
    const auto it = textures_.find(key);
    if (it == textures_.end()) return;
    const Texture& t = it->second;
    const float left = originX + float(t.hotX);
    const float top = originY + float(t.hotY);
    const float right = left + float(t.width);
    const float bottom = top + float(t.height);
    const GLfloat vertices[] = {
        left, top, 0.f, 0.f, right, top, 1.f, 0.f,
        left, bottom, 0.f, 1.f, right, bottom, 1.f, 1.f
    };
    glUseProgram(program_);
    glUniform2f(viewport_, float(width_), float(height_));
    glUniform1i(sampler_, 0);
    glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, t.id);
    glEnableVertexAttribArray(position_); glEnableVertexAttribArray(uv_);
    glVertexAttribPointer(position_, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(GLfloat), vertices);
    glVertexAttribPointer(uv_, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(GLfloat), vertices + 2);
    glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    glDisableVertexAttribArray(position_); glDisableVertexAttribArray(uv_);
}
void GLRenderer::drawSpriteAtOrigin(uint64_t key, const DecodedSprite& sprite, float originX, float originY) {
    if (preloadSprite(key, sprite)) drawCachedSpriteAtOrigin(key, originX, originY);
}
void GLRenderer::clearTextures() {
    for (auto& item : textures_) if (item.second.id) glDeleteTextures(1, &item.second.id);
    textures_.clear();
}
void GLRenderer::release() {
    clearTextures();
    if (program_) glDeleteProgram(program_);
    program_ = 0;
}
}
