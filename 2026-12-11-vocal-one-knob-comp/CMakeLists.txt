cmake_minimum_required(VERSION 3.22)
project(MaeVox VERSION 0.1.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

option(MAEVOX_BUILD_PLUGIN "JUCEでプラグインをビルドする" ON)
option(MAEVOX_BUILD_TESTS  "DSPユニットテストをビルドする" ON)
option(MAEVOX_PRO          "有料版(アタック/リリース・リミッター・GRメーターを有効化)" ON)

# --- DSPユニットテスト(JUCE不要) ---
if(MAEVOX_BUILD_TESTS)
    enable_testing()
    add_executable(MaeVoxTests tests/VocalCompTests.cpp)
    add_test(NAME MaeVoxTests COMMAND MaeVoxTests)
endif()

if(NOT MAEVOX_BUILD_PLUGIN)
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

if(MAEVOX_PRO)
    set(MAEVOX_PRODUCT_NAME "MaeVox")
    set(MAEVOX_PLUGIN_CODE  Mvxp)
else()
    set(MAEVOX_PRODUCT_NAME "MaeVox Free")
    set(MAEVOX_PLUGIN_CODE  Mvxf)
endif()

juce_add_plugin(MaeVox
    COMPANY_NAME "ShotaArakawa"
    PLUGIN_MANUFACTURER_CODE Shar
    PLUGIN_CODE ${MAEVOX_PLUGIN_CODE}
    FORMATS VST3 Standalone
    PRODUCT_NAME "${MAEVOX_PRODUCT_NAME}"
    IS_SYNTH FALSE
    NEEDS_MIDI_INPUT FALSE
    NEEDS_MIDI_OUTPUT FALSE
    VST3_CATEGORIES Fx Dynamics
    COPY_PLUGIN_AFTER_BUILD FALSE)

target_sources(MaeVox PRIVATE
    Source/PluginProcessor.cpp
    Source/PluginEditor.cpp)

target_compile_definitions(MaeVox PUBLIC
    JUCE_WEB_BROWSER=0
    JUCE_USE_CURL=0
    JUCE_VST3_CAN_REPLACE_VST2=0
    MAEVOX_PRO=$<BOOL:${MAEVOX_PRO}>)

target_link_libraries(MaeVox
    PRIVATE juce::juce_audio_utils juce::juce_dsp
    PUBLIC juce::juce_recommended_config_flags juce::juce_recommended_lto_flags juce::juce_recommended_warning_flags)
