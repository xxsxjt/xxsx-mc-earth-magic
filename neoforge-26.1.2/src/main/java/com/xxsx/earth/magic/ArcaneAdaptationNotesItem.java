package com.xxsx.earth.magic;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

public class ArcaneAdaptationNotesItem extends Item {

    public enum Type {
        BODY_WARD("arcane_body_ward_notes", FantasyLoreIntegration.K_MAG_07_BODY_WARD),
        BREATH_WARD("arcane_breath_ward_notes", FantasyLoreIntegration.K_MAG_08_BREATH_WARD),
        EVOCATION("evocation_notes", FantasyLoreIntegration.K_MAG_16_EVOCATION),
        ILLUSION("illusion_notes", FantasyLoreIntegration.K_MAG_17_ILLUSION),
        TRANSLOCATION("translocation_notes", FantasyLoreIntegration.K_MAG_18_TRANSLOCATION);

        private final String id;
        private final Identifier node;

        Type(String id, Identifier node) {
            this.id = id;
            this.node = node;
        }

        public Identifier node() {
            return node;
        }
    }

    private final Type type;

    public ArcaneAdaptationNotesItem(Properties properties, Type type) {
        super(properties);
        this.type = type;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (FantasyLoreIntegration.isLoreLoaded()) {
            return FantasyLoreIntegration.useLoreNotes(level, player, hand, stack, List.of(type.node()));
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            boolean learned = switch (type) {
                case BODY_WARD -> ArcanaPower.learnArcaneBodyWardFromLore(serverPlayer);
                case BREATH_WARD -> ArcanaPower.learnArcaneBreathWardFromLore(serverPlayer);
                case EVOCATION -> ArcanaPower.learnEvocationFromLore(serverPlayer);
                case ILLUSION -> ArcanaPower.learnIllusionFromLore(serverPlayer);
                case TRANSLOCATION -> ArcanaPower.learnTranslocationFromLore(serverPlayer);
            };
            if (learned) {
                ArcaneNetwork.sync(serverPlayer, serverPlayer.blockPosition(), false);
                if (!serverPlayer.getAbilities().instabuild) {
                    stack.shrink(1);
                }
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return FantasyLoreIntegration.LITERATURE_USE_DURATION;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.NONE;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTime) {
        if (entity instanceof ServerPlayer serverPlayer) {
            FantasyLoreIntegration.cancelStudy(serverPlayer);
        }
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("tooltip.earth_magic." + type.id).withStyle(ChatFormatting.LIGHT_PURPLE));
        lines.accept(Component.translatable("tooltip.earth_magic." + type.id + ".use").withStyle(ChatFormatting.GRAY));
    }

    static void sendAdaptationStatus(Player player) {
        player.sendSystemMessage(Component.translatable(
                "message.earth_magic.arcane_adaptation.body_status",
                Math.round(ArcanaPower.getExhaustionReduction(player) * 100.0D),
                Math.round(ArcanaPower.getCombatDamageReduction(player) * 100.0D),
                Math.round((ArcanaPower.getBreathMultiplier(player) - 1.0D) * 100.0D),
                ArcanaPower.format(ArcanaPower.getMaxMana(player)))
                .withStyle(ChatFormatting.DARK_PURPLE));
    }
}
