package colorimetry_test.unit;

import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.cie.CieLch;
import colorimetry.spaces.cie.CieLchuv;
import colorimetry.spaces.cie.CieLuv;
import colorimetry.spaces.perceptual.JzAzBz;
import colorimetry.spaces.perceptual.JzCzHz;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.perceptual.Oklch;
import colorimetry.types.LabLike;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * PolarLabSpace: validation of its constructor arguments, the channel
 * layout it builds from the parent, and the of(LabLike) factories of the
 * polar spaces, CIE Luv included now that it is Lab-like.
 */
class PolarLabSpaceTests {
    private static final String[] NAMES = {"Lightness", "Chroma", "Hue"};

    @Test
    void nullArgumentsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> SamplePolarSpace.of(null, CieLab.INSTANCE, CieLab.INSTANCE, NAMES, 150.0));
        assertThrows(IllegalArgumentException.class, () -> SamplePolarSpace.of("Sample", null, CieLab.INSTANCE, NAMES, 150.0));
        assertThrows(IllegalArgumentException.class, () -> SamplePolarSpace.of("Sample", CieLab.INSTANCE, null, NAMES, 150.0));
        assertThrows(IllegalArgumentException.class, () -> SamplePolarSpace.of("Sample", CieLab.INSTANCE, CieLab.INSTANCE, null, 150.0));
    }

    @Test
    void channelNamesMustBeThree() {
        String[] two = {"Lightness", "Chroma"};
        String[] four = {"Lightness", "Chroma", "Hue", "Extra"};

        assertThrows(IllegalArgumentException.class, () -> SamplePolarSpace.of("Sample", CieLab.INSTANCE, CieLab.INSTANCE, two, 150.0));
        assertThrows(IllegalArgumentException.class, () -> SamplePolarSpace.of("Sample", CieLab.INSTANCE, CieLab.INSTANCE, four, 150.0));
    }

    @Test
    void chromaMaximumMustBeFinite() {
        assertThrows(IllegalArgumentException.class, () -> SamplePolarSpace.of("Sample", CieLab.INSTANCE, CieLab.INSTANCE, NAMES, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> SamplePolarSpace.of("Sample", CieLab.INSTANCE, CieLab.INSTANCE, NAMES, Double.POSITIVE_INFINITY));
    }

    @Test
    void layoutComesFromTheParentAndTheChromaMaximum() {
        SamplePolarSpace space = SamplePolarSpace.of("Sample", JzAzBz.INSTANCE, CieLab.INSTANCE, NAMES, 0.5);

        assertEquals(3, space.componentCount());
        assertArrayEquals(new double[] {0.0, 0.0, 0.0}, new double[] {space.componentMin(0), space.componentMin(1), space.componentMin(2)});
        assertArrayEquals(new double[] {JzAzBz.INSTANCE.componentMax(0), 0.5, 360.0}, new double[] {space.componentMax(0), space.componentMax(1), space.componentMax(2)});
        // Lightness is bounded when the parent's is: JzAzBz Jz is not
        assertFalse(space.isChannelBounded(0));
        assertTrue(SamplePolarSpace.of("Sample", CieLab.INSTANCE, CieLab.INSTANCE, NAMES, 150.0).isChannelBounded(0));
        assertFalse(space.isChannelBounded(1));
        assertTrue(space.isChannelBounded(2));
        assertTrue(space.isCylindrical());
        assertEquals(2, space.hueChannel());
        assertEquals(1, space.radialChannel());
        assertSame(JzAzBz.INSTANCE, space.parentSpace());
        assertEquals(LabLike.class, space.acceptedParentType());
    }

    @Test
    void displayNameStandsAloneOnlyWithTheDefaultParent() {
        assertEquals("Sample", SamplePolarSpace.of("Sample", CieLab.INSTANCE, CieLab.INSTANCE, NAMES, 150.0).displayName());
        assertEquals("Sample (" + Oklab.INSTANCE.displayName() + ")", SamplePolarSpace.of("Sample", Oklab.INSTANCE, CieLab.INSTANCE, NAMES, 150.0).displayName());
    }

    @Test
    void factoriesOnTheDefaultParentMatchTheInstances() {
        assertEquals(CieLch.INSTANCE.displayName(), CieLch.of(CieLab.INSTANCE).displayName());
        assertEquals(Oklch.INSTANCE.displayName(), Oklch.of(Oklab.INSTANCE).displayName());
        assertEquals(JzCzHz.INSTANCE.displayName(), JzCzHz.of(JzAzBz.INSTANCE).displayName());
        assertEquals(CieLchuv.INSTANCE.displayName(), CieLchuv.of(CieLuv.INSTANCE).displayName());
    }

    @Test
    void factoriesAcceptAnyLabLikeParent() {
        CieLch overLuv = CieLch.of(CieLuv.INSTANCE);
        CieLchuv overLab = CieLchuv.of(CieLab.INSTANCE);

        assertEquals("CIE LCh (" + CieLuv.INSTANCE.displayName() + ")", overLuv.displayName());
        assertSame(CieLuv.INSTANCE, overLuv.parentSpace());
        assertEquals("CIE LCHuv (" + CieLab.INSTANCE.displayName() + ")", overLab.displayName());
        assertEquals(Oklab.INSTANCE.componentMax(0), Oklch.of(Oklab.INSTANCE).componentMax(0));
        assertEquals(JzAzBz.INSTANCE.componentMax(0), JzCzHz.of(JzAzBz.INSTANCE).componentMax(0));
    }

    @Test
    void cieLuvIsLabLike() {
        assertTrue(LabLike.class.isInstance(CieLuv.INSTANCE));
        assertEquals(LabLike.class, CieLchuv.INSTANCE.acceptedParentType());
    }
}
