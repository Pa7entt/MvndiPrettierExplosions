package com.kixmc.PE.config;

import com.kixmc.PE.core.PrettierExplosions;

import java.util.List;

public class ConfigVarLoader {

    public static void update() {
        PrettierExplosions plugin = PrettierExplosions.get();
        plugin.executeOnTnt = plugin.getConfig().getBoolean("prettify.tnt-explosions");
        plugin.executeOnBeds = plugin.getConfig().getBoolean("prettify.bed-explosions");
        plugin.executeOnCreepers = plugin.getConfig().getBoolean("prettify.creeper-explosions");
        plugin.executeOnOther = plugin.getConfig().getBoolean("prettify.other-explosions");
        plugin.executeOnWindCharge = plugin.getConfig().getBoolean("prettify.windcharge-explosions");
        plugin.extraVisuals = plugin.getConfig().getBoolean("extra-visuals");
        plugin.realisticTrajectories = plugin.getConfig().getBoolean("realistic-trajectories");
        plugin.visualCap = plugin.getConfig().getInt("visual-cap-in-blocks");

        String rawListType = plugin.getConfig().getString("list-type", "NONE");
        try {
            plugin.listType = ConfigListType.valueOf(rawListType.toUpperCase());
        } catch (IllegalArgumentException ignored) {
            plugin.listType = ConfigListType.NONE;
        }

        List<String> worlds = plugin.getConfig().getStringList("world-list");
        plugin.worldList.clear();
        plugin.worldList.addAll(worlds);
        if (plugin.worldList.isEmpty()) {
            plugin.listType = ConfigListType.NONE;
        }
    }
}