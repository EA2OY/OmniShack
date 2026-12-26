cmake_minimum_required(VERSION 3.22.1)
project(omnishack_dsp_host_tests C CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_C_STANDARD 11)

set(FT8_LIB_DIR "${CMAKE_CURRENT_SOURCE_DIR}/../../third_party/ft8_lib")

add_executable(ft_dsp_roundtrip_test
    ft_dsp_roundtrip_test.cpp
    ${FT8_LIB_DIR}/ft8/constants.c
    ${FT8_LIB_DIR}/ft8/crc.c
    ${FT8_LIB_DIR}/ft8/decode.c
    ${FT8_LIB_DIR}/ft8/encode.c
    ${FT8_LIB_DIR}/ft8/ldpc.c
    ${FT8_LIB_DIR}/ft8/message.c
    ${FT8_LIB_DIR}/ft8/text.c
    ${FT8_LIB_DIR}/common/monitor.c
    ${FT8_LIB_DIR}/fft/kiss_fft.c
    ${FT8_LIB_DIR}/fft/kiss_fftr.c
)

target_include_directories(ft_dsp_roundtrip_test PRIVATE ${FT8_LIB_DIR})
if (UNIX)
    target_link_libraries(ft_dsp_roundtrip_test PRIVATE m)
endif()
