cmake_minimum_required(VERSION 3.22.1)
project("ttsstudio_native")

add_library(
    ttsstudio_native
    SHARED
    native-lib.cpp
)

find_library(
    log-lib
    log
)

target_compile_options(ttsstudio_native PRIVATE
    -fvisibility=hidden
    -ffunction-sections
    -fdata-sections
    -O3
)

target_link_options(ttsstudio_native PRIVATE
    -Wl,--gc-sections
    -Wl,-z,max-page-size=16384
    $<$<CONFIG:Release>:-s>
)

target_link_libraries(
    ttsstudio_native
    ${log-lib}
)
