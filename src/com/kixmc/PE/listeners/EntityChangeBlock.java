package com.kixmc.PE.listeners;

import com.kixmc.PE.config.RubblePolicy;
import com.kixmc.PE.core.PrettierExplosions;
import com.kixmc.PE.core.Visuals;
import org.bukkit.entity.FallingBlock;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityChangeBlockEvent;

import java.util.concurrent.ThreadLocalRandom;

public class EntityChangeBlock implements Listener {

    // HIGHEST (without ignoreCancelled) lets claiming/protection plugins cancel landing in protected plots first.
    @EventHandler(priority = EventPriority.HIGHEST)
    public void handleFlyingBlocksOnLand(EntityChangeBlockEvent e) {
        if (!(e.getEntity() instanceof FallingBlock fb)) {
            return;
        }
        PrettierExplosions plugin = PrettierExplosions.get();
        if (plugin.flyingBlocks.remove(fb.getUniqueId()) == null) {
            return;
        }
        plugin.activeBlocksCount.updateAndGet(v -> Math.max(0, v - 1));

        if (e.isCancelled()) {
            if (fb.isValid()) {
                fb.remove();
            }
            return;
        }

        boolean keepAsBlock = RubblePolicy.shouldRemainAsBlock(
                plugin.remainAsBlocksPercentage,
                ThreadLocalRandom.current().nextDouble()
        );
        if (keepAsBlock) {
            if (plugin.extraVisuals) {
                Visuals.createBlockLandEffect(fb);
            }
            return;
        }

        e.setCancelled(true);
        if (plugin.extraVisuals) {
            Visuals.createBlockLandEffect(fb);
        }
        if (fb.isValid()) {
            fb.remove();
        }
    }
}
