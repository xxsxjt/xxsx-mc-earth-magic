package com.xxsx.earth.magic;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.energy.EnergyInteractionContext;
import com.xxsx.earth.core.energy.EnergyRegistry;
import com.xxsx.earth.core.energy.EnergyTransferResult;
import com.xxsx.earth.core.energy.SimpleEnergyStorage;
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
}
