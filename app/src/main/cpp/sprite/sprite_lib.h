#pragma once
#include <cstdint>
#include <vector>
struct RawRGBAFrame { int w = 0; int h = 0; std::vector<uint8_t> data; };
