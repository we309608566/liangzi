#include "wil_parser.h"
#include <android/log.h>
bool WilParser::open(const char* path) {
    path_ = path ? path : "";
    __android_log_print(ANDROID_LOG_INFO, "WilParser", "Parser stub; no WIL decoding: %s", path_.c_str());
    return false;
}
std::vector<StubFrameInfo> WilParser::listFrames() const { return {}; }
