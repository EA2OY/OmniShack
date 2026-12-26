cmake_minimum_required(VERSION 3.22.1)
project(omnishack_dsp LANGUAGES C CXX)

set(PFFFT_USE_TYPE_FLOAT ON CACHE BOOL "" FORCE)
set(PFFFT_USE_TYPE_DOUBLE OFF CACHE BOOL "" FORCE)
set(PFFFT_USE_SIMD ON CACHE BOOL "" FORCE)
set(PFFFT_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(PFFFT_BUILD_BENCHMARKS OFF CACHE BOOL "" FORCE)
set(PFFFT_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(INSTALL_PFFFT OFF CACHE BOOL "" FORCE)

set(PFFFT_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../../../../third_party/pffft")
add_subdirectory("${PFFFT_ROOT}" "${CMAKE_CURRENT_BINARY_DIR}/pffft_build")

add_library(omnishack_dsp SHARED
    OmniDspEngine.cpp
)

target_compile_features(omnishack_dsp PRIVATE cxx_std_20)
target_compile_options(omnishack_dsp PRIVATE -O3 -Wall -fvisibility=hidden)

# Mandatory 16 KB ELF page alignment (Android 15/16) + symbol isolation
target_link_options(omnishack_dsp PRIVATE
    -Wl,-z,max-page-size=16384
    -Wl,--exclude-libs,ALL
)

target_link_libraries(omnishack_dsp
    PFFFT::PFFFT
    log
)
