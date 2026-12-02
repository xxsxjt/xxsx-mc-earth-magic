package com.xxsx.earth.magic;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.energy.ContextualEnergyInteraction;
import com.xxsx.earth.core.energy.EnergyConservationPolicy;
import com.xxsx.earth.core.energy.EnergyDomain;
import com.xxsx.earth.core.energy.EnergyRegistry;
import com.xxsx.earth.core.energy.EnergyTypeSpec;
import com.xxsx.earth.core.matter.MiscibilityGroup;
import com.xxsx.earth.core.matter.SubstancePhase;
import com.xxsx.earth.core.matter.SubstanceSpec;

import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Registers Earth: Magic's heterogeneous Arcane Aether / Mana domain and contextual pyromancy
 * thermal interaction with {@code earth_core v0.7.0}.
 */
public final class MagicEnergyBridge {

    public static final String ARCANE_AETHER_ID = "earth_magic:arcane_aether";
    public static final String LIQUID_AETHER_SUBSTANCE_ID = "earth_magic:liquid_aether";
    public static final String PYROMANCY_HEARTH_ID = "earth_magic:pyromancy_hearth_heating";
    private static final AtomicBoolean REGISTERED = new AtomicBoolean(false);

    private MagicEnergyBridge() {}

    public static void register() {
        if (!REGISTERED.compareAndSet(false, true)) {
            return;
        }
        EarthCoreApi.energies().registerType(new EnergyTypeSpec(
                ARCANE_AETHER_ID,
                EnergyDomain.MANA,
                "Aether",
                EnergyConservationPolicy.AMBIENT_FIELD,
                0x7C4DFF,
                "energy.earth_magic.arcane_aether",
                Set.of("supernatural", "mana", "leyline")
        ));
        EarthCoreApi.energyInteractions().register(new ContextualEnergyInteraction(
                PYROMANCY_HEARTH_ID,
                ARCANE_AETHER_ID,
                EnergyRegistry.THERMAL_HEAT_ID,
                "arcane_brazier",
                "energy_interaction.earth_magic.pyromancy_hearth",
                (consumed, ctx) -> Math.max(0L, Math.round(consumed * 2.2D * ctx.couplingEfficiency()))
        ));
        EarthCoreApi.substances().register(new SubstanceSpec(
                LIQUID_AETHER_SUBSTANCE_ID,
                "substance.earth_magic.liquid_aether",
                SubstancePhase.LIQUID,
                MiscibilityGroup.AQUEOUS,
                965.0D,
                258.0D,
                365.0D,
                0.0D,
                0.72D,
                0.35D,
                0.85D,
                1000,
                0.28D,
                0x9575CD
        ));
    }
}
