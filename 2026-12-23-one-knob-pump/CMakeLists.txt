cmake_minimum_required(VERSION 3.22)
project(NoriPump VERSION 0.1.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

option(NORIPUMP_BUILD_PLUGIN   "JUCEでプラグインをビルドする" ON)
option(NORIPUMP_BUILD_TESTS    "DSPユニットテストをビルドする" ON)
option(NORIPUMP_PRO            "有料版(拍の長さ選択・カーブ描画・低域だけダッキングを有効化)" ON)
option(NORIPUMP_BUILD_SNAPSHOT "画面のPNGを書き出すツールをビルドする(Linux + xvfb-run 用)" OFF)

# --- DSPユニットテスト(JUCE不要) ---
if(NORIPUMP_BUILD_TESTS)
    enable_testing()
    add_executable(NoriPumpTests tests/PumpTests.cpp)
    if(NOT MSVC)
        target_compile_options(NoriPumpTests PRIVATE -O2)
    endif()
    add_test(NAME NoriPumpTests COMMAND NoriPumpTests)
endif()

if(NOT NORIPUMP_BUILD_PLUGIN)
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

if(NORIPUMP_PRO)
    set(NORIPUMP_PRODUCT_NAME "NoriPump")
    set(NORIPUMP_PLUGIN_CODE  Nrpp)
else()
    set(NORIPUMP_PRODUCT_NAME "NoriPump Free")
    set(NORIPUMP_PLUGIN_CODE  Nrpf)
endif()

juce_add_plugin(NoriPump
    COMPANY_NAME "ShotaArakawa"
    PLUGIN_MANUFACTURER_CODE Shar
    PLUGIN_CODE ${NORIPUMP_PLUGIN_CODE}
    FORMATS VST3 Standalone
    PRODUCT_NAME "${NORIPUMP_PRODUCT_NAME}"
    IS_SYNTH FALSE
    NEEDS_MIDI_INPUT FALSE
    NEEDS_MIDI_OUTPUT FALSE
    VST3_CATEGORIES Fx Dynamics
    COPY_PLUGIN_AFTER_BUILD FALSE)

target_sources(NoriPump PRIVATE
    Source/PluginProcessor.cpp
    Source/PluginEditor.cpp)

target_compile_definitions(NoriPump PUBLIC
    JUCE_WEB_BROWSER=0
    JUCE_USE_CURL=0
    JUCE_VST3_CAN_REPLACE_VST2=0
    NORIPUMP_PRO=$<BOOL:${NORIPUMP_PRO}>)

target_link_libraries(NoriPump
    PRIVATE juce::juce_audio_utils juce::juce_dsp
    PUBLIC juce::juce_recommended_config_flags juce::juce_recommended_lto_flags juce::juce_recommended_warning_flags)

if(NORIPUMP_BUILD_SNAPSHOT)
    juce_add_console_app(NoriPumpSnapshot PRODUCT_NAME "NoriPumpSnapshot")
    target_sources(NoriPumpSnapshot PRIVATE tools/Snapshot.cpp Source/PluginProcessor.cpp Source/PluginEditor.cpp)
    target_compile_definitions(NoriPumpSnapshot PRIVATE
        JUCE_WEB_BROWSER=0 JUCE_USE_CURL=0 JUCE_MODAL_LOOPS_PERMITTED=1
        JucePlugin_Name="${NORIPUMP_PRODUCT_NAME}"
        NORIPUMP_PRO=$<BOOL:${NORIPUMP_PRO}>)
    target_link_libraries(NoriPumpSnapshot PRIVATE juce::juce_audio_utils juce::juce_recommended_config_flags)
endif()
