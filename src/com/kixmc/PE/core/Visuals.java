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

    private static final double MAX_DEBRIS_SPEED = 4.0;
    private static final double MAX_SIEGE_VERTICAL_SPEED = 2.5;

    public record BlockSnapshot(Location location, BlockData blockData) {
    }

    public record SiegeDebris(Location spawnLocation, BlockData blockData, Vector velocity) {
    }

    // The core visual for vanilla EntityExplodeEvent / BlockExplodeEvent
    public static void createRealisticExplosion(Location sourcePoint, List<Block> list) {
        PrettierExplosions plugin = PrettierExplosions.get();
        for (Block b : list) {
            if (plugin.activeBlocksCount.get() >= plugin.visualCap) {
                break;
            }
            scheduleOrSpawnFlyingBlock(plugin, sourcePoint, b.getLocation(), b.getBlockData(), 1.0);
        }
    }

    /**
     * Spawns directional flying debris for MvndiSiege projectile impacts, spreading large batches
     * across ticks on Folia/Paper region schedulers while sharing the global activeBlocksCount cap.
     */
    public static void createSiegeExplosion(
            List<SiegeDebris> debrisList,
            int maxDebris,
            int blocksPerTick
    ) {
        if (debrisList == null || debrisList.isEmpty() || maxDebris <= 0) {
            return;
        }
        PrettierExplosions plugin = PrettierExplosions.get();
        if (plugin == null || !plugin.isEnabled()) {
            return;
        }

        int limit = Math.min(debrisList.size(), maxDebris);
        List<SiegeDebris> immutableDebris = List.copyOf(debrisList.subList(0, limit));

        if (blocksPerTick <= 0 || limit <= blocksPerTick) {
            for (int i = 0; i < limit; i++) {
                if (plugin.activeBlocksCount.get() >= plugin.visualCap) {
                    break;
                }
                SiegeDebris item = immutableDebris.get(i);
                scheduleOrSpawnSiegeDebris(plugin, item.spawnLocation(), item.blockData(), item.velocity());
            }
            return;
        }

        int firstBatchEnd = Math.min(blocksPerTick, limit);
        for (int i = 0; i < firstBatchEnd; i++) {
            if (plugin.activeBlocksCount.get() >= plugin.visualCap) {
                return;
            }
            SiegeDebris item = immutableDebris.get(i);
            scheduleOrSpawnSiegeDebris(plugin, item.spawnLocation(), item.blockData(), item.velocity());
        }

        for (int offset = firstBatchEnd, batchIndex = 1; offset < limit; offset += blocksPerTick, batchIndex++) {
            int start = offset;
            int end = Math.min(offset + blocksPerTick, limit);
            long delayTicks = batchIndex;
            Location batchAnchor = immutableDebris.get(start).spawnLocation();
            if (batchAnchor == null || batchAnchor.getWorld() == null) {
                continue;
            }
            Bukkit.getRegionScheduler().runDelayed(plugin, batchAnchor, task -> {
                if (!plugin.isEnabled()) {
                    return;
                }
                for (int i = start; i < end; i++) {
                    if (plugin.activeBlocksCount.get() >= plugin.visualCap) {
                        break;
                    }
                    SiegeDebris item = immutableDebris.get(i);
                    scheduleOrSpawnSiegeDebris(plugin, item.spawnLocation(), item.blockData(), item.velocity());
                }
            }, delayTicks);
        }
    }

    /**
     * Legacy radial overload kept for compatibility.
     */
    public static void createSiegeExplosion(
            Location sourcePoint,
            List<BlockSnapshot> brokenBlocks,
            double velocityMultiplier,
            int maxDebris,
            int blocksPerTick
    ) {
        if (sourcePoint == null || brokenBlocks == null || brokenBlocks.isEmpty() || maxDebris <= 0) {
            return;
        }
        PrettierExplosions plugin = PrettierExplosions.get();
        if (plugin == null || !plugin.isEnabled()) {
            return;
        }

        int limit = Math.min(brokenBlocks.size(), maxDebris);
        List<BlockSnapshot> immutableSnapshots = List.copyOf(brokenBlocks.subList(0, limit));
        Location anchorSource = sourcePoint.clone();

        if (blocksPerTick <= 0 || limit <= blocksPerTick) {
            for (int i = 0; i < limit; i++) {
                if (plugin.activeBlocksCount.get() >= plugin.visualCap) {
                    break;
                }
                BlockSnapshot snap = immutableSnapshots.get(i);
                scheduleOrSpawnFlyingBlock(plugin, anchorSource, snap.location(), snap.blockData(), velocityMultiplier);
            }
            return;
        }

        int firstBatchEnd = Math.min(blocksPerTick, limit);
        for (int i = 0; i < firstBatchEnd; i++) {
            if (plugin.activeBlocksCount.get() >= plugin.visualCap) {
                return;
            }
            BlockSnapshot snap = immutableSnapshots.get(i);
            scheduleOrSpawnFlyingBlock(plugin, anchorSource, snap.location(), snap.blockData(), velocityMultiplier);
        }

        for (int offset = firstBatchEnd, batchIndex = 1; offset < limit; offset += blocksPerTick, batchIndex++) {
            int start = offset;
            int end = Math.min(offset + blocksPerTick, limit);
            long delayTicks = batchIndex;
            Location batchAnchor = immutableSnapshots.get(start).location();
            if (batchAnchor.getWorld() == null) {
                continue;
            }
            Bukkit.getRegionScheduler().runDelayed(plugin, batchAnchor, task -> {
                if (!plugin.isEnabled()) {
                    return;
                }
                for (int i = start; i < end; i++) {
                    if (plugin.activeBlocksCount.get() >= plugin.visualCap) {
                        break;
                    }
                    BlockSnapshot snap = immutableSnapshots.get(i);
                    scheduleOrSpawnFlyingBlock(plugin, anchorSource, snap.location(), snap.blockData(), velocityMultiplier);
                }
            }, delayTicks);
        }
    }

    private static void scheduleOrSpawnSiegeDebris(
            PrettierExplosions plugin,
            Location spawnLoc,
            BlockData blockData,
            Vector velocity
    ) {
        if (spawnLoc == null || spawnLoc.getWorld() == null || blockData == null || velocity == null) {
            return;
        }
        if (!Bukkit.isOwnedByCurrentRegion(spawnLoc)) {
            Location clonedLoc = spawnLoc.clone();
            Vector clonedVel = velocity.clone();
            Bukkit.getRegionScheduler().execute(plugin, clonedLoc, () ->
                    spawnSiegeDebris(plugin, clonedLoc, blockData, clonedVel));
            return;
        }
        spawnSiegeDebris(plugin, spawnLoc, blockData, velocity);
    }

    private static void spawnSiegeDebris(
            PrettierExplosions plugin,
            Location spawnLoc,
            BlockData blockData,
            Vector velocity
    ) {
        if (plugin.activeBlocksCount.get() >= plugin.visualCap) {
            return;
        }
        Material mat = blockData.getMaterial();
        if (mat == Material.AIR || mat == Material.CAVE_AIR || mat == Material.VOID_AIR || mat == Material.TNT || !mat.isSolid()) {
            return;
        }
        if (spawnLoc.getWorld() == null) {
            return;
        }
        FallingBlock fb = spawnLoc.getWorld().spawnFallingBlock(spawnLoc, blockData);
        fb.setDropItem(false);
        fb.setVelocity(velocity);
        trackFallingBlock(plugin, fb);
    }

    private static void scheduleOrSpawnFlyingBlock(
            PrettierExplosions plugin,
            Location sourcePoint,
            Location blockLoc,
            BlockData blockData,
            double velocityMultiplier
    ) {
        if (blockLoc == null || blockLoc.getWorld() == null || blockData == null) {
            return;
        }
        if (!Bukkit.isOwnedByCurrentRegion(blockLoc)) {
            Bukkit.getRegionScheduler().execute(plugin, blockLoc, () ->
                    spawnFlyingBlock(plugin, sourcePoint, blockLoc, blockData, velocityMultiplier));
            return;
        }
        spawnFlyingBlock(plugin, sourcePoint, blockLoc, blockData, velocityMultiplier);
    }

    private static void spawnFlyingBlock(
            PrettierExplosions plugin,
            Location sourcePoint,
            Location blockLoc,
            BlockData blockData,
            double velocityMultiplier
    ) {
        if (plugin.activeBlocksCount.get() >= plugin.visualCap) {
            return;
        }

        Material mat = blockData.getMaterial();
        if (mat == Material.AIR || mat == Material.CAVE_AIR || mat == Material.VOID_AIR || mat == Material.TNT || !mat.isSolid()) {
            return;
        }

        Location spawnLoc = blockLoc.clone().add(0.5, 0.5, 0.5);
        if (spawnLoc.getWorld() == null) {
            return;
        }
        FallingBlock fb = spawnLoc.getWorld().spawnFallingBlock(spawnLoc, blockData);
        fb.setDropItem(false);

        Vector velocity;
        if (plugin.realisticTrajectories) {
            double distance = fb.getLocation().distance(sourcePoint);
            if (distance < 0.05) {
                velocity = new Vector(
                        (Math.random() - 0.5) * 0.6,
                        0.8 + Math.random() * 0.4,
                        (Math.random() - 0.5) * 0.6
                );
            } else {
                velocity = fb.getLocation().clone().subtract(sourcePoint).toVector()
                        .normalize()
                        .multiply(1.5 / distance);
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
        } else {
            velocity = new Vector(
                    (float) -1 + (float) (Math.random() * 2.0),
                    0.5f,
                    (float) -0.3 + (float) (Math.random() * 0.6)
            );
        }

        if (velocityMultiplier != 1.0) {
            double scale = Math.max(0.0, velocityMultiplier);
            velocity.multiply(scale);
            if (velocity.getY() > MAX_SIEGE_VERTICAL_SPEED) {
                velocity.setY(MAX_SIEGE_VERTICAL_SPEED);
            }
            double lenSq = velocity.lengthSquared();
            if (lenSq > MAX_DEBRIS_SPEED * MAX_DEBRIS_SPEED) {
                velocity.multiply(MAX_DEBRIS_SPEED / Math.sqrt(lenSq));
            }
        }

        fb.setVelocity(velocity);
        trackFallingBlock(plugin, fb);
    }

    private static void trackFallingBlock(PrettierExplosions plugin, FallingBlock fb) {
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
