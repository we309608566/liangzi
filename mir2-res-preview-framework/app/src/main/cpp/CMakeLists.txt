cmake_minimum_required(VERSION 3.22.1)
project(mir2preview LANGUAGES C CXX)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)
find_package(games-frame-pacing REQUIRED CONFIG)
add_library(dbf STATIC dbf/src/dbf.c dbf/src/dbf_endian.c)
target_include_directories(dbf PUBLIC dbf/include dbf/src)

add_library(mir2preview SHARED mir2_jni.cpp)
target_include_directories(mir2preview PRIVATE dbf/include dbf/src)
find_library(log-lib log)
find_library(z-lib z)
find_library(android-lib android)
find_library(gles-lib GLESv3)
find_library(egl-lib EGL)
target_link_libraries(mir2preview
    games-frame-pacing::swappy_static
    dbf
    ${android-lib}
    ${gles-lib}
    ${egl-lib}
    ${log-lib}
    ${z-lib}
)
