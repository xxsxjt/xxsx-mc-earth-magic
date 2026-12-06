package com.xxsx.earth.magic;

import com.xxsx.earth.core.component.EarthCoreComponents;
import com.xxsx.earth.core.forging.ForgingState;
import com.xxsx.earth.magic.entity.RunicWatcherEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Stage 8 closed gameplay loop for {@link RunicWatcherEntity}:
 * <ul>
 *   <li>Tactical counterplay: Runic Aegis Shell reduces mundane damage until shattered by Arcane Focus,
 *       aether-quenched forged weapons, spell/magic damage, or a leaping critical strike.</li>
 *   <li>Unique boss drop ({@code earth_magic:runic_watcher_core}) with tangible downstream crafting uses:
 *       {@code arcane_aegis_talisman} (active mana ward + lethal blow rescue) and
 *       {@code leyline_focus_crystal} (active mana surge & resonance).</li>
 * </ul>
 */
public final class RunicWatcherLoop {
    public static final String SHELL_BROKEN_UNTIL_TAG = "earth_magic_shell_broken_until";
    public static final String AEGIS_RESCUE_CD_TAG = "earth_magic_aegis_rescue_cd";
    public static final int SHELL_BREAK_DURATION_TICKS = 200;
    public static final double AEGIS_ACTIVE_MANA_COST = 35.0D;
    public static final double AEGIS_RESCUE_MANA_COST = 40.0D;
    public static final int AEGIS_RESCUE_COOLDOWN_TICKS = 900;
    public static final double LEYLINE_CRYSTAL_MANA_GAIN = 80.0D;

    private RunicWatcherLoop() {
    }

    public record WatcherDamageOutcome(float finalDamage, boolean shellShattered, boolean reducedByShell) {
    }

    /**
     * Pure damage evaluation for Runic Watcher shell mechanics (unit-tested).
     */
    public static WatcherDamageOutcome evaluateWatcherDamage(
            float rawDamage,
            boolean shellAlreadyBroken,
            boolean arcaneBreakerAttack
    ) {
        if (rawDamage <= 0.0F) {
            return new WatcherDamageOutcome(0.0F, false, false);
        }
        if (shellAlreadyBroken) {
            return new WatcherDamageOutcome(rawDamage * 1.50F, false, false);
        }
        if (arcaneBreakerAttack) {
            return new WatcherDamageOutcome(rawDamage * 1.25F, true, false);
        }
        return new WatcherDamageOutcome(Math.max(1.0F, rawDamage * 0.45F), false, true);
    }

    /**
     * Pure check for whether the Arcane Aegis Talisman triggers lethal damage rescue.
     */
    public static boolean canTriggerAegisRescue(
            float currentHealth,
            float incomingDamage,
            double currentMana,
            long nowTick,
            long cooldownUntilTick
    ) {
        return incomingDamage >= currentHealth
                && currentMana >= AEGIS_RESCUE_MANA_COST
                && nowTick >= cooldownUntilTick;
    }

    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        // 1. Runic Watcher tactical Rune Shell counterplay
        if (victim instanceof RunicWatcherEntity watcher) {
            long now = level.getGameTime();
            long brokenUntil = watcher.getPersistentData().getLongOr(SHELL_BROKEN_UNTIL_TAG, 0L);
            boolean shellBroken = now < brokenUntil;
            boolean isArcaneBreaker = event.getSource().is(DamageTypeTags.WITCH_RESISTANT_TO);
            ServerPlayer attackerPlayer = event.getSource().getEntity() instanceof ServerPlayer sp ? sp : null;
            if (attackerPlayer != null) {
                ItemStack held = attackerPlayer.getMainHandItem();
                if (held.getItem() instanceof ArcaneFocusItem
                        || held.getItem() instanceof SpellScrollItem
                        || held.is(FantasyEarth.LEYLINE_FOCUS_CRYSTAL.get())) {
                    isArcaneBreaker = true;
                } else if (!held.isEmpty()) {
                    ForgingState fs = held.get(EarthCoreComponents.FORGING_STATE.get());
                    if (fs != null && fs.quenched()
                            && ("liquid_aether".equals(fs.quenchMedium()) || "resonant_flux".equals(fs.quenchMedium()))) {
                        isArcaneBreaker = true;
                    }
                }
                // Falling critical strike also cracks the Runic Shell
                if (attackerPlayer.fallDistance > 0.0F && !attackerPlayer.onGround() && !attackerPlayer.isInWater()) {
                    isArcaneBreaker = true;
                }
            }
            WatcherDamageOutcome outcome = evaluateWatcherDamage(event.getAmount(), shellBroken, isArcaneBreaker);
            event.setAmount(outcome.finalDamage());
            if (outcome.shellShattered()) {
                watcher.getPersistentData().putLong(SHELL_BROKEN_UNTIL_TAG, now + SHELL_BREAK_DURATION_TICKS);
                watcher.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2, false, true, true));
                watcher.addEffect(new MobEffectInstance(MobEffects.GLOWING, SHELL_BREAK_DURATION_TICKS, 0, false, false, true));
                level.playSound(null, watcher.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.1F, 0.85F);
                ArcaneVfx.moteBurst(level, watcher.getX(), watcher.getY() + 1.0D, watcher.getZ(), 14, 0.55D);
                if (attackerPlayer != null) {
                    attackerPlayer.sendSystemMessage(
                            Component.translatable("message.earth_magic.watcher_shell_shattered")
                                    .withStyle(ChatFormatting.AQUA), true);
                }
            } else if (outcome.reducedByShell() && attackerPlayer != null && watcher.tickCount % 20 < 4) {
                attackerPlayer.sendSystemMessage(
                        Component.translatable("message.earth_magic.watcher_shell_hint")
                                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
            }
            return;
        }

        // 2. Player carrying Arcane Aegis Talisman: passive lethal blow rescue
        if (victim instanceof ServerPlayer player && hasItemInInventory(player, FantasyEarth.ARCANE_AEGIS_TALISMAN.get())) {
            long now = level.getGameTime();
            long cdUntil = player.getPersistentData().getLongOr(AEGIS_RESCUE_CD_TAG, 0L);
            double curMana = ArcanaPower.getCurrentMana(player);
            if (canTriggerAegisRescue(player.getHealth(), event.getAmount(), curMana, now, cdUntil)) {
                event.setCanceled(true);
                ArcanaPower.setCurrentMana(player, Math.max(0.0D, curMana - AEGIS_RESCUE_MANA_COST));
                player.getPersistentData().putLong(AEGIS_RESCUE_CD_TAG, now + AEGIS_RESCUE_COOLDOWN_TICKS);
                player.setHealth(Math.max(2.0F, Math.min(player.getMaxHealth(), 4.0F)));
                player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, 1, false, true, true));
                player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 1, false, true, true));
                level.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.7F, 1.25F);
                ArcaneVfx.moteBurst(level, player.getX(), player.getY() + 1.0D, player.getZ(), 18, 0.7D);
                player.sendSystemMessage(
                        Component.translatable("message.earth_magic.aegis_rescue_triggered")
                                .withStyle(ChatFormatting.GOLD), true);
            }
        }
    }

    private static boolean hasItemInInventory(Player player, Item target) {
        if (player.getOffhandItem().is(target) || player.getMainHandItem().is(target)) {
            return true;
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(target)) {
                return true;
            }
        }
        return false;
    }

    public static final class ArcaneAegisTalismanItem extends Item {
        public ArcaneAegisTalismanItem(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) {
                return InteractionResult.PASS;
            }
            if (sp.getCooldowns().isOnCooldown(stack)) {
                return InteractionResult.FAIL;
            }
            double curMana = ArcanaPower.getCurrentMana(sp);
            if (curMana < AEGIS_ACTIVE_MANA_COST) {
                sp.sendSystemMessage(Component.translatable("message.earth_magic.not_enough_mana_talisman")
                        .withStyle(ChatFormatting.RED), true);
                return InteractionResult.FAIL;
            }
            ArcanaPower.setCurrentMana(sp, curMana - AEGIS_ACTIVE_MANA_COST);
            sp.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 240, 1, false, true, true));
            sp.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 240, 0, false, true, true));
            AABB pulseBox = sp.getBoundingBox().inflate(4.5D);
            List<LivingEntity> foes = sl.getEntitiesOfClass(LivingEntity.class, pulseBox,
                    e -> e.isAlive() && e != sp && !(e instanceof Player));
            for (LivingEntity foe : foes) {
                double dx = foe.getX() - sp.getX();
                double dz = foe.getZ() - sp.getZ();
                double len = Math.max(0.1D, Math.hypot(dx, dz));
                foe.push((dx / len) * 0.9D, 0.35D, (dz / len) * 0.9D);
                foe.hurtServer(sl, sl.damageSources().magic(), 4.0F);
            }
            sp.getCooldowns().addCooldown(stack, 200);
            sl.playSound(null, sp.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.95F, 1.15F);
            ArcaneVfx.moteBurst(sl, sp.getX(), sp.getY() + 1.0D, sp.getZ(), 16, 0.65D);
            sp.sendSystemMessage(Component.translatable("message.earth_magic.aegis_ward_activated")
                    .withStyle(ChatFormatting.AQUA), true);
            return InteractionResult.SUCCESS;
        }
    }

    public static final class LeylineFocusCrystalItem extends Item {
        public LeylineFocusCrystalItem(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) {
                return InteractionResult.PASS;
            }
            if (sp.getCooldowns().isOnCooldown(stack)) {
                return InteractionResult.FAIL;
            }
            double maxMana = Math.max(LEYLINE_CRYSTAL_MANA_GAIN, ArcanaPower.getMaxMana(sp));
            double curMana = ArcanaPower.getCurrentMana(sp);
            ArcanaPower.setCurrentMana(sp, Math.min(maxMana, curMana + LEYLINE_CRYSTAL_MANA_GAIN));
            sp.addEffect(new MobEffectInstance(MobEffects.HASTE, 900, 0, false, true, true));
            sp.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 900, 0, false, true, true));
            sp.getCooldowns().addCooldown(stack, 500);
            sl.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.1F);
            ArcaneVfx.moteBurst(sl, sp.getX(), sp.getY() + 1.0D, sp.getZ(), 14, 0.5D);
            sp.sendSystemMessage(Component.translatable("message.earth_magic.leyline_surge")
                    .withStyle(ChatFormatting.LIGHT_PURPLE), true);
            return InteractionResult.SUCCESS;
        }
    }
}
