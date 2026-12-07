package com.xxsx.earth.magic;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RunicWatcherLoopTest {

    @Test
    void runicShellCounterplayMathWorks() {
        var mundane = RunicWatcherLoop.evaluateWatcherDamage(10.0F, false, false);
        assertTrue(mundane.reducedByShell());
        assertFalse(mundane.shellShattered());
        assertEquals(4.5F, mundane.finalDamage(), 0.01F);

        var breaker = RunicWatcherLoop.evaluateWatcherDamage(10.0F, false, true);
        assertTrue(breaker.shellShattered());
        assertFalse(breaker.reducedByShell());
        assertEquals(12.5F, breaker.finalDamage(), 0.01F);

        var vuln = RunicWatcherLoop.evaluateWatcherDamage(10.0F, true, false);
        assertFalse(vuln.reducedByShell());
        assertEquals(15.0F, vuln.finalDamage(), 0.01F);
    }

    @Test
    void aegisRescueRequiresFatalBlowManaAndOffCooldown() {
        assertTrue(RunicWatcherLoop.canTriggerAegisRescue(6.0F, 10.0F, 45.0D, 1000L, 500L));
        assertFalse(RunicWatcherLoop.canTriggerAegisRescue(12.0F, 6.0F, 45.0D, 1000L, 500L));
        assertFalse(RunicWatcherLoop.canTriggerAegisRescue(6.0F, 10.0F, 20.0D, 1000L, 500L));
        assertFalse(RunicWatcherLoop.canTriggerAegisRescue(6.0F, 10.0F, 50.0D, 400L, 500L));
    }

    @Test
    void runicWatcherDropsCoreAndHighTierRelicsUseDedicatedFacilities() throws Exception {
        Path res = Path.of("src/main/resources");
        String loot = Files.readString(res.resolve("data/earth_magic/loot_table/entities/runic_watcher.json"));
        assertTrue(loot.contains("earth_magic:runic_watcher_core"));

        // Stage 9: Wooden 3x3 crafting table shortcuts removed; moved into Rune Carving Table & Ritual Pedestal
        assertFalse(Files.exists(res.resolve("data/earth_magic/recipe/arcane_aegis_talisman.json")));
        assertFalse(Files.exists(res.resolve("data/earth_magic/recipe/leyline_focus_crystal.json")));
        assertFalse(Files.exists(res.resolve("data/earth_magic/recipe/arcane_focus.json")));
        assertFalse(Files.exists(res.resolve("data/earth_magic/recipe/spell_scroll.json")));
        assertFalse(Files.exists(res.resolve("data/earth_magic/recipe/arcane_dust.json")));

        // Zero survival softlock: starter tables use amethyst_shard
        String alchemy = Files.readString(res.resolve("data/earth_magic/recipe/alchemy_table.json"));
        assertTrue(alchemy.contains("minecraft:amethyst_shard"));
        String carving = Files.readString(res.resolve("data/earth_magic/recipe/rune_carving_table.json"));
        assertTrue(carving.contains("minecraft:amethyst_shard"));

        String machineSrc = Files.readString(Path.of("src/main/java/com/xxsx/earth/magic/MagicMachineBlock.java"));
        assertTrue(machineSrc.contains("arcane_aegis_consecration"));
        assertTrue(machineSrc.contains("leyline_focus_attunement"));
        assertTrue(machineSrc.contains("arcane_focus_carving"));
        assertTrue(machineSrc.contains("spell_scroll_inscription"));
    }
}
