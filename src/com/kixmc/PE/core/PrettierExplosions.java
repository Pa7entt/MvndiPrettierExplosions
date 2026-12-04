package com.kixmc.PE.core;

import com.kixmc.PE.commands.registry.CommandRegistry;
import com.kixmc.PE.config.ConfigFileManager;
import com.kixmc.PE.config.ConfigListType;
import com.kixmc.PE.config.ConfigVarLoader;
import com.kixmc.PE.listeners.registry.ListenerRegistry;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandExecutor;
import org.bukkit.entity.FallingBlock;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class PrettierExplosions extends JavaPlugin implements Listener, CommandExecutor {

    private static PrettierExplosions main;

    public static PrettierExplosions get() {
        return main;
    }

    // Thread-safe state for Folia regionized execution
    public final Map<UUID, FallingBlock> flyingBlocks = new ConcurrentHashMap<>();
    public final AtomicInteger activeBlocksCount = new AtomicInteger(0);

    // Config vars
    public volatile boolean executeOnTnt = false;
    public volatile boolean executeOnBeds = false;
    public volatile boolean executeOnCreepers = false;
    public volatile boolean executeOnOther = false;
    public volatile boolean executeOnWindCharge = false;
    public volatile boolean extraVisuals = true;
    public volatile boolean realisticTrajectories = true;
    public volatile int visualCap = 150;
    public volatile ConfigListType listType = ConfigListType.WHITELIST;
    public final Set<String> worldList = ConcurrentHashMap.newKeySet();

    @Override
    public void onEnable() {
        main = this;
        ListenerRegistry.register();
        CommandRegistry.register();
        ConfigFileManager.setup();
        ConfigVarLoader.update();
        beginContinuity();
    }

    @Override
    public void onDisable() {
        Bukkit.getGlobalRegionScheduler().cancelTasks(this);
        for (FallingBlock fb : flyingBlocks.values()) {
            try {
                if (fb.isValid()) {
                    fb.remove();
                }
            } catch (Throwable ignored) {
            }
        }
        flyingBlocks.clear();
        activeBlocksCount.set(0);
    }

    // Resets activeBlocksCount every 30 seconds to prevent drift across regions
    public void beginContinuity() {
        Bukkit.getGlobalRegionScheduler().runAtFixedRate(this, task -> activeBlocksCount.set(0), 1L, 600L);
    }
}