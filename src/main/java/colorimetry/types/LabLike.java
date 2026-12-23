package colorimetry.types;

import colorimetry.ColorSpace;

/**
 * Marker interface for color spaces with L/a/b channel structure.
 *
 * Implemented by CIE Lab, CIE Luv, OK Lab and JzAzBz. The polar conversion
 * math (C = sqrt(a² + b²), h = atan2(b, a)) is identical for any Lab-like
 * space, so the polar forms, which extend {@link PolarLabSpace}, accept any
 * LabLike parent through their factories: {@code CieLch.of},
 * {@code CieLchuv.of}, {@code Oklch.of} and {@code JzCzHz.of}. MSH accepts
 * one too, through {@code Msh.of}.
 */
public interface LabLike extends ColorSpace {
}
