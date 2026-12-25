# Step 26B-3B / Segment 1 isolated OpenVPN 3 Core ARM64 build.
#
# Two targets are produced:
#   tahmidx_openvpn3   - diagnostic-only JNI (version + offline eval_config)
#   tahmidx_vpn_engine - production engine JNI (TunBuilderBase + connect)
#
# This project is NOT part of the Android app's externalNativeBuild. It builds
# standalone shared libraries so application builds remain unaffected.

cmake_minimum_required(VERSION 3.22.1)

project(tahmidx_openvpn3 LANGUAGES C CXX)

get_filename_component(TAHMIDX_THIRD_PARTY "${CMAKE_CURRENT_LIST_DIR}/.." ABSOLUTE)

set(TAHMIDX_ABI "${ANDROID_ABI}" CACHE STRING "Android ABI")
if(NOT TAHMIDX_ABI STREQUAL "arm64-v8a" AND NOT TAHMIDX_ABI STREQUAL "armeabi-v7a")
    message(FATAL_ERROR "This build supports arm64-v8a and armeabi-v7a (got '${TAHMIDX_ABI}')")
endif()

set(OPENVPN3_SOURCE "${TAHMIDX_THIRD_PARTY}/src/openvpn3-4f3bdef73245d4ee9e8216c5d65baccc9568f6ef" CACHE PATH "OpenVPN 3 Core source root")
set(ASIO_INCLUDE "${TAHMIDX_THIRD_PARTY}/src/asio-asio-1-24-0/asio/include" CACHE PATH "Standalone asio include directory")
set(LZ4_ROOT "${TAHMIDX_THIRD_PARTY}/install/lz4-1.10.0/${TAHMIDX_ABI}" CACHE PATH "lz4 install prefix")
set(JSONCPP_ROOT "${TAHMIDX_THIRD_PARTY}/install/jsoncpp-1.9.8/${TAHMIDX_ABI}" CACHE PATH "jsoncpp install prefix")
set(MBEDTLS_ROOT "${TAHMIDX_THIRD_PARTY}/install/mbedtls-3.6.7/${TAHMIDX_ABI}" CACHE PATH "mbed TLS install prefix")

foreach(required_path
        "${OPENVPN3_SOURCE}/client/ovpncli.cpp"
        "${OPENVPN3_SOURCE}/openvpn/crypto/data_epoch.cpp"
        "${ASIO_INCLUDE}/asio.hpp"
        "${LZ4_ROOT}/lib/liblz4.a"
        "${JSONCPP_ROOT}/lib/libjsoncpp.a"
        "${MBEDTLS_ROOT}/lib/libmbedtls.a")
    if(NOT EXISTS "${required_path}")
        message(FATAL_ERROR "Missing pinned dependency input: ${required_path}")
    endif()
endforeach()

function(add_tahmidx_extension target jni_source)
    add_library(${target} SHARED
        "${OPENVPN3_SOURCE}/client/ovpncli.cpp"
        "${OPENVPN3_SOURCE}/openvpn/crypto/data_epoch.cpp"
        "${CMAKE_CURRENT_LIST_DIR}/${jni_source}"
    )

    target_include_directories(${target} PRIVATE
        "${OPENVPN3_SOURCE}"
        "${ASIO_INCLUDE}"
        "${MBEDTLS_ROOT}/include"
        "${LZ4_ROOT}/include"
        "${JSONCPP_ROOT}/include"
    )

    target_compile_features(${target} PRIVATE cxx_std_17)
    target_compile_definitions(${target} PRIVATE
        ASIO_STANDALONE
        USE_ASIO
        HAVE_LZ4
        USE_MBEDTLS
    )

    set_target_properties(${target} PROPERTIES
        CXX_VISIBILITY_PRESET hidden
        VISIBILITY_INLINES_HIDDEN ON
    )

    # Newer Android devices use 16 KB pages; keep the libraries compatible even
    # though the current test device reports 4 KB.
    target_link_options(${target} PRIVATE "-Wl,-z,max-page-size=16384")

    # Hide symbols from statically linked dependencies; JNI_OnLoad and the
    # registered native methods remain exported.
    target_link_options(${target} PRIVATE "-Wl,--exclude-libs,ALL")

    target_link_libraries(${target} PRIVATE
        "${JSONCPP_ROOT}/lib/libjsoncpp.a"
        "${LZ4_ROOT}/lib/liblz4.a"
        "${MBEDTLS_ROOT}/lib/libmbedtls.a"
        "${MBEDTLS_ROOT}/lib/libmbedx509.a"
        "${MBEDTLS_ROOT}/lib/libmbedcrypto.a"
        "${MBEDTLS_ROOT}/lib/libeverest.a"
        "${MBEDTLS_ROOT}/lib/libp256m.a"
        log
    )
endfunction()

add_tahmidx_extension(tahmidx_openvpn3 "tahmidx_openvpn3_jni.cpp")
add_tahmidx_extension(tahmidx_vpn_engine "tahmidx_vpn_engine_jni.cpp")
