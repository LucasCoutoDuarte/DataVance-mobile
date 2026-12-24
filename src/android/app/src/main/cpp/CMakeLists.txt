cmake_minimum_required(VERSION 3.22.1)
project(datavance_native CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Shared statistical core of the desktop app: src/core and src/data (header-only demos).
# This file lives in src/android/app/src/main/cpp, so the repository src/ is five levels up.
get_filename_component(DV_SRC "${CMAKE_CURRENT_SOURCE_DIR}/../../../../.." ABSOLUTE)

set(DV_CORE_SOURCES
    ${DV_SRC}/core/anova.cpp
    ${DV_SRC}/core/mean_tests.cpp
    ${DV_SRC}/core/descriptive.cpp
    ${DV_SRC}/core/distributions.cpp
    ${DV_SRC}/core/normality.cpp
    ${DV_SRC}/core/nonparametric.cpp
    ${DV_SRC}/core/regression.cpp
    ${DV_SRC}/core/multivariate.cpp
)

add_library(datavance SHARED
    jni_bridge.cpp
    dv_facade.cpp
    ${DV_CORE_SOURCES}
)

target_include_directories(datavance PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
    ${DV_SRC}/core
    ${DV_SRC}/data
)

target_compile_options(datavance PRIVATE -O2 -fexceptions -frtti -Wno-unused-variable)
target_link_libraries(datavance PRIVATE log)
