#pragma once
#include "../protocol/mir_proto.h"
#include <cstdint>
#include <map>
#include <string>

class EffectApprMapping {
public:
    static bool loadMapping(const std::string& baseDir);
    static bool lookupEffect(std::uint32_t id, ProtoResolvedAnim& out);
    static bool lookupAppr(std::uint32_t id, ProtoResolvedAnim& out);
private:
    static std::map<std::uint32_t, ProtoResolvedAnim> effectMap;
    static std::map<std::uint32_t, ProtoResolvedAnim> apprMap;
};
