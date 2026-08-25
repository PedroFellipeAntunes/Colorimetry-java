package colorimetry.engine;

import colorimetry.ColorSpace;

import java.util.List;

/**
 * Cached chain resolution data for a source-target conversion pair.
 * Used internally by {@link ColorConverter} to avoid rebuilding chains
 * on repeated conversions between the same pair of spaces.
 */
final class ChainCache {
    ColorSpace source;
    ColorSpace target;
    List<ColorSpace> sourceChain;
    List<ColorSpace> targetChain;
    int lcaIndex;
}