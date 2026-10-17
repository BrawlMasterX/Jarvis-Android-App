cmake_minimum_required(VERSION 3.22.1)

project("jarvis_native" C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Enable aggressive ARM NEON/SIMD vector optimizations for Android arm64
if(ANDROID_ABI STREQUAL "arm64-v8a")
    add_compile_options(-O3 -fno-finite-math-only -march=armv8.2-a+dotprod+fp16)
elseif(ANDROID_ABI STREQUAL "x86_64")
    add_compile_options(-O3 -fno-finite-math-only)
endif()

# Macro needed by llama_src/src/CMakeLists.txt
macro(llama_add_compile_flags)
endmacro()

set(LLAMA_VERSION_MAJOR 0)
set(LLAMA_VERSION_MINOR 0)
set(LLAMA_VERSION_PATCH 1)
set(LLAMA_VERSION_BASE "${LLAMA_VERSION_MAJOR}.${LLAMA_VERSION_MINOR}.${LLAMA_VERSION_PATCH}")

# Disable building host-native optimizations when cross-compiling for Android
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)

# Build llama.cpp core subdirectories
add_subdirectory(llama_src/ggml)
add_subdirectory(llama_src/src)

# Native JNI library for Jarvis
add_library(
        jarvis_native
        SHARED
        native-lib.cpp
)

target_include_directories(
        jarvis_native
        PRIVATE
        ${CMAKE_CURRENT_SOURCE_DIR}/llama_src/include
        ${CMAKE_CURRENT_SOURCE_DIR}/llama_src/ggml/include
)

find_library(
        log-lib
        log
)

target_link_libraries(
        jarvis_native
        llama
        ${log-lib}
)
