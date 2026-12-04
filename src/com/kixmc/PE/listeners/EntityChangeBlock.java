package com.kixmc.PE.listeners;

import com.kixmc.PE.core.PrettierExplosions;
import com.kixmc.PE.core.Visuals;
import org.bukkit.entity.FallingBlock;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityChangeBlockEvent;

public class EntityChangeBlock implements Listener {

    @EventHandler(priority = EventPriority.LOWEST)
    public void deleteFlyingBlocksOnLand(EntityChangeBlockEvent e) {
        if (!(e.getEntity() instanceof FallingBlock fb)) {
            return;
        }
        PrettierExplosions plugin = PrettierExplosions.get();
        if (plugin.flyingBlocks.remove(fb.getUniqueId()) == null) {
            return;
        }
        e.setCancelled(true);
        plugin.activeBlocksCount.updateAndGet(v -> Math.max(0, v - 1));
        if (plugin.extraVisuals) {
            Visuals.createBlockLandEffect(fb);
        }
        if (fb.isValid()) {
            fb.remove();
        }
    }
}
