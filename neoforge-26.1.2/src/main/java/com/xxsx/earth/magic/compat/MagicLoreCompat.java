package com.xxsx.earth.magic.compat;

import com.xxsx.earth.lore.api.GateResult;
import com.xxsx.earth.lore.api.Grade;
import com.xxsx.earth.lore.api.GradeAccess;
import com.xxsx.earth.lore.api.LoreApi;
import com.xxsx.earth.lore.api.LoreLearnedEvent;
import com.xxsx.earth.lore.api.LoreMachines;
import com.xxsx.earth.lore.api.LoreMigrator;
import com.xxsx.earth.lore.api.StudyResult;
import com.xxsx.earth.lore.data.LoreText;
import com.xxsx.earth.lore.registry.LoreContent;
import com.xxsx.earth.lore.study.LiteratureItem;
import com.xxsx.earth.lore.study.StudyService;
import com.xxsx.earth.magic.AetherChunkField;
import com.xxsx.earth.magic.ArcanaPower;
import com.xxsx.earth.magic.ArcaneNetwork;
import com.xxsx.earth.magic.FantasyEarth;
import com.xxsx.earth.magic.FantasyLoreIntegration;
import com.xxsx.earth.magic.MagicJourney;
import com.xxsx.earth.magic.RuneItemComponent;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;

/**
 * Isolated optional Earth: Lore bridge for Earth: Magic (Plan A v0.11.6).
 * Loaded strictly via reflection when earth_lore is present.
 */
public final class MagicLoreCompat implements FantasyLoreIntegration.LoreHooks {

    public MagicLoreCompat() {
    }

    private static LoreText notesLoreText(List<Identifier> nodes) {
        return new LoreText(nodes, FantasyLoreIntegration.DISCIPLINE_MAG, "arcane_notes", Optional.empty(), "", 0);
    }

    @Override
    public void init(IEventBus forgeBus) {
        LoreApi.registerCondition("aether", (level, pos) -> AetherChunkField.read(level, pos).value());
        LoreApi.registerMigrator(new LoreMigrator() {
            @Override
            public String id() {
                return "earth_magic:arcana_v1";
            }

            @Override
            public Set<Identifier> nodesFor(ServerPlayer player) {
                return FantasyLoreIntegration.computeMigratedNodes(
                        ArcanaPower.getMagicResearchLevel(player),
                        ArcanaPower.getArcaneBodyWardLevel(player),
                        ArcanaPower.getArcaneBreathWardLevel(player));
            }
        });
        LoreApi.registerGradeAccess(new GradeAccess() {
            @Override
            public Optional<Grade> read(ItemStack stack) {
                RuneItemComponent rune = stack.get(FantasyEarth.RUNE_ITEM_COMPONENT.get());
                if (rune == null) {
                    return Optional.empty();
                }
                return Grade.byId(rune.gemGrade());
            }

            @Override
            public ItemStack write(ItemStack stack, Grade grade) {
                RuneItemComponent rune = stack.get(FantasyEarth.RUNE_ITEM_COMPONENT.get());
                if (rune == null) {
                    return stack;
                }
                stack.set(FantasyEarth.RUNE_ITEM_COMPONENT.get(), rune.withGrade(grade.id()));
                return stack;
            }
        });
        if (forgeBus != null) {
            forgeBus.addListener(MagicLoreCompat::onLoreLearned);
        }
    }

    private static void onLoreLearned(LoreLearnedEvent event) {
        if (event.source() == LoreLearnedEvent.Source.MIGRATE) {
            return;
        }
        ServerPlayer player = event.player();
        Identifier learned = event.node();
        boolean updated = false;
        if (FantasyLoreIntegration.K_MAG_01_ARCANE_INITIATION.equals(learned)) {
            if (ArcanaPower.learnArcaneInitiation(player)) {
                MagicJourney.complete(player, MagicJourney.Milestone.INITIATION);
                updated = true;
            }
        } else if (FantasyLoreIntegration.K_MAG_02_ARCANE_RESEARCH_2.equals(learned)) {
            updated = ArcanaPower.ensureMagicResearchLevelAtLeast(player, 2);
        } else if (FantasyLoreIntegration.K_MAG_03_ARCANE_RESEARCH_3.equals(learned)) {
            updated = ArcanaPower.ensureMagicResearchLevelAtLeast(player, 3);
        } else if (FantasyLoreIntegration.K_MAG_04_ARCANE_RESEARCH_4.equals(learned)) {
            updated = ArcanaPower.ensureMagicResearchLevelAtLeast(player, 4);
        } else if (FantasyLoreIntegration.K_MAG_05_ARCANE_RESEARCH_5.equals(learned)) {
            updated = ArcanaPower.ensureMagicResearchLevelAtLeast(player, 5);
        } else if (FantasyLoreIntegration.K_MAG_07_BODY_WARD.equals(learned)) {
            updated = ArcanaPower.learnArcaneBodyWardFromLore(player);
        } else if (FantasyLoreIntegration.K_MAG_08_BREATH_WARD.equals(learned)) {
            updated = ArcanaPower.learnArcaneBreathWardFromLore(player);
        } else if (FantasyLoreIntegration.K_MAG_16_EVOCATION.equals(learned)) {
            updated = ArcanaPower.learnEvocationFromLore(player);
        } else if (FantasyLoreIntegration.K_MAG_17_ILLUSION.equals(learned)) {
            updated = ArcanaPower.learnIllusionFromLore(player);
        } else if (FantasyLoreIntegration.K_MAG_18_TRANSLOCATION.equals(learned)) {
            updated = ArcanaPower.learnTranslocationFromLore(player);
        }
        if (updated) {
            ArcaneNetwork.sync(player, player.blockPosition(), false);
        }
    }

    @Override
    public Item.Properties applyNotesLoreComponent(Item.Properties props, List<Identifier> nodes) {
        return props.component(LoreContent.LORE_TEXT.get(), notesLoreText(nodes));
    }

    @Override
    public InteractionResult useNotesItem(Level level, Player player, InteractionHand hand, ItemStack stack, List<Identifier> defaultNodes) {
        if (!stack.has(LoreContent.LORE_TEXT.get())) {
            if (defaultNodes != null && !defaultNodes.isEmpty()) {
                stack.set(LoreContent.LORE_TEXT.get(), notesLoreText(defaultNodes));
            } else {
                if (player instanceof ServerPlayer serverPlayer) {
                    serverPlayer.sendOverlayMessage(Component.translatable("lore.earth_lore.fail.lore_text_empty")
                            .withStyle(ChatFormatting.RED));
                }
                return InteractionResult.FAIL;
            }
        }
        if (level.isClientSide()) {
            if (!LiteratureItem.clientCanStudy.test(player, stack)) {
                return InteractionResult.FAIL;
            }
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            StudyResult result = LoreApi.beginStudy(serverPlayer, stack);
            if (!result.started()) {
                serverPlayer.sendOverlayMessage(StudyService.failMessage(result));
                return InteractionResult.FAIL;
            }
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void cancelStudy(ServerPlayer player) {
        if (player != null) {
            StudyService.cancel(player);
        }
    }

    @Override
    public boolean knows(ServerPlayer player, Identifier node) {
        return player != null && LoreApi.knows(player, node);
    }

    @Override
    public List<Identifier> checkMachineProductMissing(BlockEntity be, Object product) {
        GateResult gate = LoreMachines.check(be, product);
        return gate.locked() ? gate.missing() : List.of();
    }

    @Override
    public void setMachineFault(BlockEntity be, String faultCode, List<Identifier> missing) {
        LoreMachines.setFault(be, faultCode, missing);
    }

    @Override
    public void clearMachineFault(BlockEntity be) {
        LoreMachines.clearFault(be);
    }

    @Override
    public void recordMade(ServerPlayer player, Item item, int count) {
        LoreApi.recordMade(player, item, count);
    }

    @Override
    public String capMachineGradeId(BlockEntity be, Object product, String wantedGradeId) {
        Grade wanted = Grade.byId(wantedGradeId).orElse(Grade.FINE);
        Grade capped = LoreMachines.capGrade(be, product, wanted);
        Grade finalCapped = LoreMachines.capGrade(be, FantasyEarth.ALCHEMY_TABLE.get(), capped);
        return finalCapped.id();
    }

    @Override
    public Optional<UUID> machineOwner(BlockEntity be) {
        return LoreMachines.owner(be);
    }

    @Override
    public List<MerchantOffer> teachingOffers(ServerLevel level, EntityType<?> entityType) {
        return LoreApi.teachingOffers(level, entityType);
    }
}
