cmake_minimum_required(VERSION 3.22.1)
project("ybmir2preview")
add_library(ybmir2preview SHARED
 native_bridge.cpp sprite/wil_parser.cpp sprite/sprite_lib.cpp sprite/palette.cpp
 anim/anim_group.cpp render/gl_render.cpp render/mir_canvas.cpp)
find_library(log-lib log)
find_library(egl-lib EGL)
find_library(glesv2-lib GLESv2)
target_link_libraries(ybmir2preview ${log-lib} ${egl-lib} ${glesv2-lib})
