cmake_minimum_required(VERSION 3.22)
project(DriftDelay VERSION 0.1.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

option(DRIFT_BUILD_PLUGIN "JUCEでプラグインをビルドする" ON)
option(DRIFT_BUILD_TESTS  "DSPユニットテストをビルドする" ON)
option(DRIFT_PRO          "有料版(テンポ同期・ステレオ幅を有効化)" ON)

# --- DSPユニットテスト(JUCE不要) ---
if(DRIFT_BUILD_TESTS)
    enable_testing()
    add_executable(DriftDelayTests tests/TapeDelayCoreTests.cpp)
    add_test(NAME DriftDelayTests COMMAND DriftDelayTests)
endif()

if(NOT DRIFT_BUILD_PLUGIN)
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

if(DRIFT_PRO)
    set(DRIFT_PRODUCT_NAME "DriftDelay")
    set(DRIFT_PLUGIN_CODE  Drft)
else()
    set(DRIFT_PRODUCT_NAME "DriftDelay Free")
    set(DRIFT_PLUGIN_CODE  Drfr)
endif()

juce_add_plugin(DriftDelay
    COMPANY_NAME "ShotaArakawa"
    PLUGIN_MANUFACTURER_CODE Shar
    PLUGIN_CODE ${DRIFT_PLUGIN_CODE}
    FORMATS VST3 Standalone
    PRODUCT_NAME "${DRIFT_PRODUCT_NAME}"
    IS_SYNTH FALSE
    NEEDS_MIDI_INPUT FALSE
    NEEDS_MIDI_OUTPUT FALSE
    COPY_PLUGIN_AFTER_BUILD FALSE)

target_sources(DriftDelay PRIVATE
    Source/PluginProcessor.cpp
    Source/PluginEditor.cpp)

target_compile_definitions(DriftDelay PUBLIC
    JUCE_WEB_BROWSER=0
    JUCE_USE_CURL=0
    JUCE_VST3_CAN_REPLACE_VST2=0
    DRIFT_PRO=$<BOOL:${DRIFT_PRO}>)

target_link_libraries(DriftDelay
    PRIVATE juce::juce_audio_utils juce::juce_dsp
    PUBLIC juce::juce_recommended_config_flags juce::juce_recommended_lto_flags juce::juce_recommended_warning_flags)
