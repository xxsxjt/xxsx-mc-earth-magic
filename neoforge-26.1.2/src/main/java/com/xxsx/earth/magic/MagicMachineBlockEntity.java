package com.xxsx.earth.magic;

import net.minecraft.core.Direction;
import net.minecraft.world.WorldlyContainer;
import org.jetbrains.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class MagicMachineBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {
    public static final int SLOT_PRIMARY = 0;
    public static final int SLOT_REAGENT = 1;
    public static final int INPUT_SLOT_COUNT = 2;
    public static final int SLOT_OUTPUT_START = 2;
    public static final int OUTPUT_SLOT_COUNT = 3;
    public static final int SLOT_COUNT = SLOT_OUTPUT_START + OUTPUT_SLOT_COUNT;
    private static final int[] SLOTS_INPUT = { SLOT_PRIMARY, SLOT_REAGENT };
    private static final int[] SLOTS_OUTPUT = { SLOT_OUTPUT_START, SLOT_OUTPUT_START + 1, SLOT_OUTPUT_START + 2 };

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? SLOTS_OUTPUT : SLOTS_INPUT;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        return direction != Direction.DOWN && index < SLOT_OUTPUT_START && canPlaceItem(index, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return direction == Direction.DOWN && index >= SLOT_OUTPUT_START;
    }
    public static final int DATA_COUNT = 9;
    private static final int INVENTORY_VERSION = 2;
    public static final int ALCHEMY_HEAT_PER_FIELD = 10;
    public static final double EOU_FALLBACK_AEU = 0.1D;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> progress;
                case 1 -> machineProcessTime();
                case 2 -> redstoneMode.id;
                case 3 -> active ? 1 : 0;
                case 4 -> fieldValue;
                case 5 -> (int) Math.round(disturbance);
                case 6 -> structureTier;
                case 7 -> processState.id;
                case 8 -> temperature;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> progress = Math.max(0, value);
                case 2 -> redstoneMode = RedstoneMode.byId(value);
                case 3 -> active = value != 0;
                case 4 -> fieldValue = Math.max(0, value);
                case 5 -> disturbance = Math.max(0, value);
                case 6 -> structureTier = Math.max(0, value);
                case 7 -> processState = ProcessState.byId(value);
                case 8 -> temperature = Math.max(300, Math.min(1300, value));
                default -> {
                }
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    private NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);

    public ItemStack getDisplayItem() {
        for (ItemStack s : items) {
            if (!s.isEmpty()) return s;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @org.jetbrains.annotations.Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
    private int progress;
    private RedstoneMode redstoneMode = RedstoneMode.ALWAYS;
    private boolean active;
    private int fieldValue;
    private double disturbance;
    private int structureTier;
    private ProcessState processState = ProcessState.MISSING_INPUT;
    private String currentRecipeId = "";
    private int temperature = 300;
    private int energyStored = 0;

    public MagicMachineBlockEntity(BlockPos pos, BlockState state) {
        super(FantasyEarth.MAGIC_MACHINE_BLOCK_ENTITY.get(), pos, state);
    }

    public static int computeAlchemyTemperature(int fieldVal) {
        return ArcanaBalance.computeAlchemyTemperature(fieldVal);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MagicMachineBlockEntity machine) {
        boolean changed = machine.active;
        machine.active = false;
        AetherChunkField.Reading reading = AetherChunkField.read(level, pos);
        machine.fieldValue = reading.value();
        machine.disturbance = reading.disturbance();
        machine.structureTier = MagicStructures.tierFor(machine.kind(), level, pos);
        if (machine.kind() == MagicMachineBlock.Kind.ALCHEMY_TABLE
                && (machine.temperature == 300 || level.getGameTime() % 20L == 0L)) {
            machine.temperature = computeAlchemyTemperature(machine.fieldValue);
        }

        if (!machine.redstoneMode.allows(level.hasNeighborSignal(pos))) {
            machine.processState = ProcessState.REDSTONE_PAUSED;
            machine.finishTick(level, pos, state, changed);
            return;
        }
        ItemStack primary = machine.items.get(SLOT_PRIMARY);
        ItemStack reagent = machine.items.get(SLOT_REAGENT);
        if (primary.isEmpty() || reagent.isEmpty()) {
            machine.processState = ProcessState.MISSING_INPUT;
        }
        Optional<MagicMachineBlock.Recipe> match = MagicMachineBlock.findRecipe(machine.kind(), primary, reagent);
        if (match.isEmpty()) {
            if (!primary.isEmpty() && !reagent.isEmpty()) {
                machine.processState = ProcessState.INVALID_COMBINATION;
            }
            if (machine.progress != 0) {
                machine.progress = 0;
                changed = true;
            }
            machine.currentRecipeId = "";
            FantasyLoreIntegration.clearMachineFault(machine);
            machine.finishTick(level, pos, state, changed);
            return;
        }
        MagicMachineBlock.Recipe recipe = match.get();
        if (!recipe.id().equals(machine.currentRecipeId)) {
            machine.progress = 0;
            machine.currentRecipeId = recipe.id();
            changed = true;
        }
        if (!recipe.outputs().isEmpty()) {
            List<net.minecraft.resources.Identifier> missing = FantasyLoreIntegration.checkMachineProductMissing(
                    machine, recipe.outputs().getFirst().item().get().asItem());
            if (!missing.isEmpty()) {
                machine.processState = ProcessState.LORE_LOCKED;
                FantasyLoreIntegration.setMachineFault(machine, "lore_locked", missing);
                machine.finishTick(level, pos, state, changed);
                return;
            }
            FantasyLoreIntegration.clearMachineFault(machine);
        } else {
            FantasyLoreIntegration.clearMachineFault(machine);
        }
        if ("construct_awakening".equals(recipe.id()) && machine.structureTier <= 0) {
            machine.processState = ProcessState.FIELD_LOW;
            FantasyLoreIntegration.setMachineFault(machine, "ritual_not_formed", List.of());
            machine.finishTick(level, pos, state, changed);
            return;
        }
        if (machine.kind() == MagicMachineBlock.Kind.ALCHEMY_TABLE && recipe.requiredTempK() > 0) {
            machine.temperature = computeAlchemyTemperature(machine.fieldValue);
            if (machine.temperature < recipe.requiredTempK()) {
                machine.processState = ProcessState.TOO_COLD;
                FantasyLoreIntegration.setMachineFault(machine, "too_cold", List.of());
                machine.finishTick(level, pos, state, changed);
                return;
            }
        }
        if (recipe.eouPerTick() > 0) {
            if (machine.energyStored >= recipe.eouPerTick()) {
                machine.energyStored -= recipe.eouPerTick();
            } else {
                double aeuNeeded = recipe.eouPerTick() * EOU_FALLBACK_AEU;
                double extractable = AetherLedger.extractableField(reading.value(), reading.disturbance());
                if (extractable + 0.0001D < aeuNeeded) {
                    machine.processState = ProcessState.AETHER_LOW;
                    FantasyLoreIntegration.setMachineFault(machine, "aether_low", List.of());
                    machine.finishTick(level, pos, state, changed);
                    return;
                }
                AetherChunkField.disturb(level, pos, aeuNeeded);
            }
        }
        FantasyLoreIntegration.clearMachineFault(machine);
        int requiredField = machine.effectiveMinField(recipe);
        if (reading.value() < requiredField) {
            machine.processState = ProcessState.FIELD_LOW;
            FantasyLoreIntegration.setMachineFault(machine, "aether_low", List.of());
            machine.finishTick(level, pos, state, changed);
            return;
        }
        if (!machine.canFitOutputs(recipe.outputStacks())) {
            machine.processState = ProcessState.OUTPUT_FULL;
            FantasyLoreIntegration.setMachineFault(machine, "output_blocked", List.of());
            machine.finishTick(level, pos, state, changed);
            return;
        }
        machine.active = true;
        machine.processState = ProcessState.RUNNING;
        machine.progress++;
        changed = true;
        machine.emitWorkingEffects(level, pos);
        if (machine.progress >= machine.machineProcessTime()) {
            if (!recipe.catalyst()) {
                machine.consumeInput(SLOT_PRIMARY, recipe.primary().count());
            }
            machine.consumeInput(SLOT_REAGENT, recipe.reagent().count());
            List<ItemStack> stamped = machine.stampOutputs(level, pos, reading, recipe);
            machine.insertOutputs(stamped);
            ServerPlayer onlineOwner = machine.findOnlineOwner(level);
            if (onlineOwner != null) {
                for (ItemStack outStack : stamped) {
                    FantasyLoreIntegration.recordMade(onlineOwner, outStack.getItem(), outStack.getCount());
                }
            }
            AetherChunkField.disturb(level, pos, Math.max(1.0D, requiredField / (machine.structureTier > 0 ? 10.0D : 8.0D)));
            machine.emitCompletionEffects(level, pos);
            machine.progress = 0;
        }
        machine.finishTick(level, pos, state, changed);
    }

    private List<ItemStack> stampOutputs(Level level, BlockPos pos, AetherChunkField.Reading reading,
                                         MagicMachineBlock.Recipe recipe) {
        List<ItemStack> stamped = new ArrayList<>();
        for (ItemStack raw : recipe.outputStacks()) {
            ItemStack copy = raw.copy();
            if (copy.is(FantasyEarth.AETHER_CRYSTAL.get())) {
                double charge = "aether_infusion".equals(recipe.id()) ? AetherCrystalComponent.CAPACITY_AEU : 0.0D;
                String sig = AetherCrystalComponent.computeSignature(level, pos, reading.mainSourceKey());
                copy.set(FantasyEarth.AETHER_CRYSTAL_COMPONENT.get(),
                        new AetherCrystalComponent(charge, AetherCrystalComponent.CAPACITY_AEU, sig, AetherCrystalComponent.CURRENT_SCHEMA));
            } else if (copy.is(FantasyEarth.CONSTRUCT_CORE.get())) {
                copy.set(FantasyEarth.CONSTRUCT_CORE_COMPONENT.get(), ConstructCoreComponent.FULL);
            } else if (copy.is(FantasyEarth.INSCRIBED_RITUAL_CORE.get())) {
                copy.set(FantasyEarth.RITUAL_CORE_COMPONENT.get(), RitualCoreComponent.DEFAULT);
            } else if (copy.getItem() instanceof RuneStoneItem runeItem) {
                String cappedId = FantasyLoreIntegration.capMachineGradeId(this, copy.getItem(), "fine");
                copy.set(FantasyEarth.RUNE_ITEM_COMPONENT.get(), new RuneItemComponent(runeItem.runeKind(), 1, cappedId));
            }
            stamped.add(copy);
        }
        return stamped;
    }

    private ServerPlayer findOnlineOwner(Level level) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        Optional<UUID> ownerId = FantasyLoreIntegration.machineOwner(this);
        if (ownerId.isEmpty()) {
            return null;
        }
        return serverLevel.getServer().getPlayerList().getPlayer(ownerId.get());
    }

    public MagicMachineBlock.Kind kind() {
        if (getBlockState().getBlock() instanceof MagicMachineBlock block) {
            return block.kind();
        }
        return MagicMachineBlock.Kind.ALCHEMY_TABLE;
    }

    public ContainerData data() {
        return data;
    }

    public void setRedstoneMode(RedstoneMode mode) {
        if (redstoneMode != mode) {
            redstoneMode = mode;
            setChanged();
        }
    }

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot >= SLOT_PRIMARY && slot <= SLOT_REAGENT
                && MagicMachineBlock.acceptsInput(kind(), slot, stack);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable(kind().displayNameKey());
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new MagicMachineMenu(containerId, inventory, this, data);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, this.items);
        if (input.getIntOr("InventoryVersion", 0) < INVENTORY_VERSION) {
            ItemStack oldOutput0 = this.items.get(1);
            ItemStack oldOutput1 = this.items.get(2);
            ItemStack oldOutput2 = this.items.get(3);
            this.items.set(SLOT_REAGENT, ItemStack.EMPTY);
            this.items.set(SLOT_OUTPUT_START, oldOutput0);
            this.items.set(SLOT_OUTPUT_START + 1, oldOutput1);
            this.items.set(SLOT_OUTPUT_START + 2, oldOutput2);
        }
        this.progress = input.getIntOr("Progress", 0);
        this.redstoneMode = RedstoneMode.byId(input.getIntOr("RedstoneMode", 0));
        this.energyStored = input.getIntOr("EnergyStored", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items);
        output.putInt("Progress", progress);
        output.putInt("RedstoneMode", redstoneMode.id);
        output.putInt("EnergyStored", energyStored);
        output.putInt("InventoryVersion", INVENTORY_VERSION);
    }

    private boolean canFitOutputs(List<ItemStack> outputs) {
        NonNullList<ItemStack> simulated = NonNullList.withSize(OUTPUT_SLOT_COUNT, ItemStack.EMPTY);
        for (int i = 0; i < OUTPUT_SLOT_COUNT; i++) {
            simulated.set(i, this.items.get(SLOT_OUTPUT_START + i).copy());
        }
        for (ItemStack output : outputs) {
            if (!fitInto(simulated, output.copy(), 0, simulated.size())) {
                return false;
            }
        }
        return true;
    }

    private void insertOutputs(List<ItemStack> outputs) {
        for (ItemStack output : outputs) {
            fitInto(this.items, output.copy(), SLOT_OUTPUT_START, SLOT_COUNT);
        }
    }

    private static boolean fitInto(NonNullList<ItemStack> stacks, ItemStack output, int start, int end) {
        for (int i = start; i < end && !output.isEmpty(); i++) {
            ItemStack existing = stacks.get(i);
            if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, output)) {
                int move = Math.min(output.getCount(), existing.getMaxStackSize() - existing.getCount());
                if (move > 0) {
                    existing.grow(move);
                    output.shrink(move);
                }
            }
        }
        for (int i = start; i < end && !output.isEmpty(); i++) {
            if (stacks.get(i).isEmpty()) {
                int move = Math.min(output.getCount(), output.getMaxStackSize());
                stacks.set(i, output.copyWithCount(move));
                output.shrink(move);
            }
        }
        return output.isEmpty();
    }

    private void finishTick(Level level, BlockPos pos, BlockState state, boolean changed) {
        BlockState nextState = state;
        if (state.hasProperty(MagicMachineBlock.ACTIVE) && state.getValue(MagicMachineBlock.ACTIVE) != active) {
            nextState = nextState.setValue(MagicMachineBlock.ACTIVE, active);
        }
        boolean formed = structureTier > 0;
        if (state.hasProperty(MagicMachineBlock.FORMED) && state.getValue(MagicMachineBlock.FORMED) != formed) {
            nextState = nextState.setValue(MagicMachineBlock.FORMED, formed);
        }
        if (nextState != state) {
            level.setBlock(pos, nextState, Block.UPDATE_CLIENTS);
            changed = true;
        }
        if (changed) {
            setChanged();
        }
    }

    private int machineProcessTime() {
        int base = MagicMachineBlock.findRecipe(kind(), items.get(SLOT_PRIMARY), items.get(SLOT_REAGENT))
                .map(MagicMachineBlock.Recipe::processTicks)
                .orElse(100);
        return structureTier > 0 ? Math.max(40, base * 3 / 4) : base;
    }

    private int effectiveMinField(MagicMachineBlock.Recipe recipe) {
        return effectiveMinField(kind(), recipe.minField(), structureTier);
    }

    public static int effectiveMinField(MagicMachineBlock.Kind kind, int base, int structureTier) {
        if (kind == MagicMachineBlock.Kind.RITUAL_PEDESTAL && structureTier > 0) {
            return Math.max(1, base - 12);
        }
        return base;
    }

    public enum RedstoneMode {
        ALWAYS(0, "screen.earth_magic.redstone.always", "screen.earth_magic.redstone.always.desc"),
        REQUIRE_SIGNAL(1, "screen.earth_magic.redstone.require_signal", "screen.earth_magic.redstone.require_signal.desc"),
        REQUIRE_NO_SIGNAL(2, "screen.earth_magic.redstone.require_no_signal", "screen.earth_magic.redstone.require_no_signal.desc");

        final int id;
        private final String labelKey;
        private final String descriptionKey;

        RedstoneMode(int id, String labelKey, String descriptionKey) {
            this.id = id;
            this.labelKey = labelKey;
            this.descriptionKey = descriptionKey;
        }

        public static RedstoneMode byId(int id) {
            for (RedstoneMode mode : values()) {
                if (mode.id == id) {
                    return mode;
                }
            }
            return ALWAYS;
        }

        public boolean allows(boolean powered) {
            return switch (this) {
                case ALWAYS -> true;
                case REQUIRE_SIGNAL -> powered;
                case REQUIRE_NO_SIGNAL -> !powered;
            };
        }

        public String labelKey() {
            return labelKey;
        }

        public String descriptionKey() {
            return descriptionKey;
        }
    }

    public enum ProcessState {
        MISSING_INPUT(0),
        INVALID_COMBINATION(1),
        FIELD_LOW(2),
        OUTPUT_FULL(3),
        REDSTONE_PAUSED(4),
        RUNNING(5),
        TOO_COLD(6),
        AETHER_LOW(7),
        LORE_LOCKED(8);

        private final int id;

        ProcessState(int id) {
            this.id = id;
        }

        public static ProcessState byId(int id) {
            for (ProcessState state : values()) {
                if (state.id == id) {
                    return state;
                }
            }
            return MISSING_INPUT;
        }
    }

    private void consumeInput(int slot, int count) {
        ItemStack stack = items.get(slot);
        stack.shrink(count);
        if (stack.isEmpty()) {
            items.set(slot, ItemStack.EMPTY);
        }
    }

    private void emitWorkingEffects(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel) || level.getGameTime() % 10L != 0L) {
            return;
        }
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 1.03D;
        double z = pos.getZ() + 0.5D;
        switch (kind()) {
            case ALCHEMY_TABLE -> ArcaneVfx.moteBurst(serverLevel, x, y, z, 1, 0.22D);
            case RUNE_CARVING_TABLE -> ArcaneVfx.sparkBurst(serverLevel, x, y, z, 1, 0.20D);
            case RITUAL_PEDESTAL -> {
                ArcaneVfx.moteBurst(serverLevel, x, y, z, 2, 0.24D);
                ArcaneVfx.runeRingAround(serverLevel, new net.minecraft.world.phys.Vec3(x, pos.getY() + 0.2D, z),
                        0.85D, 1, 0.0D);
            }
        }
    }

    private void emitCompletionEffects(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        switch (kind()) {
            case ALCHEMY_TABLE -> {
                ArcaneVfx.moteBurst(serverLevel, pos.getX() + 0.5D, pos.getY() + 1.08D, pos.getZ() + 0.5D, 12, 0.34D);
                serverLevel.sendParticles(ParticleTypes.WITCH, pos.getX() + 0.5D, pos.getY() + 1.08D, pos.getZ() + 0.5D,
                        3, 0.24D, 0.14D, 0.24D, 0.01D);
                serverLevel.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.7F, 1.15F);
            }
            case RUNE_CARVING_TABLE -> {
                ArcaneVfx.sparkBurst(serverLevel, pos.getX() + 0.5D, pos.getY() + 1.08D, pos.getZ() + 0.5D, 18, 0.38D);
                ArcaneVfx.runeRingAround(serverLevel, new net.minecraft.world.phys.Vec3(
                        pos.getX() + 0.5D, pos.getY() + 0.1D, pos.getZ() + 0.5D), 0.78D, 6, 0.0D);
                serverLevel.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 0.75F, 1.35F);
            }
            case RITUAL_PEDESTAL -> {
                ArcaneVfx.moteBurst(serverLevel, pos.getX() + 0.5D, pos.getY() + 1.15D, pos.getZ() + 0.5D, 16, 0.55D);
                ArcaneVfx.runeRing(serverLevel, new net.minecraft.world.phys.Vec3(
                        pos.getX() + 0.5D, pos.getY() + 0.15D, pos.getZ() + 0.5D), 1.15D, 10);
                ArcaneVfx.sparkBurst(serverLevel, pos.getX() + 0.5D, pos.getY() + 1.15D, pos.getZ() + 0.5D, 8, 0.4D);
                serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.9F, 0.8F);
            }
        }
    }
}
