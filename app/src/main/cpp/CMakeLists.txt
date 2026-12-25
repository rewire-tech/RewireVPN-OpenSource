# Step 26B-1 JNI smoke test only.
#
# This target proves that the pinned Android NDK/CMake toolchain can compile,
# link, and package a shared C++ library for arm64-v8a and x86_64. It contains
# no OpenVPN code, no VpnService integration, and no network behaviour.

cmake_minimum_required(VERSION 3.22.1)

project(tahmidx_jni_smoke LANGUAGES CXX)

add_library(tahmidx_jni_smoke SHARED tahmidx_jni_smoke.cpp)

target_compile_features(tahmidx_jni_smoke PRIVATE cxx_std_17)

set_target_properties(tahmidx_jni_smoke PROPERTIES
    CXX_VISIBILITY_PRESET hidden
    VISIBILITY_INLINES_HIDDEN ON)
