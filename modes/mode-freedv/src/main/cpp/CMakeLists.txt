cmake_minimum_required(VERSION 3.22.1)
project(modem_advanced LANGUAGES CXX)

add_library(modem_advanced SHARED
    AdvancedModemsEngine.cpp
)

target_compile_features(modem_advanced PRIVATE cxx_std_20)
target_compile_options(modem_advanced PRIVATE -O3 -fvisibility=hidden)

# Mandatory 16 KB ELF page alignment (Android 15/16) + complete symbol isolation
target_link_options(modem_advanced PRIVATE
    -Wl,-z,max-page-size=16384
    -Wl,--exclude-libs,ALL
)

target_link_libraries(modem_advanced
    m
    log
)
