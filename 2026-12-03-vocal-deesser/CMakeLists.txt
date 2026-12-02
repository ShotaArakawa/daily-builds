cmake_minimum_required(VERSION 3.22)
project(SilkEss VERSION 0.1.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

option(SILK_BUILD_PLUGIN "JUCEでプラグインをビルドする" ON)
option(SILK_BUILD_TESTS  "DSPユニットテストをビルドする" ON)
option(SILK_PRO          "有料版(Splitモード・Auto(相対)検出を有効化)" ON)

# --- DSPユニットテスト(JUCE不要) ---
if(SILK_BUILD_TESTS)
    enable_testing()
    add_executable(SilkEssTests tests/DeEsserCoreTests.cpp)
    add_test(NAME SilkEssTests COMMAND SilkEssTests)
endif()

if(NOT SILK_BUILD_PLUGIN)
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

if(SILK_PRO)
    set(SILK_PRODUCT_NAME "SilkEss")
    set(SILK_PLUGIN_CODE  Slks)
else()
    set(SILK_PRODUCT_NAME "SilkEss Free")
    set(SILK_PLUGIN_CODE  Slkf)
endif()

juce_add_plugin(SilkEss
    COMPANY_NAME "ShotaArakawa"
    PLUGIN_MANUFACTURER_CODE Shar
    PLUGIN_CODE ${SILK_PLUGIN_CODE}
    FORMATS VST3 Standalone
    PRODUCT_NAME "${SILK_PRODUCT_NAME}"
    IS_SYNTH FALSE
    NEEDS_MIDI_INPUT FALSE
    NEEDS_MIDI_OUTPUT FALSE
    VST3_CATEGORIES Fx Dynamics
    COPY_PLUGIN_AFTER_BUILD FALSE)

target_sources(SilkEss PRIVATE
    Source/PluginProcessor.cpp
    Source/PluginEditor.cpp)

target_compile_definitions(SilkEss PUBLIC
    JUCE_WEB_BROWSER=0
    JUCE_USE_CURL=0
    JUCE_VST3_CAN_REPLACE_VST2=0
    SILK_PRO=$<BOOL:${SILK_PRO}>)

target_link_libraries(SilkEss
    PRIVATE juce::juce_audio_utils juce::juce_dsp
    PUBLIC juce::juce_recommended_config_flags juce::juce_recommended_lto_flags juce::juce_recommended_warning_flags)
