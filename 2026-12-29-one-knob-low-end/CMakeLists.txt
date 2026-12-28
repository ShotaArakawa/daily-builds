cmake_minimum_required(VERSION 3.22)
project(Zuun VERSION 0.1.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

option(ZUUN_BUILD_PLUGIN   "JUCEでプラグインをビルドする" ON)
option(ZUUN_BUILD_TESTS    "DSPユニットテストをビルドする" ON)
option(ZUUN_PRO            "有料版(FREQ・CHARACTER・MONO を有効化)" ON)
option(ZUUN_BUILD_SNAPSHOT "画面のPNGを書き出すツールをビルドする(Linux + xvfb-run 用)" OFF)

# --- DSPユニットテスト(JUCE不要) ---
if(ZUUN_BUILD_TESTS)
    enable_testing()
    add_executable(ZuunTests tests/LowTests.cpp)
    if(NOT MSVC)
        target_compile_options(ZuunTests PRIVATE -O2)
    endif()
    add_test(NAME ZuunTests COMMAND ZuunTests)
endif()

if(NOT ZUUN_BUILD_PLUGIN)
    return()
endif()

# --- JUCE取得 ---
# ローカルにJUCEがある場合: -DFETCHCONTENT_SOURCE_DIR_JUCE=C:/path/to/JUCE
include(FetchContent)
FetchContent_Declare(JUCE
    GIT_REPOSITORY https://github.com/juce-framework/JUCE.git
    GIT_TAG 8.0.4
    GIT_SHALLOW ON)
FetchContent_MakeAvailable(JUCE)

if(ZUUN_PRO)
    set(ZUUN_PRODUCT_NAME "Zuun")
    set(ZUUN_PLUGIN_CODE  Zunp)
else()
    set(ZUUN_PRODUCT_NAME "Zuun Free")
    set(ZUUN_PLUGIN_CODE  Zunf)
endif()

juce_add_plugin(Zuun
    COMPANY_NAME "ShotaArakawa"
    PLUGIN_MANUFACTURER_CODE Shar
    PLUGIN_CODE ${ZUUN_PLUGIN_CODE}
    FORMATS VST3 Standalone
    PRODUCT_NAME "${ZUUN_PRODUCT_NAME}"
    IS_SYNTH FALSE
    NEEDS_MIDI_INPUT FALSE
    NEEDS_MIDI_OUTPUT FALSE
    VST3_CATEGORIES Fx Distortion
    COPY_PLUGIN_AFTER_BUILD FALSE)

target_sources(Zuun PRIVATE
    Source/PluginProcessor.cpp
    Source/PluginEditor.cpp)

target_compile_definitions(Zuun PUBLIC
    JUCE_WEB_BROWSER=0
    JUCE_USE_CURL=0
    JUCE_VST3_CAN_REPLACE_VST2=0
    ZUUN_PRO=$<BOOL:${ZUUN_PRO}>)

target_link_libraries(Zuun
    PRIVATE juce::juce_audio_utils juce::juce_dsp
    PUBLIC juce::juce_recommended_config_flags juce::juce_recommended_lto_flags juce::juce_recommended_warning_flags)

if(ZUUN_BUILD_SNAPSHOT)
    juce_add_console_app(ZuunSnapshot PRODUCT_NAME "ZuunSnapshot")
    target_sources(ZuunSnapshot PRIVATE tools/Snapshot.cpp Source/PluginProcessor.cpp Source/PluginEditor.cpp)
    target_compile_definitions(ZuunSnapshot PRIVATE
        JUCE_WEB_BROWSER=0 JUCE_USE_CURL=0 JUCE_MODAL_LOOPS_PERMITTED=1
        JucePlugin_Name="${ZUUN_PRODUCT_NAME}"
        ZUUN_PRO=$<BOOL:${ZUUN_PRO}>)
    target_link_libraries(ZuunSnapshot PRIVATE juce::juce_audio_utils juce::juce_recommended_config_flags)
endif()
