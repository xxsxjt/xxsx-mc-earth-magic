package com.xxsx.earth.magic.compat;

import com.xxsx.earth.lore.client.LoreTreeScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Isolated optional client-only Earth: Lore screen bridge for Earth: Magic (Plan A v0.11.6).
 * Loaded strictly via reflection when earth_lore is present.
 */
public final class MagicLoreClientCompat {

    private MagicLoreClientCompat() {
    }

    public static void openLoreTree(Identifier discipline) {
        Minecraft.getInstance().setScreen(new LoreTreeScreen(discipline));
    }
}
