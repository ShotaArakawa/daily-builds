package com.shotaarakawa.eardrill.core;

/** 鳴らし方。 */
public enum Style {
    /** 低い音→高い音 */
    ASCENDING,
    /** 高い音→低い音 */
    DESCENDING,
    /** 上行か下行をランダム(出題時に ASCENDING / DESCENDING に確定する) */
    MELODIC_RANDOM,
    /** 同時に鳴らす */
    HARMONIC,
    /** 分散和音で1回、そのあと同時に */
    ARPEGGIO_THEN_BLOCK
}
