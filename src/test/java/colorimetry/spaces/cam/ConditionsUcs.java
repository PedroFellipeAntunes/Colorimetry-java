package colorimetry.spaces.cam;

/**
 * A UCS on an appearance model built with given viewing conditions, for
 * worked examples outside the public instances' conditions.
 */
final class ConditionsUcs extends CamUcsSpace {
    /**
     * @param parent appearance model the space compresses
     */
    ConditionsUcs(CieCamSpace parent) {
        super("UCS on test conditions", parent, 100.0, 100.0, false);
    }
}
