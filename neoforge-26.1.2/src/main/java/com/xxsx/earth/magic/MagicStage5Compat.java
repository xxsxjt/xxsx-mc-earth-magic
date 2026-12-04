package com.xxsx.earth.magic;

import com.xxsx.earth.core.component.EarthCoreComponents;
import com.xxsx.earth.core.forging.ForgingState;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Stage 5 zero-coupling runtime integrations for Earth: Magic:
 * <ul>
 *   <li>Occultism ritual chalk / spirit proximity ambient Aether resonance (zero hard deps)</li>
 *   <li>Liquid Aether / Resonant Flux quenched blade arcane conductivity combat synergy</li>
 * </ul>
 */
public final class MagicStage5Compat {

    private MagicStage5Compat() {
    }

    public record ArcaneBladeSynergy(float bonusArcaneDamage, double manaSiphon, boolean active) {
    }

    public static boolean isOccultismRitualBlockId(String blockId) {
        if (blockId == null || blockId.isBlank()) {
            return false;
        }
        String norm = blockId.trim().toLowerCase(Locale.ROOT);
        if (!norm.startsWith("occultism:")) {
            return false;
        }
        return norm.contains("chalk")
                || norm.contains("bowl")
                || norm.contains("sacrificial")
                || norm.contains("pentacle")
                || norm.contains("candle");
    }

    public static boolean isOccultismSpiritEntityId(String entityTypeId) {
        if (entityTypeId == null || entityTypeId.isBlank()) {
            return false;
        }
        String norm = entityTypeId.trim().toLowerCase(Locale.ROOT);
        if (!norm.startsWith("occultism:")) {
            return false;
        }
        return norm.contains("foliot")
                || norm.contains("djinni")
                || norm.contains("afrit")
                || norm.contains("marid")
                || norm.contains("familiar");
    }

    public static double computeOccultismAetherPulse(int chalkBlocks, int spiritEntities) {
        int chalk = Math.max(0, chalkBlocks);
        int spirits = Math.max(0, spiritEntities);
        if (chalk == 0 && spirits == 0) {
            return 0.0D;
        }
        return Math.min(12.0D, chalk * 0.65D + spirits * 2.5D);
    }

    public static ArcaneBladeSynergy computeQuenchedBladeSynergy(ForgingState state) {
        if (state == null || !state.quenched()) {
            return new ArcaneBladeSynergy(0.0F, 0.0D, false);
        }
        String medium = state.quenchMedium();
        double ratio = Math.min(1.0D, Math.max(0.15D, state.quenchSpiritPpm() / 400_000.0D));
        double temperFactor = state.tempered() ? 1.25D : 0.85D;
        return switch (medium) {
            case "resonant_flux" -> new ArcaneBladeSynergy(
                    (float) Math.min(4.5D, (1.4D + 1.8D * ratio) * temperFactor),
                    Math.min(6.0D, (1.8D + 2.4D * ratio) * temperFactor),
                    true
            );
            case "liquid_aether" -> new ArcaneBladeSynergy(
                    (float) Math.min(4.0D, (1.1D + 1.5D * ratio) * temperFactor),
                    Math.min(5.0D, (1.5D + 2.0D * ratio) * temperFactor),
                    true
            );
            case "spirit_spring" -> new ArcaneBladeSynergy(
                    (float) Math.min(3.0D, (0.7D + 1.0D * ratio) * temperFactor),
                    Math.min(3.5D, (1.0D + 1.2D * ratio) * temperFactor),
                    true
            );
            default -> new ArcaneBladeSynergy(0.0F, 0.0D, false);
        };
    }

    /**
     * Periodically scans nearby blocks & entities for Occultism ritual chalk / spirits (every 80 ticks)
     * and gently replenishes the player's Aether mana pool.
     */
    public static void pulseOccultismResonance(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel serverLevel) || player.tickCount % 80 != 0) {
            return;
        }
        double maxMana = ArcanaPower.getMaxMana(player);
        double curMana = ArcanaPower.getCurrentMana(player);
        if (maxMana <= 0.0D || curMana >= maxMana) {
            return;
        }
        int chalkCount = 0;
        BlockPos center = player.blockPosition();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -4; dz <= 4; dz++) {
                    BlockPos p = center.offset(dx, dy, dz);
                    Identifier bid = BuiltInRegistries.BLOCK.getKey(serverLevel.getBlockState(p).getBlock());
                    if (isOccultismRitualBlockId(bid.toString())) {
                        chalkCount++;
                        if (chalkCount >= 12) break;
                    }
                }
                if (chalkCount >= 12) break;
            }
            if (chalkCount >= 12) break;
        }
        int spiritCount = 0;
        AABB box = player.getBoundingBox().inflate(10.0D);
        for (LivingEntity ent : serverLevel.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
            Identifier eid = BuiltInRegistries.ENTITY_TYPE.getKey(ent.getType());
            if (isOccultismSpiritEntityId(eid.toString())) {
                spiritCount++;
            }
        }
        double gain = computeOccultismAetherPulse(chalkCount, spiritCount);
        if (gain > 0.0D) {
            ArcanaPower.setCurrentMana(player, Math.min(maxMana, curMana + gain));
            ArcaneVfx.moteBurst(serverLevel, player.getX(), player.getY() + 1.0D, player.getZ(), 5, 0.35D);
        }
    }

    /**
     * Applies arcane conductivity bonus damage & mana siphon when striking enemies with a
     * Liquid Aether or Resonant Flux quenched blade forged via {@code earth_core}.
     */
    public static void onOutgoingForgedBladeHit(LivingIncomingDamageEvent event) {
        Entity attackerEntity = event.getSource().getEntity();
        if (!(attackerEntity instanceof ServerPlayer player) || event.getAmount() <= 0.0F) {
            return;
        }
        ItemStack weapon = player.getMainHandItem();
        if (weapon.isEmpty()) {
            return;
        }
        ForgingState forgingState = weapon.get(EarthCoreComponents.FORGING_STATE.get());
        ArcaneBladeSynergy synergy = computeQuenchedBladeSynergy(forgingState);
        if (!synergy.active()) {
            return;
        }
        event.setAmount(event.getAmount() + synergy.bonusArcaneDamage());
        double maxMana = ArcanaPower.getMaxMana(player);
        double curMana = ArcanaPower.getCurrentMana(player);
        if (maxMana > 0.0D && curMana < maxMana) {
            ArcanaPower.setCurrentMana(player, Math.min(maxMana, curMana + synergy.manaSiphon()));
        }
        if (player.level() instanceof ServerLevel sl) {
            LivingEntity victim = event.getEntity();
            ArcaneVfx.moteBurst(sl, victim.getX(), victim.getY() + victim.getBbHeight() * 0.6D, victim.getZ(), 6, 0.25D);
        }
    }
}
