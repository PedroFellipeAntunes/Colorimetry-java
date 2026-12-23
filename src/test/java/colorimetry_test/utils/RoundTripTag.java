package colorimetry_test.utils;

/**
 * Result category for one source-target pair.
 *
 * PASS: no significant error. CLIP: all errors explained by gamut
 * clipping. WARN: small unexplained errors. FAIL: large unexplained
 * errors or exceptions.
 */
public enum RoundTripTag {
    PASS, CLIP, WARN, FAIL
}
