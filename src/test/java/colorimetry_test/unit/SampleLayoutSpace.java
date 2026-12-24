package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.ChannelLayout;

/**
 * Minimal subclass of AbstractColorSpace for its unit tests: one factory per
 * constructor, identity conversions, and the protected helpers made visible.
 */
final class SampleLayoutSpace extends AbstractColorSpace {
    private SampleLayoutSpace(String displayName, ColorSpace parent, ChannelLayout layout) {
        super(displayName, parent, layout);
    }

    private SampleLayoutSpace(String name, ColorSpace parent, ColorSpace defaultParent, Class<? extends ColorSpace> type, ChannelLayout layout) {
        super(name, parent, defaultParent, type, layout);
    }

    static SampleLayoutSpace fixed(String displayName, ColorSpace parent, ChannelLayout layout) {
        return new SampleLayoutSpace(displayName, parent, layout);
    }

    static SampleLayoutSpace parented(String name, ColorSpace parent, ColorSpace defaultParent, Class<? extends ColorSpace> type, ChannelLayout layout) {
        return new SampleLayoutSpace(name, parent, defaultParent, type, layout);
    }

    @Override
    protected double[] convertToParent(double[] raw) {
        return raw.clone();
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        return parentRaw.clone();
    }

    double[] unitOfParent(double... parentRaw) {
        return parentToUnit(parentRaw);
    }

    double[] parentOfUnit(double... unit) {
        return unitToParent(unit);
    }

    ChannelLayout layoutOfSpace() {
        return layout();
    }
}
