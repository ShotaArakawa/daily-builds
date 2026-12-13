cmake_minimum_required(VERSION 3.22)
project(LoudNavi VERSION 0.1.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

option(LOUDNAVI_BUILD_PLUGIN "JUCEでプラグインをビルドする" ON)
option(LOUDNAVI_BUILD_TESTS  "計測ユニットテストをビルドする" ON)
option(LOUDNAVI_PRO          "有料版(履歴グラフ・配信先プリセット・LRA・リファレンス比較を有効化)" ON)

# --- 計測ユニットテスト(JUCE不要) ---
if(LOUDNAVI_BUILD_TESTS)
    enable_testing()
    add_executable(LoudNaviTests tests/LoudnessTests.cpp)
    add_test(NAME LoudNaviTests COMMAND LoudNaviTests)
endif()

if(NOT LOUDNAVI_BUILD_PLUGIN)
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

if(LOUDNAVI_PRO)
    set(LOUDNAVI_PRODUCT_NAME "LoudNavi")
    set(LOUDNAVI_PLUGIN_CODE  Lnvp)
else()
    set(LOUDNAVI_PRODUCT_NAME "LoudNavi Free")
    set(LOUDNAVI_PLUGIN_CODE  Lnvf)
endif()

juce_add_plugin(LoudNavi
    COMPANY_NAME "ShotaArakawa"
    PLUGIN_MANUFACTURER_CODE Shar
    PLUGIN_CODE ${LOUDNAVI_PLUGIN_CODE}
    FORMATS VST3 Standalone
    PRODUCT_NAME "${LOUDNAVI_PRODUCT_NAME}"
    IS_SYNTH FALSE
    NEEDS_MIDI_INPUT FALSE
    NEEDS_MIDI_OUTPUT FALSE
    VST3_CATEGORIES Fx Analyzer
    COPY_PLUGIN_AFTER_BUILD FALSE)

target_sources(LoudNavi PRIVATE
    Source/PluginProcessor.cpp
    Source/PluginEditor.cpp)

target_compile_definitions(LoudNavi PUBLIC
    JUCE_WEB_BROWSER=0
    JUCE_USE_CURL=0
    JUCE_VST3_CAN_REPLACE_VST2=0
    LOUDNAVI_PRO=$<BOOL:${LOUDNAVI_PRO}>)

target_link_libraries(LoudNavi
    PRIVATE juce::juce_audio_utils
    PUBLIC juce::juce_recommended_config_flags juce::juce_recommended_lto_flags juce::juce_recommended_warning_flags)

# --- 出品用スクリーンショット書き出しツール(任意) ---
option(LOUDNAVI_BUILD_SNAPSHOT "画面のPNGを書き出すツールをビルドする(Linux + xvfb-run 用)" OFF)
if(LOUDNAVI_BUILD_SNAPSHOT)
    juce_add_console_app(LoudNaviSnapshot PRODUCT_NAME "LoudNaviSnapshot")
    target_sources(LoudNaviSnapshot PRIVATE tools/Snapshot.cpp Source/PluginProcessor.cpp Source/PluginEditor.cpp)
    target_compile_definitions(LoudNaviSnapshot PRIVATE
        JUCE_WEB_BROWSER=0 JUCE_USE_CURL=0 JUCE_MODAL_LOOPS_PERMITTED=1
        JucePlugin_Name="${LOUDNAVI_PRODUCT_NAME}"
        LOUDNAVI_PRO=$<BOOL:${LOUDNAVI_PRO}>)
    target_link_libraries(LoudNaviSnapshot PRIVATE juce::juce_audio_utils juce::juce_recommended_config_flags)
endif()
