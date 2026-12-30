cmake_minimum_required(VERSION 3.22.1)
project(ybmir2preview LANGUAGES C CXX)

add_subdirectory(thirdparty/dbf-c)

add_library(ybmir2native SHARED
    wil_decoder.cpp
    dbc_loader.cpp
    paradox_probe.cpp
    jni_dbc.cpp
    protocol/mir_proto.cpp
    mapping/effect_appr_mapping.cpp
    jni_bridge.cpp
)
find_library(log-lib log)
target_compile_features(ybmir2native PRIVATE cxx_std_17)
target_compile_options(ybmir2native PRIVATE -Wall -Wextra -Werror)
target_link_libraries(ybmir2native dbf-c ${log-lib})
