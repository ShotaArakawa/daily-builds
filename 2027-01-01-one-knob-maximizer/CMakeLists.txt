cmake_minimum_required(VERSION 3.22)
project(Atsu VERSION 0.1.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

option(ATSU_BUILD_PLUGIN   "JUCEでプラグインをビルドする" ON)
option(ATSU_BUILD_TESTS    "DSPユニットテストをビルドする" ON)
option(ATSU_PRO            "有料版(CEILING・RELEASE・STYLE・WIDTH・LUFS 自動合わせを有効化)" ON)
option(ATSU_BUILD_SNAPSHOT "画面のPNGを書き出すツールをビルドする(Linux + xvfb-run 用)" OFF)

# --- DSPユニットテスト(JUCE不要) ---
if(ATSU_BUILD_TESTS)
    enable_testing()
    add_executable(AtsuTests tests/AtsuTests.cpp)
    if(NOT MSVC)
        target_compile_options(AtsuTests PRIVATE -O2)
    endif()
    add_test(NAME AtsuTests COMMAND AtsuTests)
endif()

if(NOT ATSU_BUILD_PLUGIN)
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

if(ATSU_PRO)
    set(ATSU_PRODUCT_NAME "Atsu")
    set(ATSU_PLUGIN_CODE  Atsp)
else()
    set(ATSU_PRODUCT_NAME "Atsu Free")
    set(ATSU_PLUGIN_CODE  Atsf)
endif()

juce_add_plugin(Atsu
    COMPANY_NAME "ShotaArakawa"
    PLUGIN_MANUFACTURER_CODE Shar
    PLUGIN_CODE ${ATSU_PLUGIN_CODE}
    FORMATS VST3 Standalone
    PRODUCT_NAME "${ATSU_PRODUCT_NAME}"
    IS_SYNTH FALSE
    NEEDS_MIDI_INPUT FALSE
    NEEDS_MIDI_OUTPUT FALSE
    VST3_CATEGORIES Fx Dynamics Mastering
    COPY_PLUGIN_AFTER_BUILD FALSE)

target_sources(Atsu PRIVATE
    Source/PluginProcessor.cpp
    Source/PluginEditor.cpp)

target_compile_definitions(Atsu PUBLIC
    JUCE_WEB_BROWSER=0
    JUCE_USE_CURL=0
    JUCE_VST3_CAN_REPLACE_VST2=0
    ATSU_PRO=$<BOOL:${ATSU_PRO}>)

target_link_libraries(Atsu
    PRIVATE juce::juce_audio_utils juce::juce_dsp
    PUBLIC juce::juce_recommended_config_flags juce::juce_recommended_lto_flags juce::juce_recommended_warning_flags)

if(ATSU_BUILD_SNAPSHOT)
    juce_add_console_app(AtsuSnapshot PRODUCT_NAME "AtsuSnapshot")
    target_sources(AtsuSnapshot PRIVATE tools/Snapshot.cpp Source/PluginProcessor.cpp Source/PluginEditor.cpp)
    target_compile_definitions(AtsuSnapshot PRIVATE
        JUCE_WEB_BROWSER=0 JUCE_USE_CURL=0 JUCE_MODAL_LOOPS_PERMITTED=1
        JucePlugin_Name="${ATSU_PRODUCT_NAME}"
        ATSU_PRO=$<BOOL:${ATSU_PRO}>)
    target_link_libraries(AtsuSnapshot PRIVATE juce::juce_audio_utils juce::juce_recommended_config_flags)
endif()
