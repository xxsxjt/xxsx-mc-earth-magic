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
    void runicWatcherDropsCoreAndCoreHasDownstreamRecipes() throws Exception {
        Path res = Path.of("src/main/resources");
        String loot = Files.readString(res.resolve("data/earth_magic/loot_table/entities/runic_watcher.json"));
        assertTrue(loot.contains("earth_magic:runic_watcher_core"));
        String talisman = Files.readString(res.resolve("data/earth_magic/recipe/arcane_aegis_talisman.json"));
        assertTrue(talisman.contains("earth_magic:runic_watcher_core"));
        String crystal = Files.readString(res.resolve("data/earth_magic/recipe/leyline_focus_crystal.json"));
        assertTrue(crystal.contains("earth_magic:runic_watcher_core"));
    }
}
