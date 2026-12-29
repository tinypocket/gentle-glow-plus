package com.onyx.darie.calin.gentleglowonyxboox.light;

public interface BrightnessAndWarmthToNativeOutputAdapter<TNativeOutput> {
    TNativeOutput toNativeOutput(BrightnessAndWarmth brightnessAndWarmth);

    BrightnessAndWarmth findBrightnessAndWarmthApproximationForNativeOutput(TNativeOutput nativeOutput);
    /** True when the two differ at most in color. */
    default boolean sameBrightness(TNativeOutput one, TNativeOutput other) { return false; }
}
