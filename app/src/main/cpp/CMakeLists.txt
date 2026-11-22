cmake_minimum_required(VERSION 3.22.1)
project(sub37_android LANGUAGES CXX)

find_package(oboe REQUIRED CONFIG)

add_subdirectory(${CMAKE_CURRENT_SOURCE_DIR}/../../../../dsp ${CMAKE_CURRENT_BINARY_DIR}/dsp_build)

add_library(sub37_native SHARED
    AdpfHelper.cpp
    MidiReceiver.cpp
    AudioEngine.cpp
    jni_bridge.cpp
)

target_compile_features(sub37_native PRIVATE cxx_std_20)
target_compile_options(sub37_native PRIVATE
    -O3
    -ffast-math
    -fno-exceptions
    -fno-rtti
    -Wall
    -Wextra
)

target_link_libraries(sub37_native PRIVATE
    sub37_dsp
    oboe::oboe
    amidi
    android
    log
    dl
)
