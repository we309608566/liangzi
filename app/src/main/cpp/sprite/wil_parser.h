#pragma once
#include <cstdint>
#include <string>
#include <vector>
struct StubFrameInfo { int width = 0; int height = 0; };
class WilParser {
public:
 WilParser() = default;
 bool open(const char* path);
 std::vector<StubFrameInfo> listFrames() const;
private:
 std::string path_;
 bool opened_ = false;
};
