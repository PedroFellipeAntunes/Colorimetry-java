package colorimetry.spaces.rgb;

/**
 * How the raw values of an RGB space reach its parent and come back: through
 * the primaries matrix for a linear-light space ({@link PrimariesConversion})
 * or through a transfer curve for an encoded one
 * ({@link TransferCurveConversion}).
 */
interface RgbConversion {
    /**
     * @param raw raw values of the RGB space
     * @return raw values of its parent, in a new array
     */
    double[] toParent(double[] raw);

    /**
     * @param parentRaw raw values of the parent
     * @return raw values of the RGB space, in a new array
     */
    double[] fromParent(double[] parentRaw);
}
