cmake_minimum_required(VERSION 3.22.1)

project("m3widgetglance")

add_library(
    m3widgetglance
    SHARED
    native-lib.cpp
)

find_library(
    log-lib
    log
)

target_link_libraries(
    m3widgetglance
    ${log-lib}
)
