#pragma once

#include "MirEngineCore.h"

#include <cstdint>
#include <memory>
#include <string>
#include <unordered_map>
#include <vector>

namespace mir2 {

struct TAnimationDef {
    std::string name;
    std::vector<uint32_t> spriteIndices;
    uint32_t frameDelayMs = 100;
    uint32_t directionFrameOffset = 0;
    std::vector<uint32_t> frameDelaysMs;
    bool loop = true;
    bool oneShot = false;
    std::string returnAnimation;
};

class TAnimationPlayer {
public:
    bool play(std::shared_ptr<const TAnimationDef> definition, bool restart = true);
    void stop();
    void update(uint32_t deltaMs);

    bool playing() const { return playing_; }
    bool finished() const { return finished_; }
    uint32_t currentSprite() const;
    size_t framePosition() const { return framePosition_; }
    uint32_t elapsedInFrameMs() const { return elapsedInFrameMs_; }
    const std::shared_ptr<const TAnimationDef>& definition() const { return definition_; }

private:
    std::shared_ptr<const TAnimationDef> definition_;
    size_t framePosition_ = 0;
    uint32_t elapsedInFrameMs_ = 0;
    bool playing_ = false;
    bool finished_ = false;
};

class TActor {
public:
    explicit TActor(std::string spriteLibrary = {});

    void setSpriteLibrary(std::string name);
    const std::string& spriteLibrary() const { return spriteLibrary_; }
    void addAnimation(std::shared_ptr<const TAnimationDef> definition);
    bool playAnimation(const std::string& name, bool restart = true);
    void setIdleAnimation(std::string name);
    void update(uint32_t deltaMs);

    void setPosition(float x, float y) { x_ = x; y_ = y; }
    float x() const { return x_; }
    float y() const { return y_; }
    void setDirection(uint8_t direction) { direction_ = direction & 7u; }
    uint8_t direction() const { return direction_; }
    uint32_t currentSprite() const {
        const auto& def = player_.definition();
        return player_.currentSprite() +
               (def ? uint32_t(direction_) * def->directionFrameOffset : 0u);
    }
    const TAnimationPlayer& animationPlayer() const { return player_; }

private:
    std::string spriteLibrary_;
    std::unordered_map<std::string, std::shared_ptr<const TAnimationDef>> animations_;
    std::string idleAnimation_;
    TAnimationPlayer player_;
    float x_ = 0.0f;
    float y_ = 0.0f;
    uint8_t direction_ = 0;
};

class ActorSorter {
public:
    static void sortByY(std::vector<TActor*>& actors);
};

} // namespace mir2
