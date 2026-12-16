cmake_minimum_required(VERSION 3.18)
project(cardsp_core LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

add_library(dsp_core STATIC
    src/biquad.cpp
    src/limiter.cpp
    src/dsp_engine.cpp
)

target_include_directories(dsp_core PUBLIC
    ${CMAKE_CURRENT_SOURCE_DIR}/include
)

target_compile_options(dsp_core PRIVATE
    -O2
    -Wall
    -Wextra
    -fno-exceptions
    -fno-rtti
)

option(CARDSP_BUILD_TESTS "Build standalone host C++ DSP engine tests" OFF)
if(CARDSP_BUILD_TESTS)
    enable_testing()
    add_executable(dsp_engine_tests tests/dsp_engine_tests.cpp)
    target_link_libraries(dsp_engine_tests PRIVATE dsp_core m)
    target_compile_options(dsp_engine_tests PRIVATE -O2 -Wall -Wextra -fno-exceptions -fno-rtti)
    add_test(NAME DspEngineTests COMMAND dsp_engine_tests)
endif()
