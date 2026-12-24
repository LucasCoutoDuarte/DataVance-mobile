cmake_minimum_required(VERSION 3.22.1)
project(datavance_native CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Statistical core of DataVance and the engine of the app, in src/android/native
get_filename_component(DV_NATIVE "${CMAKE_CURRENT_SOURCE_DIR}/../../../../native" ABSOLUTE)
file(GLOB DV_SOURCES CONFIGURE_DEPENDS ${DV_NATIVE}/core/*.cpp ${DV_NATIVE}/data/*.cpp ${DV_NATIVE}/app/*.cpp)

add_library(datavance SHARED jni_bridge.cpp ${DV_SOURCES})
target_include_directories(datavance PRIVATE ${DV_NATIVE}/app)
target_compile_options(datavance PRIVATE -O2 -fexceptions -frtti -Wno-unused-variable)
