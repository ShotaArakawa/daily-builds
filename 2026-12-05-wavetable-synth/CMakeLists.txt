cmake_minimum_required(VERSION 3.22)
project(PocketWave VERSION 0.1.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

option(PW_BUILD_PLUGIN "JUCEでプラグインをビルドする" ON)
option(PW_BUILD_TESTS  "DSPユニットテストをビルドする" ON)
option(PW_PRO          "有料版(Digital/Organ バンク・ユニゾン最大4を有効化)" ON)

# --- DSPユニットテスト(JUCE不要) ---
if(PW_BUILD_TESTS)
    enable_testing()
    add_executable(PocketWaveTests tests/SynthCoreTests.cpp)
    if(NOT MSVC)
        target_compile_options(PocketWaveTests PRIVATE -O2)
    endif()
    add_test(NAME PocketWaveTests COMMAND PocketWaveTests)
endif()

if(NOT PW_BUILD_PLUGIN)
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

if(PW_PRO)
    set(PW_PRODUCT_NAME "PocketWave")
    set(PW_PLUGIN_CODE  Pkwv)
else()
    set(PW_PRODUCT_NAME "PocketWave Free")
    set(PW_PLUGIN_CODE  Pkwf)
endif()

juce_add_plugin(PocketWave
    COMPANY_NAME "ShotaArakawa"
    PLUGIN_MANUFACTURER_CODE Shar
    PLUGIN_CODE ${PW_PLUGIN_CODE}
    FORMATS VST3 Standalone
    PRODUCT_NAME "${PW_PRODUCT_NAME}"
    IS_SYNTH TRUE
    NEEDS_MIDI_INPUT TRUE
    NEEDS_MIDI_OUTPUT FALSE
    VST3_CATEGORIES Instrument Synth
    COPY_PLUGIN_AFTER_BUILD FALSE)

target_sources(PocketWave PRIVATE
    Source/PluginProcessor.cpp
    Source/PluginEditor.cpp)

target_compile_definitions(PocketWave PUBLIC
    JUCE_WEB_BROWSER=0
    JUCE_USE_CURL=0
    JUCE_VST3_CAN_REPLACE_VST2=0
    PW_PRO=$<BOOL:${PW_PRO}>)

target_link_libraries(PocketWave
    PRIVATE juce::juce_audio_utils juce::juce_dsp
    PUBLIC juce::juce_recommended_config_flags juce::juce_recommended_lto_flags juce::juce_recommended_warning_flags)
