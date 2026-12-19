cmake_minimum_required(VERSION 3.22)
project(HaloVox VERSION 0.1.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

option(HALOVOX_BUILD_PLUGIN   "JUCEでプラグインをビルドする" ON)
option(HALOVOX_BUILD_TESTS    "DSPユニットテストをビルドする" ON)
option(HALOVOX_PRO            "有料版(モード・プリディレイ・ダッキング量・幅の個別調整を有効化)" ON)
option(HALOVOX_BUILD_SNAPSHOT "画面のPNGを書き出すツールをビルドする(Linux + xvfb-run 用)" OFF)

# --- DSPユニットテスト(JUCE不要) ---
if(HALOVOX_BUILD_TESTS)
    enable_testing()
    add_executable(HaloVoxTests tests/ReverbTests.cpp)
    if(NOT MSVC)
        target_compile_options(HaloVoxTests PRIVATE -O2)
    endif()
    add_test(NAME HaloVoxTests COMMAND HaloVoxTests)
endif()

if(NOT HALOVOX_BUILD_PLUGIN)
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

if(HALOVOX_PRO)
    set(HALOVOX_PRODUCT_NAME "HaloVox")
    set(HALOVOX_PLUGIN_CODE  Hlvp)
else()
    set(HALOVOX_PRODUCT_NAME "HaloVox Free")
    set(HALOVOX_PLUGIN_CODE  Hlvf)
endif()

juce_add_plugin(HaloVox
    COMPANY_NAME "ShotaArakawa"
    PLUGIN_MANUFACTURER_CODE Shar
    PLUGIN_CODE ${HALOVOX_PLUGIN_CODE}
    FORMATS VST3 Standalone
    PRODUCT_NAME "${HALOVOX_PRODUCT_NAME}"
    IS_SYNTH FALSE
    NEEDS_MIDI_INPUT FALSE
    NEEDS_MIDI_OUTPUT FALSE
    VST3_CATEGORIES Fx Reverb
    COPY_PLUGIN_AFTER_BUILD FALSE)

target_sources(HaloVox PRIVATE
    Source/PluginProcessor.cpp
    Source/PluginEditor.cpp)

target_compile_definitions(HaloVox PUBLIC
    JUCE_WEB_BROWSER=0
    JUCE_USE_CURL=0
    JUCE_VST3_CAN_REPLACE_VST2=0
    HALOVOX_PRO=$<BOOL:${HALOVOX_PRO}>)

target_link_libraries(HaloVox
    PRIVATE juce::juce_audio_utils juce::juce_dsp
    PUBLIC juce::juce_recommended_config_flags juce::juce_recommended_lto_flags juce::juce_recommended_warning_flags)

if(HALOVOX_BUILD_SNAPSHOT)
    juce_add_console_app(HaloVoxSnapshot PRODUCT_NAME "HaloVoxSnapshot")
    target_sources(HaloVoxSnapshot PRIVATE tools/Snapshot.cpp Source/PluginProcessor.cpp Source/PluginEditor.cpp)
    target_compile_definitions(HaloVoxSnapshot PRIVATE
        JUCE_WEB_BROWSER=0 JUCE_USE_CURL=0 JUCE_MODAL_LOOPS_PERMITTED=1
        JucePlugin_Name="${HALOVOX_PRODUCT_NAME}"
        HALOVOX_PRO=$<BOOL:${HALOVOX_PRO}>)
    target_link_libraries(HaloVoxSnapshot PRIVATE juce::juce_audio_utils juce::juce_recommended_config_flags)
endif()
