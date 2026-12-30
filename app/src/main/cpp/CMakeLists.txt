cmake_minimum_required(VERSION 3.22.1)
project(ybmir2preview LANGUAGES CXX)

add_library(ybmir2native SHARED
    wil_decoder.cpp
    jni_bridge.cpp
)
find_library(log-lib log)
target_link_libraries(ybmir2native ${log-lib})
