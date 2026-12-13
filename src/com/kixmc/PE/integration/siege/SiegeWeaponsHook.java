package com.kixmc.PE.integration.siege;

import com.kixmc.PE.core.PrettierExplosions;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.PluginEnableEvent;

/**
 * Manages the optional MvndiSiege integration lifecycle cleanly without any compile-time dependency on MvndiSiege.
 */
public final class SiegeWeaponsHook implements Listener {

    private static final long SNAPSHOT_SWEEP_PERIOD_TICKS = 100L;

    private final PrettierExplosions plugin;
    private final SiegeWeaponsConfigReader configReader = new SiegeWeaponsConfigReader();
    private SiegeProjectileListener projectileListener;
    private ScheduledTask sweepTask;

    public SiegeWeaponsHook(PrettierExplosions plugin) {
        this.plugin = plugin;
    }

    public void register() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        if (Bukkit.getPluginManager().isPluginEnabled(SiegeWeaponsConfigReader.MVNDI_SIEGE_PLUGIN_NAME)) {
            activate();
        }
    }

    public void shutdown() {
        deactivate();
        HandlerList.unregisterAll(this);
    }

    public void onReload() {
        configReader.resetWarnings();
        if (Bukkit.getPluginManager().isPluginEnabled(SiegeWeaponsConfigReader.MVNDI_SIEGE_PLUGIN_NAME)) {
            activate();
        } else {
            deactivate();
        }
    }

    @EventHandler
    public void onPluginEnable(PluginEnableEvent event) {
        if (SiegeWeaponsConfigReader.MVNDI_SIEGE_PLUGIN_NAME.equals(event.getPlugin().getName())) {
            configReader.resetWarnings();
            activate();
        }
    }

    @EventHandler
    public void onPluginDisable(PluginDisableEvent event) {
        if (SiegeWeaponsConfigReader.MVNDI_SIEGE_PLUGIN_NAME.equals(event.getPlugin().getName())) {
            deactivate();
        }
    }

    private synchronized void activate() {
        if (projectileListener != null) {
            return;
        }
        projectileListener = new SiegeProjectileListener(plugin, configReader);
        Bukkit.getPluginManager().registerEvents(projectileListener, plugin);
        sweepTask = Bukkit.getGlobalRegionScheduler().runAtFixedRate(
                plugin,
                task -> {
                    SiegeProjectileListener listener = projectileListener;
                    if (listener != null) {
                        listener.purgeExpiredSnapshots();
                    }
                },
                SNAPSHOT_SWEEP_PERIOD_TICKS,
                SNAPSHOT_SWEEP_PERIOD_TICKS
        );
        plugin.getLogger().info("MvndiSiege integration enabled.");
    }

    private synchronized void deactivate() {
        if (sweepTask != null) {
            sweepTask.cancel();
            sweepTask = null;
        }
        if (projectileListener != null) {
            HandlerList.unregisterAll(projectileListener);
            projectileListener.clearSnapshots();
            projectileListener = null;
        }
    }
}
