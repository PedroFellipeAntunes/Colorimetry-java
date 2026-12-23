package colorimetry.engine;

import colorimetry.ColorSpace;

import java.util.List;

/**
 * Cached chain resolution data for a pair of color spaces (direction-agnostic).
 * Used internally by {@link ColorConverter} to avoid rebuilding chains
 * on repeated conversions between the same pair, regardless of direction.
 */
final class ChainCache {
    ColorSpace spaceA;
    ColorSpace spaceB;
    List<ColorSpace> chainA;
    List<ColorSpace> chainB;
    int lcaInA;
    int lcaInB;
}
