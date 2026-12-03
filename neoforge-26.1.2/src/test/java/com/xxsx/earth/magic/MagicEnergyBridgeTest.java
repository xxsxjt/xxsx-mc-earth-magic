package com.xxsx.earth.magic;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.energy.EnergyInteractionContext;
import com.xxsx.earth.core.energy.EnergyRegistry;
import com.xxsx.earth.core.energy.EnergyTransferResult;
import com.xxsx.earth.core.energy.SimpleEnergyStorage;
import com.xxsx.earth.magic.client.MagicMachineScreen;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MagicEnergyBridgeTest {
    @Test
    void registersArcaneAetherWithContextualPyromancyAndBlocksDirectElectricity() {
        MagicEnergyBridge.register();

        assertTrue(EarthCoreApi.energies().findType(MagicEnergyBridge.ARCANE_AETHER_ID).isPresent());
        assertTrue(EarthCoreApi.substances().find(MagicEnergyBridge.LIQUID_AETHER_SUBSTANCE_ID).isPresent());

        SimpleEnergyStorage aetherBattery = new SimpleEnergyStorage(MagicEnergyBridge.ARCANE_AETHER_ID, 1000, 1000, 1000, 300);
        SimpleEnergyStorage electricGrid = new SimpleEnergyStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, 1000, 1000, 1000, 0);
        SimpleEnergyStorage hearthHeat = new SimpleEnergyStorage(EnergyRegistry.THERMAL_HEAT_ID, 1000, 1000, 1000, 0);

        // No direct Aether -> Electricity shortcut
        assertFalse(EarthCoreApi.energyTransfer().transferDirect(aetherBattery, electricGrid, 100, false).allowed());

        // Arcane Brazier heats thermal storage via pyromancy context
        EnergyTransferResult heated = EarthCoreApi.energyTransfer().interactContextually(
                aetherBattery, hearthHeat, 100, EnergyInteractionContext.simple("arcane_brazier", 0.5D), false);
        assertTrue(heated.allowed());
        assertEquals(100, heated.sourceExtracted());
        assertEquals(110, heated.targetInserted());
    }

    @Test
    void registersItemDissolutionImmersionAndThirdPartyCompat() {
        MagicEnergyBridge.register();

        assertTrue(EarthCoreApi.itemSubstances().find("earth_magic:aether_crystal").orElseThrow().isWaterSoluble());
        assertTrue(EarthCoreApi.itemSubstances().find("earth_magic:crystallized_mana_salt").orElseThrow().isWaterSoluble());
        assertTrue(EarthCoreApi.itemSubstances().find("earth_magic:arcane_dust").orElseThrow().isWaterSoluble());
        assertEquals(
                "earth_magic:crystallized_mana_salt",
                EarthCoreApi.itemSubstances().precipitateItemFor(MagicEnergyBridge.LIQUID_AETHER_SUBSTANCE_ID).orElseThrow()
        );
        assertEquals(0.0D, MagicEnergyBridge.computeImmersionManaGain(10), 1e-6);
        assertTrue(MagicEnergyBridge.computeImmersionManaGain(50) > 1.0D);
        assertEquals(4.0D, MagicEnergyBridge.computeImmersionManaGain(500), 1e-6);

        assertTrue(EarthCoreApi.thirdPartyCompat().find(MagicEnergyBridge.COMPAT_IRONS_SPELLBOOKS_ID).isPresent());
        assertTrue(EarthCoreApi.thirdPartyCompat().find(MagicEnergyBridge.COMPAT_BOTANIA_ID).isPresent());
        assertTrue(EarthCoreApi.thirdPartyCompat().find(MagicEnergyBridge.COMPAT_OCCULTISM_ID).isPresent());
    }

    @Test
    void machineMenuAndScreenCarryCompileOnlyIpnPlayerSideOnly() {
        assertTrue(MagicMachineMenu.class.isAnnotationPresent(IPNPlayerSideOnly.class));
        assertTrue(MagicMachineScreen.class.isAnnotationPresent(IPNPlayerSideOnly.class));
    }

    @Test
    void allBlockTexturesStrictlyEnforce16x16PixelDensity() throws IOException {
        Path blockTexDir = Path.of("src/main/resources/assets/earth_magic/textures/block");
        assertTrue(Files.isDirectory(blockTexDir));
        List<Path> pngs;
        try (var stream = Files.walk(blockTexDir)) {
            pngs = stream.filter(p -> p.toString().endsWith(".png")).toList();
        }
        assertFalse(pngs.isEmpty());
        for (Path png : pngs) {
            byte[] header = Files.readAllBytes(png);
            assertTrue(header.length >= 24, "Truncated PNG: " + png);
            int width = ByteBuffer.wrap(header, 16, 4).getInt();
            int height = ByteBuffer.wrap(header, 20, 4).getInt();
            assertEquals(16, width, "Non-16px width in " + png.getFileName());
            assertEquals(16, height, "Non-16px height in " + png.getFileName());
        }
    }
}
