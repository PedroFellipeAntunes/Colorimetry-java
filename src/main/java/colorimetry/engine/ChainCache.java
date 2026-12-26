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

    // Per step of the path from A to B (index = position of the step's result on the path, 0 unused): whether its bound applies
    boolean[] checkedAToB;

    // The same for the path from B to A
    boolean[] checkedBToA;

    // Per step of the path from A to B: the snap of its result onto the bounds, null when the step is not checked or its space not fully bounded
    SnapLimits[] snapAToB;

    // The same for the path from B to A
    SnapLimits[] snapBToA;
}
