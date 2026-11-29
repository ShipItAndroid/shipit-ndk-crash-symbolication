cmake_minimum_required(VERSION 3.22.1)
project(recordparser CXX)

add_library(recordparser SHARED record_parser.cpp)

# Hide everything except the JNI entry point, like most release
# native libraries. Internal frames then have no exported name.
target_compile_options(recordparser PRIVATE
    -fvisibility=hidden
    -fno-omit-frame-pointer
)
