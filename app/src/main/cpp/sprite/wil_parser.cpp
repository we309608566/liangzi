#include "wil_parser.h"
#include <android/log.h>
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, "WilParser", __VA_ARGS__)
bool WilParser::open(const char* path) {
 path_ = path == nullptr ? "" : path;
 opened_ = !path_.empty();
 LOGD("WIL parser stub; real decoding disabled: %s", path_.c_str());
 return opened_;
}
std::vector<StubFrameInfo> WilParser::listFrames() const { return {}; }
