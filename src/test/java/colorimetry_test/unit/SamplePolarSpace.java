package colorimetry_test.unit;

import colorimetry.types.LabLike;
import colorimetry.types.PolarLabSpace;

/**
 * Minimal subclass of PolarLabSpace for its unit tests: one factory with
 * every constructor argument.
 */
final class SamplePolarSpace extends PolarLabSpace {
    private SamplePolarSpace(String name, LabLike parent, LabLike defaultParent, String[] names, double chromaMax) {
        super(name, parent, defaultParent, names, chromaMax);
    }

    static SamplePolarSpace of(String name, LabLike parent, LabLike defaultParent, String[] names, double chromaMax) {
        return new SamplePolarSpace(name, parent, defaultParent, names, chromaMax);
    }
}
