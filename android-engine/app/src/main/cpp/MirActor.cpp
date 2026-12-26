#include "MirActor.h"

#include <algorithm>
#include <utility>

namespace mir2 {

bool TAnimationPlayer::play(
    std::shared_ptr<const TAnimationDef> definition, bool restart) {
    if (!definition || definition->spriteIndices.empty()) return false;
    if (!restart && definition_ == definition && playing_) return true;
    definition_ = std::move(definition);
    framePosition_ = 0;
    elapsedInFrameMs_ = 0;
    playing_ = true;
    finished_ = false;
    return true;
}

void TAnimationPlayer::stop() {
    playing_ = false;
    finished_ = false;
    framePosition_ = 0;
    elapsedInFrameMs_ = 0;
    definition_.reset();
}

void TAnimationPlayer::update(uint32_t deltaMs) {
    if (!playing_ || !definition_ || definition_->spriteIndices.empty()) return;
    uint64_t accumulated = uint64_t(elapsedInFrameMs_) + deltaMs;

    // Every frame may carry its own delay; the action-level delay is fallback.
    // Advance sequentially through boundaries so no intermediate frame index
    // is skipped by a direct frame-number calculation.
    while (playing_) {
        const uint32_t delay = framePosition_ < definition_->frameDelaysMs.size()
            ? std::max<uint32_t>(1u, definition_->frameDelaysMs[framePosition_])
            : std::max<uint32_t>(1u, definition_->frameDelayMs);
        if (accumulated < delay) break;
        accumulated -= delay;
        if (framePosition_ + 1u < definition_->spriteIndices.size()) {
            ++framePosition_;
        } else if (definition_->loop && !definition_->oneShot) {
            framePosition_ = 0;
        } else {
            framePosition_ = definition_->spriteIndices.size() - 1u;
            playing_ = false;
            finished_ = true;
        }
    }
    elapsedInFrameMs_ = static_cast<uint32_t>(std::min<uint64_t>(
        accumulated, uint64_t(UINT32_MAX)));
}

uint32_t TAnimationPlayer::currentSprite() const {
    if (!definition_ || definition_->spriteIndices.empty()) return 0;
    return definition_->spriteIndices[
        std::min(framePosition_, definition_->spriteIndices.size() - 1u)];
}

TActor::TActor(std::string spriteLibrary)
    : spriteLibrary_(std::move(spriteLibrary)) {}

void TActor::setSpriteLibrary(std::string name) {
    spriteLibrary_ = std::move(name);
}

void TActor::addAnimation(std::shared_ptr<const TAnimationDef> definition) {
    if (!definition || definition->name.empty() || definition->spriteIndices.empty()) return;
    animations_[definition->name] = std::move(definition);
}

bool TActor::playAnimation(const std::string& name, bool restart) {
    auto found = animations_.find(name);
    return found != animations_.end() && player_.play(found->second, restart);
}

void TActor::setIdleAnimation(std::string name) {
    idleAnimation_ = std::move(name);
}

void TActor::update(uint32_t deltaMs) {
    player_.update(deltaMs);
    if (!player_.finished() || !player_.definition()) return;
    const auto completed = player_.definition();
    if (!completed->oneShot) return;
    if (!completed->returnAnimation.empty() && playAnimation(completed->returnAnimation)) return;
    if (!idleAnimation_.empty()) playAnimation(idleAnimation_);
}

void ActorSorter::sortByY(std::vector<TActor*>& actors) {
    std::stable_sort(actors.begin(), actors.end(),
                     [](const TActor* a, const TActor* b) {
        if (!a || !b) return a != nullptr;
        return a->y() < b->y();
    });
}

} // namespace mir2
