package com.xxsx.earth.magic;

import com.xxsx.earth.core.forging.ForgingState;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MagicStage5CompatTest {

    @Test
    void detectsOccultismRitualChalkAndSpiritsAndBoundsAetherPulse() {
        assertTrue(MagicStage5Compat.isOccultismRitualBlockId("occultism:chalk_glyph_white"));
        assertTrue(MagicStage5Compat.isOccultismRitualBlockId("occultism:golden_sacrificial_bowl"));
        assertFalse(MagicStage5Compat.isOccultismRitualBlockId("minecraft:stone"));

        assertTrue(MagicStage5Compat.isOccultismSpiritEntityId("occultism:foliot"));
        assertTrue(MagicStage5Compat.isOccultismSpiritEntityId("occultism:djinni_machine_operator"));
        assertTrue(MagicStage5Compat.isOccultismSpiritEntityId("occultism:bat_familiar"));
        assertFalse(MagicStage5Compat.isOccultismSpiritEntityId("minecraft:zombie"));

        assertEquals(0.0D, MagicStage5Compat.computeOccultismAetherPulse(0, 0), 1e-6);
        assertTrue(MagicStage5Compat.computeOccultismAetherPulse(4, 1) > 4.0D);
        assertEquals(12.0D, MagicStage5Compat.computeOccultismAetherPulse(40, 10), 1e-6);
    }

    @Test
    void computesArcaneConductivitySynergyForAetherAndResonantQuenchedBlades() {
        ForgingState plain = ForgingState.ofAlloy(Map.of("earth_core:iron", 1000));
        assertFalse(MagicStage5Compat.computeQuenchedBladeSynergy(plain).active());

        ForgingState aetherBlade = new ForgingState(
                Map.of("earth_core:iron", 985, "earth_core:carbon", 15),
                293, 2, 2, 1,
                true, "liquid_aether", 200_000,
                true, 1, 4, 2
        );
        var aetherSyn = MagicStage5Compat.computeQuenchedBladeSynergy(aetherBlade);
        assertTrue(aetherSyn.active());
        assertTrue(aetherSyn.bonusArcaneDamage() > 2.0F);
        assertTrue(aetherSyn.manaSiphon() > 2.5D);

        ForgingState resonantBlade = new ForgingState(
                Map.of("earth_core:iron", 985, "earth_core:carbon", 15),
                293, 2, 2, 1,
                true, "resonant_flux", 250_000,
                true, 1, 3, 2
        );
        var resonantSyn = MagicStage5Compat.computeQuenchedBladeSynergy(resonantBlade);
        assertTrue(resonantSyn.active());
        assertTrue(resonantSyn.bonusArcaneDamage() > aetherSyn.bonusArcaneDamage());
        assertTrue(resonantSyn.manaSiphon() > aetherSyn.manaSiphon());
    }
}
