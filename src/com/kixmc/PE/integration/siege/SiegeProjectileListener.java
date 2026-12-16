package com.kixmc.PE.integration.siege;

import com.kixmc.PE.core.PrettierExplosions;
import com.kixmc.PE.core.Visuals;
import com.kixmc.PE.core.Visuals.SiegeDebris;
import com.kixmc.PE.util.LogicUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Arrow;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * Hooks MvndiSiege projectile impacts using a pre/post ProjectileHitEvent snapshot diff.
 * MvndiSiege's ProjectileUtil breaks blocks directly at EventPriority.LOW without firing
 * EntityExplodeEvent or BlockExplodeEvent.
 */
public final class SiegeProjectileListener implements Listener {

    public static final NamespacedKey KEY_TAG = new NamespacedKey("mvndiequipment-projectile", "tag");
    public static final NamespacedKey KEY_EXPLODE = new NamespacedKey("mvndiequipment-projectile", "explode");
    public static final NamespacedKey KEY_SHIP_EXPLOSION = new NamespacedKey("mvndisiege", "ship_explosion");

    private static final long SNAPSHOT_TTL_NANOS = TimeUnit.SECONDS.toNanos(5);

    private record CapturedBlock(BlockOffset offset, Location location, BlockData blockData) {
    }

    private record PendingSnapshot(
            Block hitBlock,
            HitFace face,
            List<CapturedBlock> blocks,
            long createdNanos
    ) {
    }

    private final PrettierExplosions plugin;
    private final SiegeWeaponsConfigReader configReader;
    private final ConcurrentHashMap<UUID, PendingSnapshot> pendingSnapshots = new ConcurrentHashMap<>();

    public SiegeProjectileListener(PrettierExplosions plugin, SiegeWeaponsConfigReader configReader) {
        this.plugin = plugin;
        this.configReader = configReader;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onProjectileHitPre(ProjectileHitEvent event) {
        if (!plugin.siegeIntegrationEnabled) {
            return;
        }
        if (!(event.getEntity() instanceof Arrow arrow)) {
            return;
        }

        Block hitBlock = event.getHitBlock();
        BlockFace hitFace = event.getHitBlockFace();
        if (hitBlock == null || hitFace == null) {
            return;
        }
        if (!LogicUtil.shouldExecuteInWorld(hitBlock.getWorld().getName())) {
            return;
        }

        PersistentDataContainer pdc = arrow.getPersistentDataContainer();
        String rawTag = readString(pdc, KEY_TAG);
        Float explodePower = readFloat(pdc, KEY_EXPLODE);
        if (rawTag == null || explodePower == null) {
            return;
        }

        SiegeProjectileType projectileType = SiegeProjectileType.fromTag(rawTag);
        if (projectileType == null) {
            return;
        }

        HitFace face = HitFace.fromName(hitFace.name());
        if (face == null) {
            return;
        }

        SiegeWeaponsConfigReader.SiegeWeaponSettings settings = configReader.readSettings(plugin, projectileType);
        if (settings.explosionsDisabled()) {
            return;
        }

        boolean shipWeapon = Boolean.TRUE.equals(readBoolean(pdc, KEY_SHIP_EXPLOSION));
        SiegeExplosionSpec spec = new SiegeExplosionSpec(
                projectileType,
                settings.radius(),
                settings.penetration(),
                shipWeapon,
                settings.shipMultiplier(),
                plugin.siegeMaxAffectedBlocks
        );

        List<BlockOffset> offsets = SiegeExplosionGeometry.computeCandidateOffsets(face, spec);
        if (offsets.isEmpty()) {
            return;
        }

        List<CapturedBlock> snapshots = new ArrayList<>(Math.min(offsets.size(), plugin.siegeMaxAffectedBlocks));
        for (BlockOffset offset : offsets) {
            Block candidate = hitBlock.getRelative(offset.dx(), offset.dy(), offset.dz());
            if (!Bukkit.isOwnedByCurrentRegion(candidate)) {
                continue;
            }
            BlockData data = candidate.getBlockData();
            Material mat = data.getMaterial();
            if (mat == Material.AIR || mat == Material.CAVE_AIR || mat == Material.VOID_AIR || mat == Material.TNT || !mat.isSolid()) {
                continue;
            }
            snapshots.add(new CapturedBlock(offset, candidate.getLocation(), data));
        }

        if (!snapshots.isEmpty()) {
            pendingSnapshots.put(
                    arrow.getUniqueId(),
                    new PendingSnapshot(hitBlock, face, snapshots, System.nanoTime())
            );
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onProjectileHitPost(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Arrow arrow)) {
            return;
        }
        UUID arrowId = arrow.getUniqueId();
        PendingSnapshot snapshot = pendingSnapshots.get(arrowId);
        if (snapshot == null) {
            return;
        }

        try {
            if (event.isCancelled() || !plugin.siegeIntegrationEnabled) {
                return;
            }

            List<CapturedBlock> candidates = snapshot.blocks();
            List<CapturedBlock> brokenBlocks = new ArrayList<>(Math.min(candidates.size(), plugin.siegeMaxDebrisPerExplosion));
            HitFace face = snapshot.face();
            int maxBrokenDepth = 0;

            for (CapturedBlock entry : candidates) {
                Location loc = entry.location();
                if (!Bukkit.isOwnedByCurrentRegion(loc)) {
                    continue;
                }
                if (loc.getBlock().getType().isAir()) {
                    brokenBlocks.add(entry);
                    int depth = entry.offset().dx() * face.inwardX()
                            + entry.offset().dy() * face.inwardY()
                            + entry.offset().dz() * face.inwardZ();
                    if (depth > maxBrokenDepth) {
                        maxBrokenDepth = depth;
                    }
                }
            }

            if (brokenBlocks.isEmpty()) {
                return;
            }

            boolean breachedThrough = false;
            if (maxBrokenDepth >= 1) {
                Block behindExit = snapshot.hitBlock().getRelative(
                        (maxBrokenDepth + 1) * face.inwardX(),
                        (maxBrokenDepth + 1) * face.inwardY(),
                        (maxBrokenDepth + 1) * face.inwardZ()
                );
                if (Bukkit.isOwnedByCurrentRegion(behindExit) && !behindExit.getType().isSolid()) {
                    breachedThrough = true;
                }
            }

            ThreadLocalRandom random = ThreadLocalRandom.current();
            int limit = Math.min(brokenBlocks.size(), plugin.siegeMaxDebrisPerExplosion);
            List<SiegeDebris> debrisList = new ArrayList<>(limit);
            for (int i = 0; i < limit; i++) {
                CapturedBlock entry = brokenBlocks.get(i);
                SiegeDebrisMotion motion = SiegeDebrisPhysics.computeMotion(
                        face,
                        entry.offset(),
                        maxBrokenDepth,
                        breachedThrough,
                        plugin.siegeVelocityMultiplier,
                        random.nextDouble(),
                        random.nextDouble(),
                        random.nextDouble()
                );
                Location spawnLoc = entry.location().clone().add(
                        0.5 + motion.spawnShiftX(),
                        0.5 + motion.spawnShiftY(),
                        0.5 + motion.spawnShiftZ()
                );
                Vector velocity = new Vector(motion.velX(), motion.velY(), motion.velZ());
                debrisList.add(new SiegeDebris(spawnLoc, entry.blockData(), velocity));
            }

            Visuals.createSiegeExplosion(
                    debrisList,
                    plugin.siegeMaxDebrisPerExplosion,
                    plugin.siegeBlocksPerTick
            );
        } finally {
            pendingSnapshots.remove(arrowId);
        }
    }

    public void purgeExpiredSnapshots() {
        if (pendingSnapshots.isEmpty()) {
            return;
        }
        long now = System.nanoTime();
        pendingSnapshots.entrySet().removeIf(entry -> now - entry.getValue().createdNanos() > SNAPSHOT_TTL_NANOS);
    }

    public void clearSnapshots() {
        pendingSnapshots.clear();
    }

    private static String readString(PersistentDataContainer pdc, NamespacedKey key) {
        try {
            return pdc.get(key, PersistentDataType.STRING);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static Float readFloat(PersistentDataContainer pdc, NamespacedKey key) {
        try {
            return pdc.get(key, PersistentDataType.FLOAT);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static Boolean readBoolean(PersistentDataContainer pdc, NamespacedKey key) {
        try {
            return pdc.get(key, PersistentDataType.BOOLEAN);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
