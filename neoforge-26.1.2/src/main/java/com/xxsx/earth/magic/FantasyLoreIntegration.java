package com.xxsx.earth.magic;

import java.lang.reflect.Method;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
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
import net.neoforged.fml.ModList;

/**
 * Optional Earth: Lore facade for Earth: Magic (Plan A v0.11.6).
 * Zero direct lore-mod imports; degrades safely to standalone play when earth_lore is absent.
 */
public final class FantasyLoreIntegration {

    public interface LoreHooks {
        void init(IEventBus forgeBus);
        Item.Properties applyNotesLoreComponent(Item.Properties props, List<Identifier> nodes);
        InteractionResult useNotesItem(Level level, Player player, InteractionHand hand, ItemStack stack, List<Identifier> defaultNodes);
        void cancelStudy(ServerPlayer player);
        boolean knows(ServerPlayer player, Identifier node);
        List<Identifier> checkMachineProductMissing(BlockEntity be, Object product);
        void setMachineFault(BlockEntity be, String faultCode, List<Identifier> missing);
        void clearMachineFault(BlockEntity be);
        void recordMade(ServerPlayer player, Item item, int count);
        String capMachineGradeId(BlockEntity be, Object product, String wantedGradeId);
        Optional<UUID> machineOwner(BlockEntity be);
        List<MerchantOffer> teachingOffers(ServerLevel level, EntityType<?> entityType);
    }

    public static final int LITERATURE_USE_DURATION = 72000;

    public static final Identifier DISCIPLINE_MAG = Identifier.fromNamespaceAndPath("earth_lore", "mag");

    public static final Identifier K_MAG_01_ARCANE_INITIATION = node("arcane_initiation");
    public static final Identifier K_MAG_02_ARCANE_RESEARCH_2 = node("arcane_research_2");
    public static final Identifier K_MAG_03_ARCANE_RESEARCH_3 = node("arcane_research_3");
    public static final Identifier K_MAG_04_ARCANE_RESEARCH_4 = node("arcane_research_4");
    public static final Identifier K_MAG_05_ARCANE_RESEARCH_5 = node("arcane_research_5");
    public static final Identifier K_MAG_06_AETHER_CRYSTALS = node("aether_crystals");
    public static final Identifier K_MAG_07_BODY_WARD = node("body_ward");
    public static final Identifier K_MAG_08_BREATH_WARD = node("breath_ward");
    public static final Identifier K_MAG_09_RUNE_CARVING = node("rune_carving");
    public static final Identifier K_MAG_10_RUNE_COMBINATION = node("rune_combination");
    public static final Identifier K_MAG_11_JADE_RUNES = node("jade_runes");
    public static final Identifier K_MAG_12_GEM_SOCKETING = node("gem_socketing");
    public static final Identifier K_MAG_13_RITUALS = node("rituals");
    public static final Identifier K_MAG_14_FOCI_AND_SCROLLS = node("foci_and_scrolls");
    public static final Identifier K_MAG_15_FAMILIARS = node("familiars");
    public static final Identifier K_MAG_16_EVOCATION = node("evocation");
    public static final Identifier K_MAG_17_ILLUSION = node("illusion");
    public static final Identifier K_MAG_18_TRANSLOCATION = node("translocation");
    public static final Identifier K_MAG_19_ALCHEMY = node("alchemy");
    public static final Identifier K_MAG_20_AETHER_STORAGE = node("aether_storage");
    public static final Identifier K_MAG_21_CONSTRUCTS = node("constructs");
    public static final Identifier K_MAG_22_AETHER_SENSING = node("aether_sensing");
    public static final Identifier K_MAG_23_MAGIC_MASTERY = node("magic_mastery");

    private static final Identifier[] RESEARCH_LEVEL_NODES = {
            K_MAG_01_ARCANE_INITIATION,
            K_MAG_02_ARCANE_RESEARCH_2,
            K_MAG_03_ARCANE_RESEARCH_3,
            K_MAG_04_ARCANE_RESEARCH_4,
            K_MAG_05_ARCANE_RESEARCH_5
    };

    private static volatile Boolean testLoreLoadedOverride = null;
    private static volatile LoreHooks cachedHooks = null;
    private static volatile boolean hooksResolved = false;

    private FantasyLoreIntegration() {
    }

    public static Identifier node(String slug) {
        return Identifier.fromNamespaceAndPath("earth_magic", "mag/" + slug);
    }

    static void setTestLoreLoadedOverride(Boolean override) {
        testLoreLoadedOverride = override;
        cachedHooks = null;
        hooksResolved = false;
    }

    public static boolean isLoreLoaded() {
        Boolean ov = testLoreLoadedOverride;
        if (ov != null) {
            return ov;
        }
        try {
            ModList list = ModList.get();
            if (list != null) {
                return list.isLoaded("earth_lore");
            }
        } catch (Throwable ignored) {
            // Pure JUnit environment without NeoForge ModList bootstrap.
        }
        return false;
    }

    private static LoreHooks hooks() {
        if (!isLoreLoaded()) {
            return null;
        }
        if (!hooksResolved) {
            synchronized (FantasyLoreIntegration.class) {
                if (!hooksResolved) {
                    try {
                        Class<?> cls = Class.forName("com.xxsx.earth.magic.compat.MagicLoreCompat");
                        cachedHooks = (LoreHooks) cls.getDeclaredConstructor().newInstance();
                    } catch (Throwable ignored) {
                        cachedHooks = null;
                    }
                    hooksResolved = true;
                }
            }
        }
        return cachedHooks;
    }

    public static Identifier focusNode(ArcaneFocus focus) {
        return switch (focus) {
            case ATTUNEMENT -> K_MAG_01_ARCANE_INITIATION;
            case BODY_WARD -> K_MAG_07_BODY_WARD;
            case BREATH_WARD -> K_MAG_08_BREATH_WARD;
            case EVOCATION -> K_MAG_16_EVOCATION;
            case ILLUSION -> K_MAG_17_ILLUSION;
            case TRANSLOCATION -> K_MAG_18_TRANSLOCATION;
        };
    }

    public static void init(IEventBus forgeBus) {
        LoreHooks h = hooks();
        if (h != null) {
            h.init(forgeBus);
        }
    }

    public static Item.Properties applyNotesLoreComponent(Item.Properties props, List<Identifier> nodes) {
        LoreHooks h = hooks();
        return h != null ? h.applyNotesLoreComponent(props, nodes) : props;
    }

    public static InteractionResult useLoreNotes(Level level, Player player, InteractionHand hand, ItemStack stack, List<Identifier> defaultNodes) {
        LoreHooks h = hooks();
        if (h == null) {
            return InteractionResult.PASS;
        }
        return h.useNotesItem(level, player, hand, stack, defaultNodes);
    }

    public static void cancelStudy(ServerPlayer player) {
        LoreHooks h = hooks();
        if (h != null) {
            h.cancelStudy(player);
        }
    }

    public static Set<Identifier> computeMigratedNodes(int magicResearchLevel, int bodyWardLevel, int breathWardLevel) {
        Set<Identifier> granted = new LinkedHashSet<>();
        int cappedResearch = Math.max(0, Math.min(RESEARCH_LEVEL_NODES.length, magicResearchLevel));
        for (int i = 1; i <= cappedResearch; i++) {
            granted.add(RESEARCH_LEVEL_NODES[i - 1]);
        }
        if (bodyWardLevel >= 1) {
            granted.add(K_MAG_07_BODY_WARD);
        }
        if (breathWardLevel >= 1) {
            granted.add(K_MAG_08_BREATH_WARD);
        }
        return granted;
    }

    public static boolean knowsInitiation(ServerPlayer player) {
        LoreHooks h = hooks();
        return (h != null && h.knows(player, K_MAG_01_ARCANE_INITIATION))
                || ArcanaPower.getMagicResearchLevel(player) >= 1;
    }

    public static boolean knowsFocus(ServerPlayer player, ArcaneFocus focus) {
        LoreHooks h = hooks();
        return (h != null && h.knows(player, focusNode(focus)))
                || focus.isUnlockedByLegacyTag(player);
    }

    public static boolean knowsConstructs(ServerPlayer player) {
        LoreHooks h = hooks();
        return h == null || h.knows(player, K_MAG_21_CONSTRUCTS);
    }

    public static boolean knowsCustomSpells(ServerPlayer player) {
        LoreHooks h = hooks();
        return h == null || h.knows(player, K_MAG_14_FOCI_AND_SCROLLS);
    }

    public static List<Identifier> checkMachineProductMissing(BlockEntity be, Object product) {
        LoreHooks h = hooks();
        return h == null ? List.of() : h.checkMachineProductMissing(be, product);
    }

    public static void setMachineFault(BlockEntity be, String faultCode, List<Identifier> missing) {
        LoreHooks h = hooks();
        if (h != null) {
            h.setMachineFault(be, faultCode, missing);
        }
    }

    public static void clearMachineFault(BlockEntity be) {
        LoreHooks h = hooks();
        if (h != null) {
            h.clearMachineFault(be);
        }
    }

    public static void recordMade(ServerPlayer player, Item item, int count) {
        LoreHooks h = hooks();
        if (h != null) {
            h.recordMade(player, item, count);
        }
    }

    public static String capMachineGradeId(BlockEntity be, Object product, String wantedGradeId) {
        LoreHooks h = hooks();
        if (h == null) {
            return wantedGradeId == null ? "fine" : wantedGradeId;
        }
        return h.capMachineGradeId(be, product, wantedGradeId);
    }

    public static Optional<UUID> machineOwner(BlockEntity be) {
        LoreHooks h = hooks();
        return h == null ? Optional.empty() : h.machineOwner(be);
    }

    public static List<MerchantOffer> teachingOffers(ServerLevel level, EntityType<?> entityType) {
        LoreHooks h = hooks();
        return h == null ? List.of() : h.teachingOffers(level, entityType);
    }

    public static boolean openLoreTreeScreen() {
        if (!isLoreLoaded()) {
            return false;
        }
        try {
            Class<?> cls = Class.forName("com.xxsx.earth.magic.compat.MagicLoreClientCompat");
            Method m = cls.getMethod("openLoreTree", Identifier.class);
            m.invoke(null, DISCIPLINE_MAG);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
