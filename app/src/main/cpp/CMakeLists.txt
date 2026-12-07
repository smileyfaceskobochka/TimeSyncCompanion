cmake_minimum_required(VERSION 3.22.1)

project("timesynccompanion")

add_library(
    timesynccompanion
    SHARED
    native-lib.cpp
)

find_library(
    log-lib
    log
)

target_link_libraries(
    timesynccompanion
    ${log-lib}
)
