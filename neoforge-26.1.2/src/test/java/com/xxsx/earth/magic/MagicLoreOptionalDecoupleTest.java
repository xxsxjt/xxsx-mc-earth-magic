package com.xxsx.earth.magic;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Verifies Plan A (earth_lore optional decoupling) for earth_magic v0.11.6:
 * 1) neoforge.mods.toml declares earth_lore optional & earth_core required
 * 2) ONLY compat/MagicLoreCompat.java and compat/MagicLoreClientCompat.java import com.xxsx.earth.lore.*
 * 3) Safe standalone degradation when earth_lore is absent
 */
class MagicLoreOptionalDecoupleTest {

    @AfterEach
    void resetOverride() {
        FantasyLoreIntegration.setTestLoreLoadedOverride(null);
    }

    @Test
    void modsTomlDeclaresEarthLoreOptionalAndCoreRequired() throws IOException {
        String toml = Files.readString(Path.of("src/main/resources/META-INF/neoforge.mods.toml"), StandardCharsets.UTF_8);
        assertTrue(toml.contains("version=\"0.11.6\""));
        assertTrue(toml.contains("modId=\"earth_lore\"\ntype=\"optional\""));
        assertTrue(toml.contains("modId=\"earth_core\"\ntype=\"required\""));
    }

    @Test
    void onlyIsolatedCompatClassesImportEarthLore() throws IOException {
        Path srcRoot = Path.of("src/main/java/com/xxsx/earth/magic");
        List<String> importers;
        try (Stream<Path> s = Files.walk(srcRoot)) {
            importers = s.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> {
                        try {
                            String txt = Files.readString(p, StandardCharsets.UTF_8);
                            return txt.lines().anyMatch(l -> l.trim().startsWith("import com.xxsx.earth.lore."))
                                    || txt.contains("com.xxsx.earth.lore.api.");
                        } catch (IOException e) {
                            return false;
                        }
                    })
                    .map(p -> srcRoot.relativize(p).toString().replace('\\', '/'))
                    .sorted()
                    .toList();
        }
        assertEquals(List.of("compat/MagicLoreClientCompat.java", "compat/MagicLoreCompat.java"), importers,
                "All com.xxsx.earth.lore.* references must be isolated strictly in compat/");
    }

    @Test
    void gracefulDegradationWhenEarthLoreAbsent() {
        FantasyLoreIntegration.setTestLoreLoadedOverride(false);
        assertFalse(FantasyLoreIntegration.isLoreLoaded());
        assertTrue(FantasyLoreIntegration.knowsConstructs(null));
        assertTrue(FantasyLoreIntegration.knowsCustomSpells(null));
        assertTrue(FantasyLoreIntegration.checkMachineProductMissing(null, null).isEmpty());
        assertEquals("fine", FantasyLoreIntegration.capMachineGradeId(null, null, "fine"));
        assertTrue(FantasyLoreIntegration.machineOwner(null).isEmpty());
        assertTrue(FantasyLoreIntegration.teachingOffers(null, null).isEmpty());
        assertFalse(FantasyLoreIntegration.openLoreTreeScreen());
    }
}
