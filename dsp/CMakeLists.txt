cmake_minimum_required(VERSION 3.22.1)
project(sub37_dsp LANGUAGES CXX)

add_library(sub37_dsp STATIC
    src/SynthEngine.cpp
)

target_include_directories(sub37_dsp PUBLIC
    ${CMAKE_CURRENT_SOURCE_DIR}/include
)

target_compile_features(sub37_dsp PUBLIC cxx_std_20)
target_compile_options(sub37_dsp PRIVATE
    -O3
    -ffast-math
    -fno-exceptions
    -fno-rtti
    -Wall
    -Wextra
)

option(SUB37_BUILD_TESTS "Build host C++ DSP unit tests and benchmark" OFF)
if(SUB37_BUILD_TESTS)
    add_executable(sub37_dsp_tests tests/test_dsp.cpp)
    target_link_libraries(sub37_dsp_tests PRIVATE sub37_dsp)
    target_compile_options(sub37_dsp_tests PRIVATE -O3 -ffast-math -Wall -Wextra)
endif()
