package colorimetry.types;

/**
 * The role of a channel in a cylindrical layout.
 */
public enum ChannelRole {
    /** Neither hue nor radial. */
    NONE,

    /** The hue angle, in degrees from 0. */
    HUE,

    /** The distance from the achromatic axis, 0 on it (chroma, saturation). */
    RADIAL
}
