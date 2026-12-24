package colorimetry.types;

import colorimetry.ColorSpace;

/**
 * Color spaces with L/a/b channel structure: a lightness and two opponent
 * channels.
 *
 * Implemented by CIE Lab, CIE Luv, OK Lab and JzAzBz. The polar conversion
 * math (C = sqrt(a² + b²), h = atan2(b, a)) is identical for any Lab-like
 * space, so the polar forms, which extend {@link PolarLabSpace}, accept any
 * LabLike parent through their factories: {@code CieLch.of},
 * {@code CieLchuv.of}, {@code Oklch.of} and {@code JzCzHz.of}. MSH accepts
 * one too, through {@code Msh.of}.
 */
public interface LabLike extends ColorSpace {
    /**
     * The largest chroma, sqrt(a² + b²), of the 8-bit sRGB cube in this
     * space, rounded outward to 4 decimals: the range of the chroma of a
     * polar form of this space.
     *
     * @return the chroma extent, in this space's units
     */
    double chromaExtent();

    /**
     * The largest magnitude, sqrt(L² + a² + b²), of the 8-bit sRGB cube in
     * this space, rounded outward to 4 decimals: the range of the magnitude
     * of MSH on this space.
     *
     * @return the magnitude extent, in this space's units
     */
    double magnitudeExtent();
}
