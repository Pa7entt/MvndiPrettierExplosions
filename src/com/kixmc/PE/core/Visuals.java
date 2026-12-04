package com.kixmc.PE.core;

import org.bukkit.Bukkit;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.FallingBlock;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.UUID;

public class Visuals {

    // The core visual
    public static void createRealisticExplosion(Location sourcePoint, List<Block> list) {
        PrettierExplosions plugin = PrettierExplosions.get();
        for (Block b : list) {
            if (plugin.activeBlocksCount.get() >= plugin.visualCap) {
                break;
            }
            if (!Bukkit.isOwnedByCurrentRegion(b)) {
                Location blockLoc = b.getLocation();
                BlockData blockData = b.getBlockData();
                Bukkit.getRegionScheduler().execute(plugin, blockLoc, () ->
                        spawnFlyingBlock(plugin, sourcePoint, blockLoc, blockData));
                continue;
            }
            spawnFlyingBlock(plugin, sourcePoint, b.getLocation(), b.getBlockData());
        }
    }

    private static void spawnFlyingBlock(
            PrettierExplosions plugin,
            Location sourcePoint,
            Location blockLoc,
            BlockData blockData
    ) {
        if (plugin.activeBlocksCount.get() >= plugin.visualCap) {
            return;
        }
        Material mat = blockData.getMaterial();
        if (mat == Material.AIR || mat == Material.CAVE_AIR || mat == Material.TNT || !mat.isSolid()) {
            return;
        }

        Location spawnLoc = blockLoc.clone().add(0.5, 0.5, 0.5);
        if (spawnLoc.getWorld() == null) {
            return;
        }

        FallingBlock fb = spawnLoc.getWorld().spawnFallingBlock(spawnLoc, blockData);
        fb.setDropItem(false);

        if (plugin.realisticTrajectories) {
            double distance = fb.getLocation().distance(sourcePoint);
            Vector velocity;
            if (distance < 0.05) {
                velocity = new Vector(
                        (Math.random() - 0.5) * 0.6,
                        0.8 + Math.random() * 0.4,
                        (Math.random() - 0.5) * 0.6
                );
            } else {
                velocity = fb.getLocation().clone().subtract(sourcePoint).toVector()
                        .normalize()
                        .divide(new Vector(distance, distance, distance))
                        .multiply(1.5);
                if (velocity.getY() < 0) {
                    velocity.multiply(new Vector(1, -1.5, 1));
                } else {
                    velocity.multiply(new Vector(1, 1.5, 1));
                }
                if (velocity.getY() > 2) {
                    velocity.setY(2);
                }
                velocity.add(Vector.getRandom().multiply(0.05));
            }
            fb.setVelocity(velocity);
        } else {
            fb.setVelocity(new Vector(
                    (float) -1 + (float) (Math.random() * 2.0),
                    0.5f,
                    (float) -0.3 + (float) (Math.random() * 0.6)
            ));
        }

        UUID fbId = fb.getUniqueId();
        plugin.flyingBlocks.put(fbId, fb);
        plugin.activeBlocksCount.incrementAndGet();

        // Remove the entity after 30 seconds via its EntityScheduler so it follows region transfers
        fb.getScheduler().runDelayed(plugin, task -> {
            if (plugin.flyingBlocks.remove(fbId) != null) {
                if (fb.isValid()) {
                    fb.remove();
                }
                plugin.activeBlocksCount.updateAndGet(v -> Math.max(0, v - 1));
            }
        }, () -> {
            if (plugin.flyingBlocks.remove(fbId) != null) {
                plugin.activeBlocksCount.updateAndGet(v -> Math.max(0, v - 1));
            }
        }, 600L);
    }

    public static void createBlockLandEffect(FallingBlock fb) {
        fb.getWorld().playEffect(fb.getLocation(), Effect.STEP_SOUND, fb.getBlockData().getMaterial());
    }
}
