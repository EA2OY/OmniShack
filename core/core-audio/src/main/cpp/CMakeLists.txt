cmake_minimum_required(VERSION 3.22.1)
project(omnishack_audio LANGUAGES CXX)

find_package(oboe REQUIRED CONFIG)

add_library(omnishack_audio SHARED
    OboeAudioEngine.cpp
)

target_compile_features(omnishack_audio PRIVATE cxx_std_20)
target_compile_options(omnishack_audio PRIVATE -O3 -Wall -fvisibility=hidden)

# Android 15/16 mandatory 16 KB ELF page alignment + symbol isolation
target_link_options(omnishack_audio PRIVATE
    -Wl,-z,max-page-size=16384
    -Wl,--exclude-libs,ALL
)

target_link_libraries(omnishack_audio
    oboe::oboe
    log
)
