cmake_minimum_required(VERSION 3.22)
project(WingVox VERSION 0.1.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

option(WINGVOX_BUILD_PLUGIN   "JUCEでプラグインをビルドする" ON)
option(WINGVOX_BUILD_TESTS    "DSPユニットテストをビルドする" ON)
option(WINGVOX_PRO            "有料版(声部数・ピッチずらし・ローカット・広がりを有効化)" ON)
option(WINGVOX_BUILD_SNAPSHOT "画面のPNGを書き出すツールをビルドする(Linux + xvfb-run 用)" OFF)

# --- DSPユニットテスト(JUCE不要) ---
if(WINGVOX_BUILD_TESTS)
    enable_testing()
    add_executable(WingVoxTests tests/DoublerTests.cpp)
    if(NOT MSVC)
        target_compile_options(WingVoxTests PRIVATE -O2)
    endif()
    add_test(NAME WingVoxTests COMMAND WingVoxTests)
endif()

if(NOT WINGVOX_BUILD_PLUGIN)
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

if(WINGVOX_PRO)
    set(WINGVOX_PRODUCT_NAME "WingVox")
    set(WINGVOX_PLUGIN_CODE  Wgvp)
else()
    set(WINGVOX_PRODUCT_NAME "WingVox Free")
    set(WINGVOX_PLUGIN_CODE  Wgvf)
endif()

juce_add_plugin(WingVox
    COMPANY_NAME "ShotaArakawa"
    PLUGIN_MANUFACTURER_CODE Shar
    PLUGIN_CODE ${WINGVOX_PLUGIN_CODE}
    FORMATS VST3 Standalone
    PRODUCT_NAME "${WINGVOX_PRODUCT_NAME}"
    IS_SYNTH FALSE
    NEEDS_MIDI_INPUT FALSE
    NEEDS_MIDI_OUTPUT FALSE
    VST3_CATEGORIES Fx Modulation
    COPY_PLUGIN_AFTER_BUILD FALSE)

target_sources(WingVox PRIVATE
    Source/PluginProcessor.cpp
    Source/PluginEditor.cpp)

target_compile_definitions(WingVox PUBLIC
    JUCE_WEB_BROWSER=0
    JUCE_USE_CURL=0
    JUCE_VST3_CAN_REPLACE_VST2=0
    WINGVOX_PRO=$<BOOL:${WINGVOX_PRO}>)

target_link_libraries(WingVox
    PRIVATE juce::juce_audio_utils juce::juce_dsp
    PUBLIC juce::juce_recommended_config_flags juce::juce_recommended_lto_flags juce::juce_recommended_warning_flags)

if(WINGVOX_BUILD_SNAPSHOT)
    juce_add_console_app(WingVoxSnapshot PRODUCT_NAME "WingVoxSnapshot")
    target_sources(WingVoxSnapshot PRIVATE tools/Snapshot.cpp Source/PluginProcessor.cpp Source/PluginEditor.cpp)
    target_compile_definitions(WingVoxSnapshot PRIVATE
        JUCE_WEB_BROWSER=0 JUCE_USE_CURL=0 JUCE_MODAL_LOOPS_PERMITTED=1
        JucePlugin_Name="${WINGVOX_PRODUCT_NAME}"
        WINGVOX_PRO=$<BOOL:${WINGVOX_PRO}>)
    target_link_libraries(WingVoxSnapshot PRIVATE juce::juce_audio_utils juce::juce_recommended_config_flags)
endif()
