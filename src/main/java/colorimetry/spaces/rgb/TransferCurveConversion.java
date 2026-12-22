package colorimetry.spaces.rgb;

/**
 * Conversion of an encoded RGB space to its linear-light parent through a
 * transfer curve, on raw values in [0, max].
 */
final class TransferCurveConversion implements RgbConversion {
    private final TransferCurve curve;
    private final double max;

    /**
     * @param curve transfer curve between linear and encoded values
     * @param max raw value of a full channel
     */
    TransferCurveConversion(TransferCurve curve, double max) {
        this.curve = curve;
        this.max = max;
    }

    @Override
    public double[] toParent(double[] raw) {
        return curve.decode(raw, max);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        return curve.encode(parentRaw, max);
    }
}
