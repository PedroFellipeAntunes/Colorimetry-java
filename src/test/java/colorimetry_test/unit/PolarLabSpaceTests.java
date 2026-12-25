package colorimetry_test.unit;

import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.cie.CieLch;
import colorimetry.spaces.cie.CieLchuv;
import colorimetry.spaces.cie.CieLuv;
import colorimetry.spaces.perceptual.JzAzBz;
import colorimetry.spaces.perceptual.JzCzHz;
import colorimetry.spaces.perceptual.Msh;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.perceptual.Oklch;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.LabLike;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * PolarLabSpace, through a minimal subclass (SamplePolarSpace). Null
 * arguments and a channel name count other than 3 are rejected. The layout
 * comes from the parent's lightness range and chromaExtent(), and chroma is
 * nominal when the parent's opponent channels are. The display name stands
 * alone only with the default parent.
 *
 * The of(LabLike) factories of CIE LCh, CIE LCHuv, OkLCh and JzCzHz give
 * the instances on the default parent and accept any LabLike parent, CIE
 * Luv included.
 */
class PolarLabSpaceTests {
    private static final String[] NAMES = {"Lightness", "Chroma", "Hue"};

    @Test
    void nullArgumentsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> SamplePolarSpace.of(null, CieLab.INSTANCE, CieLab.INSTANCE, NAMES));
        assertThrows(IllegalArgumentException.class, () -> SamplePolarSpace.of("Sample", null, CieLab.INSTANCE, NAMES));
        assertThrows(IllegalArgumentException.class, () -> SamplePolarSpace.of("Sample", CieLab.INSTANCE, null, NAMES));
        assertThrows(IllegalArgumentException.class, () -> SamplePolarSpace.of("Sample", CieLab.INSTANCE, CieLab.INSTANCE, null));
    }

    @Test
    void channelNamesMustBeThree() {
        String[] two = {"Lightness", "Chroma"};
        String[] four = {"Lightness", "Chroma", "Hue", "Extra"};

        assertThrows(IllegalArgumentException.class, () -> SamplePolarSpace.of("Sample", CieLab.INSTANCE, CieLab.INSTANCE, two));
        assertThrows(IllegalArgumentException.class, () -> SamplePolarSpace.of("Sample", CieLab.INSTANCE, CieLab.INSTANCE, four));
    }

    // Chroma is nominal when the parent's opponent channels are: CIE Lab is measured on every white
    @Test
    void chromaIsNominalWhenTheParentsOpponentChannelsAre() {
        assertTrue(SamplePolarSpace.of("Sample", CieLab.INSTANCE, CieLab.INSTANCE, NAMES).isRangeNominal(1));
        assertTrue(SamplePolarSpace.of("Sample", Oklab.INSTANCE, CieLab.INSTANCE, NAMES).isRangeNominal(1));
        assertTrue(SamplePolarSpace.of("Sample", CieLab.of(XyzD65.INSTANCE), CieLab.INSTANCE, NAMES).isRangeNominal(1));
        assertFalse(SamplePolarSpace.of("Sample", SampleLabSpace.INSTANCE, CieLab.INSTANCE, NAMES).isRangeNominal(1));
    }

    @Test
    void layoutComesFromTheParent() {
        SamplePolarSpace space = SamplePolarSpace.of("Sample", JzAzBz.INSTANCE, CieLab.INSTANCE, NAMES);

        assertEquals(3, space.componentCount());
        assertArrayEquals(new double[] {0.0, 0.0, 0.0}, new double[] {space.componentMin(0), space.componentMin(1), space.componentMin(2)});
        assertArrayEquals(new double[] {JzAzBz.INSTANCE.componentMax(0), JzAzBz.INSTANCE.chromaExtent(), 360.0}, new double[] {space.componentMax(0), space.componentMax(1), space.componentMax(2)});
        // Lightness is bounded when the parent's is: JzAzBz Jz is not
        assertFalse(space.isChannelBounded(0));
        assertTrue(SamplePolarSpace.of("Sample", CieLab.INSTANCE, CieLab.INSTANCE, NAMES).isChannelBounded(0));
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
        assertEquals("Sample", SamplePolarSpace.of("Sample", CieLab.INSTANCE, CieLab.INSTANCE, NAMES).displayName());
        assertEquals("Sample (" + Oklab.INSTANCE.displayName() + ")", SamplePolarSpace.of("Sample", Oklab.INSTANCE, CieLab.INSTANCE, NAMES).displayName());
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
        assertEquals(CieLuv.INSTANCE.chromaExtent(), overLuv.componentMax(1));
        assertEquals(CieLab.INSTANCE.chromaExtent(), overLab.componentMax(1));
        assertEquals(CieLuv.INSTANCE.magnitudeExtent(), Msh.of(CieLuv.INSTANCE).componentMax(0));
    }

    @Test
    void cieLuvIsLabLike() {
        assertTrue(LabLike.class.isInstance(CieLuv.INSTANCE));
        assertEquals(LabLike.class, CieLchuv.INSTANCE.acceptedParentType());
    }
}
