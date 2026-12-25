cmake_minimum_required(VERSION 3.22)
project(Hajiki VERSION 0.1.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

option(HAJIKI_BUILD_PLUGIN   "JUCEでプラグインをビルドする" ON)
option(HAJIKI_BUILD_TESTS    "DSPユニットテストをビルドする" ON)
option(HAJIKI_PRO            "有料版(ATTACK/SUSTAIN 個別・SPEED・FOCUS・MIX を有効化)" ON)
option(HAJIKI_BUILD_SNAPSHOT "画面のPNGを書き出すツールをビルドする(Linux + xvfb-run 用)" OFF)

# --- DSPユニットテスト(JUCE不要) ---
if(HAJIKI_BUILD_TESTS)
    enable_testing()
    add_executable(HajikiTests tests/ShaperTests.cpp)
    if(NOT MSVC)
        target_compile_options(HajikiTests PRIVATE -O2)
    endif()
    add_test(NAME HajikiTests COMMAND HajikiTests)
endif()

if(NOT HAJIKI_BUILD_PLUGIN)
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

if(HAJIKI_PRO)
    set(HAJIKI_PRODUCT_NAME "Hajiki")
    set(HAJIKI_PLUGIN_CODE  Hjkp)
else()
    set(HAJIKI_PRODUCT_NAME "Hajiki Free")
    set(HAJIKI_PLUGIN_CODE  Hjkf)
endif()

juce_add_plugin(Hajiki
    COMPANY_NAME "ShotaArakawa"
    PLUGIN_MANUFACTURER_CODE Shar
    PLUGIN_CODE ${HAJIKI_PLUGIN_CODE}
    FORMATS VST3 Standalone
    PRODUCT_NAME "${HAJIKI_PRODUCT_NAME}"
    IS_SYNTH FALSE
    NEEDS_MIDI_INPUT FALSE
    NEEDS_MIDI_OUTPUT FALSE
    VST3_CATEGORIES Fx Dynamics
    COPY_PLUGIN_AFTER_BUILD FALSE)

target_sources(Hajiki PRIVATE
    Source/PluginProcessor.cpp
    Source/PluginEditor.cpp)

target_compile_definitions(Hajiki PUBLIC
    JUCE_WEB_BROWSER=0
    JUCE_USE_CURL=0
    JUCE_VST3_CAN_REPLACE_VST2=0
    HAJIKI_PRO=$<BOOL:${HAJIKI_PRO}>)

target_link_libraries(Hajiki
    PRIVATE juce::juce_audio_utils juce::juce_dsp
    PUBLIC juce::juce_recommended_config_flags juce::juce_recommended_lto_flags juce::juce_recommended_warning_flags)

if(HAJIKI_BUILD_SNAPSHOT)
    juce_add_console_app(HajikiSnapshot PRODUCT_NAME "HajikiSnapshot")
    target_sources(HajikiSnapshot PRIVATE tools/Snapshot.cpp Source/PluginProcessor.cpp Source/PluginEditor.cpp)
    target_compile_definitions(HajikiSnapshot PRIVATE
        JUCE_WEB_BROWSER=0 JUCE_USE_CURL=0 JUCE_MODAL_LOOPS_PERMITTED=1
        JucePlugin_Name="${HAJIKI_PRODUCT_NAME}"
        HAJIKI_PRO=$<BOOL:${HAJIKI_PRO}>)
    target_link_libraries(HajikiSnapshot PRIVATE juce::juce_audio_utils juce::juce_recommended_config_flags)
endif()
