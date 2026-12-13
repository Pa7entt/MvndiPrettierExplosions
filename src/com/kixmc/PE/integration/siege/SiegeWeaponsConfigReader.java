package com.kixmc.PE.integration.siege;

import com.kixmc.PE.core.PrettierExplosions;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.Plugin;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reads MvndiSiege's configuration at impact time so /mvndisiege reload takes effect immediately.
 * Missing or invalid keys fall back to safe defaults with a single warning per key.
 */
public final class SiegeWeaponsConfigReader {

    public static final String MVNDI_SIEGE_PLUGIN_NAME = "MvndiSiege";
    private static final double DEFAULT_SHIP_MULTIPLIER = 4.0;

    private final Set<String> warnedKeys = ConcurrentHashMap.newKeySet();

    public record SiegeWeaponSettings(
            boolean explosionsDisabled,
            int radius,
            int penetration,
            double shipMultiplier
    ) {
    }

    public void resetWarnings() {
        warnedKeys.clear();
    }

    public SiegeWeaponSettings readSettings(PrettierExplosions plugin, SiegeProjectileType type) {
        Plugin siegePlugin = Bukkit.getPluginManager().getPlugin(MVNDI_SIEGE_PLUGIN_NAME);
        if (siegePlugin == null || !siegePlugin.isEnabled()) {
            return new SiegeWeaponSettings(
                    false,
                    type.getDefaultRadius(),
                    type.getDefaultPenetration(),
                    DEFAULT_SHIP_MULTIPLIER
            );
        }

        FileConfiguration cfg = siegePlugin.getConfig();
        boolean disabled = readBoolean(plugin, cfg, "disable_explosions", false);
        String prefix = type.getTag();
        int radius = readNonNegativeInt(plugin, cfg, prefix + ".radius", type.getDefaultRadius());
        int penetration = readPositiveInt(plugin, cfg, prefix + ".penetration", type.getDefaultPenetration());
        double shipMultiplier = readPositiveDouble(
                plugin,
                cfg,
                "ship_weapons_destruction_multiplier",
                DEFAULT_SHIP_MULTIPLIER
        );

        return new SiegeWeaponSettings(disabled, radius, penetration, shipMultiplier);
    }

    private boolean readBoolean(PrettierExplosions plugin, FileConfiguration cfg, String path, boolean fallback) {
        if (!cfg.isBoolean(path)) {
            warnOnce(plugin, path, "MvndiSiege config key '" + path + "' is missing or not a boolean; defaulting to " + fallback + ".");
            return fallback;
        }
        return cfg.getBoolean(path, fallback);
    }

    private int readNonNegativeInt(PrettierExplosions plugin, FileConfiguration cfg, String path, int fallback) {
        if (!cfg.isInt(path) && !cfg.isLong(path)) {
            warnOnce(plugin, path, "MvndiSiege config key '" + path + "' is missing or not an integer; defaulting to " + fallback + ".");
            return fallback;
        }
        int val = cfg.getInt(path, fallback);
        if (val < 0) {
            warnOnce(plugin, path, "MvndiSiege config key '" + path + "' is negative (" + val + "); defaulting to " + fallback + ".");
            return fallback;
        }
        return val;
    }

    private int readPositiveInt(PrettierExplosions plugin, FileConfiguration cfg, String path, int fallback) {
        if (!cfg.isInt(path) && !cfg.isLong(path)) {
            warnOnce(plugin, path, "MvndiSiege config key '" + path + "' is missing or not an integer; defaulting to " + fallback + ".");
            return fallback;
        }
        int val = cfg.getInt(path, fallback);
        if (val <= 0) {
            warnOnce(plugin, path, "MvndiSiege config key '" + path + "' must be positive (" + val + "); defaulting to " + fallback + ".");
            return fallback;
        }
        return val;
    }

    private double readPositiveDouble(PrettierExplosions plugin, FileConfiguration cfg, String path, double fallback) {
        if (!cfg.isDouble(path) && !cfg.isInt(path) && !cfg.isLong(path)) {
            warnOnce(plugin, path, "MvndiSiege config key '" + path + "' is missing or not numeric; defaulting to " + fallback + ".");
            return fallback;
        }
        double val = cfg.getDouble(path, fallback);
        if (!Double.isFinite(val) || val <= 0.0) {
            warnOnce(plugin, path, "MvndiSiege config key '" + path + "' must be > 0 (" + val + "); defaulting to " + fallback + ".");
            return fallback;
        }
        return val;
    }

    private void warnOnce(PrettierExplosions plugin, String key, String message) {
        if (warnedKeys.add(key)) {
            plugin.getLogger().warning(message);
        }
    }
}
