cmake_minimum_required(VERSION 3.22.1)
project(ybmir2preview LANGUAGES CXX)
add_library(ybmir2preview SHARED
    sprite/wil_parser.cpp
    native_bridge.cpp
    render/gl_render.cpp
    render/mir_canvas.cpp
)
target_compile_features(ybmir2preview PRIVATE cxx_std_17)
target_compile_options(ybmir2preview PRIVATE -Wall -Wextra -Werror=return-type)
find_library(log-lib log)
find_library(android-lib android)
find_library(gles-lib GLESv2)
find_library(egl-lib EGL)
target_link_libraries(ybmir2preview PRIVATE ${log-lib} ${android-lib} ${gles-lib} ${egl-lib})
