cmake_minimum_required(VERSION 3.22.1)
project(modem_ft LANGUAGES C CXX)

set(FT8_LIB_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../../../../third_party/ft8_lib")

add_library(modem_ft SHARED
    FtModemEngine.cpp
    "${FT8_LIB_ROOT}/ft8/constants.c"
    "${FT8_LIB_ROOT}/ft8/crc.c"
    "${FT8_LIB_ROOT}/ft8/decode.c"
    "${FT8_LIB_ROOT}/ft8/encode.c"
    "${FT8_LIB_ROOT}/ft8/ldpc.c"
    "${FT8_LIB_ROOT}/ft8/message.c"
    "${FT8_LIB_ROOT}/ft8/text.c"
    "${FT8_LIB_ROOT}/common/monitor.c"
    "${FT8_LIB_ROOT}/fft/kiss_fft.c"
    "${FT8_LIB_ROOT}/fft/kiss_fftr.c"
)

target_include_directories(modem_ft PRIVATE
    "${FT8_LIB_ROOT}"
)

target_compile_features(modem_ft PRIVATE cxx_std_20)
target_compile_options(modem_ft PRIVATE -O3 -fvisibility=hidden)

# Mandatory 16 KB ELF page alignment (Android 15/16) + complete symbol isolation (prevents kissfft ODR clashes)
target_link_options(modem_ft PRIVATE
    -Wl,-z,max-page-size=16384
    -Wl,--exclude-libs,ALL
)

target_link_libraries(modem_ft
    m
    log
)
