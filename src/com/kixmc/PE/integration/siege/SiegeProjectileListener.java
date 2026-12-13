package com.kixmc.PE.integration.siege;

import com.kixmc.PE.core.PrettierExplosions;
import com.kixmc.PE.core.Visuals;
import com.kixmc.PE.core.Visuals.BlockSnapshot;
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

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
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

    private record PendingSnapshot(Location sourcePoint, List<BlockSnapshot> blocks, long createdNanos) {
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

        List<BlockSnapshot> snapshots = new ArrayList<>(Math.min(offsets.size(), plugin.siegeMaxAffectedBlocks));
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
            snapshots.add(new BlockSnapshot(candidate.getLocation(), data));
        }

        if (!snapshots.isEmpty()) {
            Location sourcePoint = hitBlock.getLocation().add(0.5, 0.5, 0.5);
            pendingSnapshots.put(arrow.getUniqueId(), new PendingSnapshot(sourcePoint, snapshots, System.nanoTime()));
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

            List<BlockSnapshot> candidates = snapshot.blocks();
            List<BlockSnapshot> brokenBlocks = new ArrayList<>(Math.min(candidates.size(), plugin.siegeMaxDebrisPerExplosion));
            for (BlockSnapshot entry : candidates) {
                Location loc = entry.location();
                if (!Bukkit.isOwnedByCurrentRegion(loc)) {
                    continue;
                }
                if (loc.getBlock().getType().isAir()) {
                    brokenBlocks.add(entry);
                }
            }

            if (!brokenBlocks.isEmpty()) {
                Visuals.createSiegeExplosion(
                        snapshot.sourcePoint(),
                        brokenBlocks,
                        plugin.siegeVelocityMultiplier,
                        plugin.siegeMaxDebrisPerExplosion,
                        plugin.siegeBlocksPerTick
                );
            }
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
