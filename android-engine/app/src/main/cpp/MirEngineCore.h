#pragma once

#include <array>
#include <cstddef>
#include <cstdint>
#include <fstream>
#include <list>
#include <memory>
#include <mutex>
#include <string>
#include <unordered_map>
#include <vector>

namespace mir2 {

struct TColor {
    uint8_t r = 0, g = 0, b = 0, a = 255;
};

class TPalette {
public:
    TPalette();
    static constexpr size_t COLOR_COUNT = 256;
    static constexpr uint8_t TRANSPARENT_INDEX = 0;

    void set(const std::array<TColor, COLOR_COUNT>& colors);
    const TColor& at(uint8_t index) const;
    const std::array<TColor, COLOR_COUNT>& colors() const { return colors_; }

private:
    std::array<TColor, COLOR_COUNT> colors_{};
};

struct TSprite {
    uint32_t index = 0;
    uint32_t fileOffset = 0;
    uint32_t recordSize = 0;
    int width = 0;
    int height = 0;
    int hotX = 0;
    int hotY = 0;
};

struct TSpriteBitmap {
    int width = 0;
    int height = 0;
    std::vector<uint8_t> rgba;

    size_t byteSize() const { return rgba.size(); }
    bool valid() const {
        return width > 0 && height > 0 &&
               rgba.size() == static_cast<size_t>(width) *
                              static_cast<size_t>(height) * 4u;
    }
};

class TSpriteLib {
public:
    explicit TSpriteLib(std::string libraryName = {});

    const std::string& name() const { return name_; }
    void setSourcePath(std::string path);
    const std::string& sourcePath() const { return sourcePath_; }
    bool readSourceAt(uint64_t offset, uint8_t* output, size_t size);

    void setIndex(std::vector<TSprite> index);
    size_t spriteCount() const;
    bool spriteAt(uint32_t index, TSprite& out) const;

    void setPalette(const TPalette& palette);
    const TPalette& palette() const { return palette_; }

    bool cacheBitmap(uint32_t index, std::shared_ptr<const TSpriteBitmap> bitmap);
    std::shared_ptr<const TSpriteBitmap> bitmap(uint32_t index);
    size_t cachedBitmapBytes() const;
    size_t evictBitmapsTo(size_t targetBytes);
    void clearBitmapCache();

private:
    struct CacheEntry {
        std::shared_ptr<const TSpriteBitmap> bitmap;
        std::list<uint32_t>::iterator lru;
    };

    std::string name_;
    std::string sourcePath_;
    std::shared_ptr<std::ifstream> sourceFile_;
    std::vector<TSprite> index_; // Kept resident when decoded bitmaps are evicted.
    TPalette palette_;
    mutable std::mutex mutex_;
    std::unordered_map<uint32_t, CacheEntry> bitmapCache_;
    std::list<uint32_t> lru_;
    size_t cachedBytes_ = 0;
};

class TSpriteManager {
public:
    std::shared_ptr<TSpriteLib> getOrCreate(const std::string& libraryName);
    std::shared_ptr<TSpriteLib> find(const std::string& libraryName) const;
    size_t libraryCount() const;
    size_t evictDecodedBitmaps(size_t targetBytesPerLibrary);

private:
    mutable std::mutex mutex_;
    std::unordered_map<std::string, std::shared_ptr<TSpriteLib>> libraries_;
};

enum class MirRenderLayer : uint8_t {
    Map = 0,
    GroundEffect = 1,
    Actor = 2,
    HeadText = 3,
    UI = 4
};

struct MirDrawCommand {
    MirRenderLayer layer = MirRenderLayer::Map;
    float sortY = 0.0f;
    uint64_t order = 0;
    std::string library;
    uint32_t spriteIndex = 0;
    float x = 0.0f;
    float y = 0.0f;
};

class MirViewport {
public:
    MirViewport(int logicalWidth = 800, int logicalHeight = 600);

    void resize(int surfaceWidth, int surfaceHeight);
    bool toScreen(float logicalX, float logicalY, float& screenX, float& screenY) const;
    bool toLogical(float screenX, float screenY, float& logicalX, float& logicalY) const;

    int logicalWidth() const { return logicalWidth_; }
    int logicalHeight() const { return logicalHeight_; }
    int surfaceWidth() const { return surfaceWidth_; }
    int surfaceHeight() const { return surfaceHeight_; }
    float scale() const { return scale_; }
    float offsetX() const { return offsetX_; }
    float offsetY() const { return offsetY_; }

private:
    int logicalWidth_;
    int logicalHeight_;
    int surfaceWidth_ = 1;
    int surfaceHeight_ = 1;
    float scale_ = 1.0f;
    float offsetX_ = 0.0f;
    float offsetY_ = 0.0f;
};

class MirCanvas {
public:
    explicit MirCanvas(int logicalWidth = 800, int logicalHeight = 600);

    void resize(int surfaceWidth, int surfaceHeight);
    void beginFrame();
    void submit(MirDrawCommand command);
    std::vector<MirDrawCommand> takeOrderedCommands();
    const MirViewport& viewport() const { return viewport_; }

private:
    MirViewport viewport_;
    std::vector<MirDrawCommand> commands_;
    uint64_t nextOrder_ = 0;
};

} // namespace mir2
