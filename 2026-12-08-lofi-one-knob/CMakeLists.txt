cmake_minimum_required(VERSION 3.22)
project(HazeFi VERSION 0.1.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

option(HAZE_BUILD_PLUGIN "JUCEでプラグインをビルドする" ON)
option(HAZE_BUILD_TESTS  "DSPユニットテストをビルドする" ON)
option(HAZE_PRO          "有料版(セクション別の深さ調整・ノイズの種類切替を有効化)" ON)

# --- DSPユニットテスト(JUCE不要) ---
if(HAZE_BUILD_TESTS)
    enable_testing()
    add_executable(HazeFiTests tests/LofiCoreTests.cpp)
    add_test(NAME HazeFiTests COMMAND HazeFiTests)
endif()

if(NOT HAZE_BUILD_PLUGIN)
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

if(HAZE_PRO)
    set(HAZE_PRODUCT_NAME "HazeFi")
    set(HAZE_PLUGIN_CODE  Hzfp)
else()
    set(HAZE_PRODUCT_NAME "HazeFi Free")
    set(HAZE_PLUGIN_CODE  Hzff)
endif()

juce_add_plugin(HazeFi
    COMPANY_NAME "ShotaArakawa"
    PLUGIN_MANUFACTURER_CODE Shar
    PLUGIN_CODE ${HAZE_PLUGIN_CODE}
    FORMATS VST3 Standalone
    PRODUCT_NAME "${HAZE_PRODUCT_NAME}"
    IS_SYNTH FALSE
    NEEDS_MIDI_INPUT FALSE
    NEEDS_MIDI_OUTPUT FALSE
    VST3_CATEGORIES Fx Distortion
    COPY_PLUGIN_AFTER_BUILD FALSE)

target_sources(HazeFi PRIVATE
    Source/PluginProcessor.cpp
    Source/PluginEditor.cpp)

target_compile_definitions(HazeFi PUBLIC
    JUCE_WEB_BROWSER=0
    JUCE_USE_CURL=0
    JUCE_VST3_CAN_REPLACE_VST2=0
    HAZE_PRO=$<BOOL:${HAZE_PRO}>)

target_link_libraries(HazeFi
    PRIVATE juce::juce_audio_utils juce::juce_dsp
    PUBLIC juce::juce_recommended_config_flags juce::juce_recommended_lto_flags juce::juce_recommended_warning_flags)
