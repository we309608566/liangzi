cmake_minimum_required(VERSION 3.22.1)
project(mir2preview LANGUAGES CXX)
find_package(games-frame-pacing REQUIRED CONFIG)
add_library(mir2preview SHARED mir2_jni.cpp)
find_library(log-lib log)
find_library(android-lib android)
find_library(gles-lib GLESv3)
find_library(egl-lib EGL)
target_link_libraries(mir2preview
    games-frame-pacing::swappy_static
    ${android-lib}
    ${gles-lib}
    ${egl-lib}
    ${log-lib}
)
