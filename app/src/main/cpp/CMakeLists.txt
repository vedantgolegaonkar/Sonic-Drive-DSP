cmake_minimum_required(VERSION 3.18)
project(cardsp_native LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

# Reuse pure C++17 dsp-core module without duplicating DSP logic
add_subdirectory(
    ${CMAKE_CURRENT_SOURCE_DIR}/../../../../dsp-core
    ${CMAKE_CURRENT_BINARY_DIR}/dsp-core-build
)

add_library(cardsp_native SHARED
    jni_bridge.cpp
)

find_library(log-lib log)

target_link_libraries(cardsp_native
    PRIVATE
    dsp_core
    m
    ${log-lib}
)

target_compile_options(cardsp_native PRIVATE
    -O2
    -Wall
    -Wextra
    -fno-exceptions
    -fno-rtti
)

target_link_options(cardsp_native PRIVATE
    -Wl,-z,max-page-size=16384
)
