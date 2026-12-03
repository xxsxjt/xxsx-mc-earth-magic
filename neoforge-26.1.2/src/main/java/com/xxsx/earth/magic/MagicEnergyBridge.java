package com.xxsx.earth.magic;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.compat.ThirdPartyCompatSpec;
import com.xxsx.earth.core.energy.ContextualEnergyInteraction;
import com.xxsx.earth.core.energy.EnergyConservationPolicy;
import com.xxsx.earth.core.energy.EnergyDomain;
import com.xxsx.earth.core.energy.EnergyRegistry;
import com.xxsx.earth.core.energy.EnergyTypeSpec;
import com.xxsx.earth.core.matter.ItemSubstanceRegistry;
import com.xxsx.earth.core.matter.MatterMixture;
import com.xxsx.earth.core.matter.MiscibilityGroup;
import com.xxsx.earth.core.matter.SubstancePhase;
import com.xxsx.earth.core.matter.SubstanceSpec;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Registers Earth: Magic's heterogeneous Arcane Aether / Mana domain, contextual pyromancy
 * thermal interaction, world-space liquid aether dissolution/immersion hooks, and opt-in
 * third-party magic ecosystem soft-compat profiles with {@code earth_core v0.7.1+}.
 */
public final class MagicEnergyBridge {
    public static final String ARCANE_AETHER_ID = "earth_magic:arcane_aether";
    public static final String LIQUID_AETHER_SUBSTANCE_ID = "earth_magic:liquid_aether";
    public static final String PYROMANCY_HEARTH_ID = "earth_magic:pyromancy_hearth_heating";
    public static final String COMPAT_IRONS_SPELLBOOKS_ID = "earth_magic:compat_irons_spellbooks";
    public static final String COMPAT_BOTANIA_ID = "earth_magic:compat_botania";
    public static final String COMPAT_OCCULTISM_ID = "earth_magic:compat_occultism";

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

        // World water dissolution profiles: drop crystals/salts/dust into ponds or cauldrons -> 3D liquid aether diffusion
        EarthCoreApi.itemSubstances().register(new ItemSubstanceRegistry.ItemSubstanceProfile(
                "earth_magic:aether_crystal",
                MatterMixture.single(LIQUID_AETHER_SUBSTANCE_ID, SubstancePhase.SOLID, 250_000L, 293),
                LIQUID_AETHER_SUBSTANCE_ID,
                120_000,
                false,
                0,
                false
        ));
        EarthCoreApi.itemSubstances().register(new ItemSubstanceRegistry.ItemSubstanceProfile(
                "earth_magic:crystallized_mana_salt",
                MatterMixture.single(LIQUID_AETHER_SUBSTANCE_ID, SubstancePhase.POWDER, 200_000L, 293),
                LIQUID_AETHER_SUBSTANCE_ID,
                90_000,
                false,
                0,
                false
        ));
        EarthCoreApi.itemSubstances().register(new ItemSubstanceRegistry.ItemSubstanceProfile(
                "earth_magic:arcane_dust",
                MatterMixture.single(LIQUID_AETHER_SUBSTANCE_ID, SubstancePhase.POWDER, 100_000L, 293),
                LIQUID_AETHER_SUBSTANCE_ID,
                45_000,
                false,
                0,
                false
        ));
        EarthCoreApi.itemSubstances().register(new ItemSubstanceRegistry.ItemSubstanceProfile(
                "earth_magic:aether_shard",
                MatterMixture.single(LIQUID_AETHER_SUBSTANCE_ID, SubstancePhase.SOLID, 80_000L, 293),
                LIQUID_AETHER_SUBSTANCE_ID,
                35_000,
                false,
                0,
                false
        ));
        EarthCoreApi.itemSubstances().registerPrecipitate(
                LIQUID_AETHER_SUBSTANCE_ID,
                "earth_magic:crystallized_mana_salt"
        );

        // World fluid immersion hook: bathing in liquid-aether-infused water gently restores Mana;
        // extreme concentrations (>= 45%) cause brief arcane over-saturation recoil.
        EarthCoreApi.fluids().registerImmersionHook((level, player, pos, sparseCell, effectiveComposition) -> {
            if (level == null || player == null || effectiveComposition == null) {
                return;
            }
            if (level.getGameTime() % 20L != 0L) {
                return;
            }
            int aetherPermille = effectiveComposition.concentrationOf(LIQUID_AETHER_SUBSTANCE_ID);
            if (aetherPermille < 15) {
                return;
            }
            double maxMana = ArcanaPower.getMaxMana(player);
            double currentMana = ArcanaPower.getCurrentMana(player);
            double gain = computeImmersionManaGain(aetherPermille);
            if (currentMana < maxMana && gain > 0.0D) {
                ArcanaPower.setCurrentMana(player, Math.min(maxMana, currentMana + gain));
            }
            if (aetherPermille >= 450 && !player.isCreative() && !player.isSpectator()) {
                player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 60, 0, true, false, true));
            }
        });

        // Opt-in third-party magic ecosystem soft-compat profiles (zero hard dependencies)
        EarthCoreApi.thirdPartyCompat().register(new ThirdPartyCompatSpec(
                COMPAT_IRONS_SPELLBOOKS_ID,
                "irons_spellbooks",
                "earth_magic",
                "mana",
                "compat.earth_magic.irons_spellbooks",
                Set.of("mana_resonance", "spell_focus_synergy", "leyline_attunement")
        ));
        EarthCoreApi.thirdPartyCompat().register(new ThirdPartyCompatSpec(
                COMPAT_BOTANIA_ID,
                "botania",
                "earth_magic",
                "mana",
                "compat.earth_magic.botania",
                Set.of("botanical_aether_diffusion", "mana_pool_solute_bridge")
        ));
        EarthCoreApi.thirdPartyCompat().register(new ThirdPartyCompatSpec(
                COMPAT_OCCULTISM_ID,
                "occultism",
                "earth_magic",
                "ritual",
                "compat.earth_magic.occultism",
                Set.of("ritual_chalk_resonance", "familiar_contract_bridge")
        ));
    }

    /**
     * Pure helper for mana gained per second when immersed in liquid-aether solution (permille 0..1000).
     */
    public static double computeImmersionManaGain(int aetherPermille) {
        if (aetherPermille < 15) {
            return 0.0D;
        }
        return Math.min(4.0D, 0.4D + aetherPermille * 0.015D);
    }
}
