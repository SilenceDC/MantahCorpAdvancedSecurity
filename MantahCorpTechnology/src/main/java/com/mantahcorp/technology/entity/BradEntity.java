package com.mantahcorp.technology.entity;

import com.mantahcorp.technology.util.JurassicRebornBridge;
import com.mantahcorp.technology.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleTypes;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

/** Standard quadrupedal BRAD security unit: low profile for park patrol routes and service tunnels. */
public class BradEntity extends PathfinderMob implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.brad.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.brad.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("animation.brad.run");
    private static final RawAnimation SCAN = RawAnimation.begin().thenPlay("animation.brad.scan");
    private static final RawAnimation TRANQ = RawAnimation.begin().thenPlay("animation.brad.tranquilize");
    private static final EntityDataAccessor<String> SYNC_ROUTE = SynchedEntityData.defineId(BradEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SYNC_ORDER = SynchedEntityData.defineId(BradEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SYNC_NAME = SynchedEntityData.defineId(BradEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> SYNC_BATTERY = SynchedEntityData.defineId(BradEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> SYNC_OWNER = SynchedEntityData.defineId(BradEntity.class, EntityDataSerializers.STRING);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private UUID ownerUuid;
    private UUID orderedTargetUuid;
    private BlockPos patrolAnchor;
    private final List<BlockPos> patrolWaypoints = new ArrayList<>();
    private int patrolWaypointIndex;
    private String patrolName = "Unnamed Patrol";
    private int patrolWaypointTicks;
    private BlockPos dockPosition;
    private BlockPos dockApproachPosition;
    private Vec3 lastDockProgressPosition;
    private int dockStallTicks;
    private int dockApproachAttempts;
    private Order order = Order.FOLLOW;
    private int batteryTicks = 24_000;
    private int sleepOrderTicks;
    private int lastOwnerNoticeTick;
    private UUID lastPatrolScanTarget;
    private Vec3 lastNavigationTarget;
    private int lastNavigationRefreshTick = -100;

    public enum Order { FOLLOW, PATROL, RETURN_TO_DOCK, HOLD, SLEEP_TARGET, SCAN_TARGET }

    public BradEntity(EntityType<? extends BradEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setCanPickUpLoot(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 26.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
                .add(Attributes.FOLLOW_RANGE, 52.0D)
                .add(Attributes.ARMOR, 8.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SYNC_ROUTE, "");
        builder.define(SYNC_ORDER, Order.FOLLOW.name());
        builder.define(SYNC_NAME, "Unnamed Patrol");
        builder.define(SYNC_BATTERY, 100);
        builder.define(SYNC_OWNER, "");
    }

    private void syncClientState() {
        StringBuilder encoded = new StringBuilder();
        for (BlockPos point : this.patrolWaypoints) {
            if (encoded.length() > 0) encoded.append("|");
            encoded.append(point.getX()).append(",").append(point.getY()).append(",").append(point.getZ());
        }
        this.entityData.set(SYNC_ROUTE, encoded.toString());
        this.entityData.set(SYNC_ORDER, this.order.name());
        this.entityData.set(SYNC_NAME, this.patrolName);
        this.entityData.set(SYNC_BATTERY, getBatteryPercent());
        this.entityData.set(SYNC_OWNER, this.ownerUuid == null ? "" : this.ownerUuid.toString());
    }

    @Override
    protected void registerGoals() {
        // Navigation is issued by the command state machine in tick(). No vanilla wandering goal
        // is installed, so a BRAD never abandons a tunnel patrol point for random stroll behaviour.
    }

    public void setOwner(Player player) {
        this.ownerUuid = player.getUUID();
        this.entityData.set(SYNC_OWNER, this.ownerUuid.toString());
        this.setCustomName(Component.literal("BRAD"));
        this.setCustomNameVisible(true);
    }

    public UUID getOwnerUuid() {
        if (!this.level().isClientSide()) return this.ownerUuid;
        String value = this.entityData.get(SYNC_OWNER);
        if (value.isEmpty()) return null;
        try { return UUID.fromString(value); } catch (IllegalArgumentException ignored) { return null; }
    }
    public String getPatrolName() { return this.level().isClientSide() ? this.entityData.get(SYNC_NAME) : this.patrolName; }
    public int getPatrolWaypointCount() { return getPatrolWaypoints().size(); }
    public int getPatrolWaypointIndex() { return this.patrolWaypointIndex; }
    public List<BlockPos> getPatrolWaypoints() {
        if (!this.level().isClientSide()) return List.copyOf(this.patrolWaypoints);
        String encoded = this.entityData.get(SYNC_ROUTE);
        if (encoded.isEmpty()) return List.of();
        List<BlockPos> points = new ArrayList<>();
        for (String entry : encoded.split("\\|")) {
            String[] xyz = entry.split(",");
            if (xyz.length == 3) {
                try { points.add(new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]))); }
                catch (NumberFormatException ignored) { }
            }
        }
        return List.copyOf(points);
    }
    public String getOrderName() { return this.level().isClientSide() ? this.entityData.get(SYNC_ORDER) : this.order.name(); }
    public void setPatrolName(String name, Player player) {
        if (!this.isOwnedBy(player)) return;
        this.patrolName = name == null || name.isBlank() ? "Unnamed Patrol" : name.substring(0, Math.min(32, name.length()));
        this.messageOwner(player, "BRAD: ROUTE NAMED \"" + this.patrolName + "\".");
    }
    public void removePatrolWaypoint(int index, Player player) {
        if (!this.isOwnedBy(player) || index < 0 || index >= this.patrolWaypoints.size()) return;
        this.patrolWaypoints.remove(index);
        if (this.patrolWaypoints.isEmpty()) this.patrolWaypointIndex = 0;
        else this.patrolWaypointIndex = Math.floorMod(this.patrolWaypointIndex, this.patrolWaypoints.size());
        this.getNavigation().stop();
        this.messageOwner(player, "BRAD: WAYPOINT " + (index + 1) + " REMOVED.");
    }
    public void movePatrolWaypoint(int from, int to, Player player) {
        if (!this.isOwnedBy(player) || from < 0 || from >= this.patrolWaypoints.size()
                || to < 0 || to >= this.patrolWaypoints.size()) return;
        BlockPos waypoint = this.patrolWaypoints.remove(from);
        this.patrolWaypoints.add(to, waypoint);
        this.patrolWaypointIndex = 0;
        this.getNavigation().stop();
        this.messageOwner(player, "BRAD: WAYPOINT ORDER UPDATED.");
    }

    public boolean isOwnedBy(Player player) {
        UUID owner = getOwnerUuid();
        return owner != null && owner.equals(player.getUUID());
    }

    public void commandFollow(Player player) {
        if (this.ownerUuid == null) setOwner(player);
        this.order = Order.FOLLOW;
        this.orderedTargetUuid = null;
        this.dockApproachPosition = null;
        this.dockStallTicks = 0;
        this.lastNavigationRefreshTick = -100;
        this.lastNavigationTarget = null;
        this.getNavigation().stop();
        this.messageOwner(player, "BRAD: FOLLOW MODE ENGAGED");
    }

    public void commandHold(Player player) {
        if (this.ownerUuid == null) setOwner(player);
        this.order = Order.HOLD;
        this.orderedTargetUuid = null;
        this.lastNavigationRefreshTick = -100;
        this.lastNavigationTarget = null;
        this.getNavigation().stop();
        this.messageOwner(player, "BRAD: POSITION HOLD. Awaiting further instructions.");
    }

    public void commandPatrol(Player player) {
        if (this.ownerUuid == null) setOwner(player);
        this.order = Order.PATROL;
        this.orderedTargetUuid = null;
        if (this.patrolWaypoints.isEmpty()) this.patrolAnchor = player.blockPosition();
        this.patrolWaypointIndex = 0;
        this.patrolWaypointTicks = 0;
        this.getNavigation().stop();
        this.messageOwner(player, this.patrolWaypoints.isEmpty()
                ? "BRAD: AREA PATROL ENGAGED. Use the MC Command Tablet on tunnel floor blocks to add route waypoints."
                : "BRAD: PATROL ROUTE ENGAGED. " + this.patrolWaypoints.size() + " waypoints loaded.");
    }

    public void commandReturnToDock(Player player) {
        if (!this.isOwnedBy(player)) return;
        if (this.dockPosition == null) {
            this.messageOwner(player, "BRAD: NO CHARGING DOCK REGISTERED. Place a BRAD dock and program it first.");
            return;
        }
        this.order = Order.RETURN_TO_DOCK;
        this.orderedTargetUuid = null;
        this.dockApproachPosition = null;
        this.dockStallTicks = 0;
        this.lastDockProgressPosition = this.position();
        this.lastNavigationRefreshTick = -100;
        this.lastNavigationTarget = null;
        this.getNavigation().stop();
        this.messageOwner(player, "BRAD: RETURNING TO REGISTERED CHARGING DOCK.");
    }

    public void assignDock(BlockPos dock, Player player) {
        if (this.ownerUuid == null) setOwner(player);
        this.dockPosition = dock.immutable();
        this.dockApproachPosition = null;
        this.dockStallTicks = 0;
        this.lastDockProgressPosition = this.position();
        this.lastNavigationRefreshTick = -100;
        this.lastNavigationTarget = null;
        this.order = Order.RETURN_TO_DOCK;
        this.getNavigation().stop();
        this.messageOwner(player, "BRAD: CHARGING DOCK REGISTERED.");
    }

    public void addPatrolWaypoint(BlockPos waypoint, Player player) {
        if (this.ownerUuid == null) setOwner(player);
        if (!this.isOwnedBy(player)) return;
        if (this.patrolWaypoints.size() >= 32) {
            this.messageOwner(player, "BRAD: ROUTE LIMIT REACHED (32 WAYPOINTS). Clear the route to replace it.");
            return;
        }
        this.patrolWaypoints.add(waypoint.immutable());
        this.patrolAnchor = waypoint.immutable();
        this.patrolWaypointIndex = 0;
        this.messageOwner(player, "BRAD: WAYPOINT " + this.patrolWaypoints.size() + "/32 STORED AT "
                + waypoint.getX() + ", " + waypoint.getY() + ", " + waypoint.getZ() + ".");
    }

    public void clearPatrolWaypoints(Player player) {
        if (!this.isOwnedBy(player)) return;
        this.patrolWaypoints.clear();
        this.patrolWaypointIndex = 0;
        this.patrolWaypointTicks = 0;
        this.patrolAnchor = this.blockPosition();
        this.getNavigation().stop();
        this.messageOwner(player, "BRAD: PATROL ROUTE CLEARED.");
    }

    public void commandScan(LivingEntity target, Player issuer) {
        if (!this.isOwnedBy(issuer) || !JurassicRebornBridge.isDinosaur(target)) return;
        this.orderedTargetUuid = target.getUUID();
        this.order = Order.SCAN_TARGET;
        this.lastNavigationTarget = null;
        this.lastNavigationRefreshTick = -100;
        this.getNavigation().stop();
        this.messageOwner(issuer, "BRAD: MEDICAL SCAN ORDER RECEIVED. Moving to the dinosaur.");
    }

    public void commandSleep(LivingEntity target, Player issuer) {
        if (!JurassicRebornBridge.isDinosaur(target)) {
            issuer.sendSystemMessage(Component.literal("BRAD: No compatible dinosaur target."));
            return;
        }
        if (!this.isOwnedBy(issuer)) return;
        this.orderedTargetUuid = target.getUUID();
        this.order = Order.SLEEP_TARGET;
        this.sleepOrderTicks = 0;
        this.lastNavigationTarget = null;
        this.lastNavigationRefreshTick = -100;
        this.getNavigation().stop();
        issuer.sendSystemMessage(Component.literal("BRAD: TRANQ GAS ORDER RECEIVED. Moving to firing position."));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() || !(this.level() instanceof ServerLevel serverLevel)) return;

        if (this.tickCount % 10 == 0) syncClientState();
        if (this.tickCount % 20 == 0 && this.order != Order.RETURN_TO_DOCK) {
            this.batteryTicks = Math.max(0, this.batteryTicks - 20);
        }

        if (this.batteryTicks <= 2_400 && this.dockPosition != null && this.order != Order.RETURN_TO_DOCK) {
            this.order = Order.RETURN_TO_DOCK;
            this.orderedTargetUuid = null;
            notifyOwner(serverLevel, "BRAD: LOW POWER. RETURNING TO CHARGING DOCK.");
        } else if (this.batteryTicks <= 0 && this.dockPosition == null && this.order != Order.HOLD) {
            this.order = Order.HOLD;
            this.getNavigation().stop();
            notifyOwner(serverLevel, "BRAD: POWER DEPLETED. Assign a charging dock to restore operation.");
        }

        switch (this.order) {
            case FOLLOW -> updateFollow(serverLevel);
            case PATROL -> updatePatrol();
            case RETURN_TO_DOCK -> updateDocking(serverLevel);
            case SLEEP_TARGET -> updateSleepOrder(serverLevel);
            case SCAN_TARGET -> updateScanOrder(serverLevel);
            case HOLD -> this.getNavigation().stop();
        }
    }

    private void updateFollow(ServerLevel serverLevel) {
        if (this.ownerUuid == null) return;
        Player owner = serverLevel.getPlayerByUUID(this.ownerUuid);
        if (owner == null || !owner.isAlive()) return;
        double distance = this.distanceToSqr(owner);
        if (distance > 7.0D) {
            // A failed path is also "done". Never restart A* every tick when a
            // wall, fence or narrow passage prevents a route to the owner.
            boolean targetMoved = this.lastNavigationTarget == null
                    || owner.position().distanceToSqr(this.lastNavigationTarget) > 6.25D;
            boolean retryDue = this.tickCount - this.lastNavigationRefreshTick >= 20;
            if (retryDue && (this.getNavigation().isDone() || targetMoved)) {
                this.getNavigation().moveTo(owner, 1.18D);
                this.lastNavigationTarget = owner.position();
                this.lastNavigationRefreshTick = this.tickCount;
            }
        } else if (distance < 3.2D) {
            this.getNavigation().stop();
            this.lastNavigationTarget = null;
        }
    }

    private void updatePatrol() {
        if (!this.patrolWaypoints.isEmpty()) {
            this.patrolWaypointIndex = Math.floorMod(this.patrolWaypointIndex, this.patrolWaypoints.size());
            BlockPos waypoint = this.patrolWaypoints.get(this.patrolWaypointIndex);
            Vec3 center = Vec3.atCenterOf(waypoint);
            double distance = this.position().distanceToSqr(center);
            this.patrolWaypointTicks++;

            if (distance < 2.8D || this.patrolWaypointTicks > 600) {
                this.patrolWaypointIndex = (this.patrolWaypointIndex + 1) % this.patrolWaypoints.size();
                this.patrolWaypointTicks = 0;
                this.getNavigation().stop();
                waypoint = this.patrolWaypoints.get(this.patrolWaypointIndex);
                center = Vec3.atCenterOf(waypoint);
                distance = this.position().distanceToSqr(center);
            }
            if ((this.getNavigation().isDone() || this.tickCount % 40 == 0)
                    && distance >= 2.8D
                    && this.tickCount - this.lastNavigationRefreshTick >= 40) {
                this.getNavigation().moveTo(center.x, center.y, center.z, 0.88D);
                this.lastNavigationTarget = center;
                this.lastNavigationRefreshTick = this.tickCount;
            }
        } else {
            if (this.patrolAnchor == null) this.patrolAnchor = this.blockPosition();
            if (this.getNavigation().isDone() && this.tickCount % 20 == 0
                    && this.tickCount - this.lastNavigationRefreshTick >= 40) {
                int dx = this.getRandom().nextInt(-8, 9);
                int dz = this.getRandom().nextInt(-8, 9);
                BlockPos candidate = this.patrolAnchor.offset(dx, 0, dz);
                this.getNavigation().moveTo(candidate.getX() + 0.5D, candidate.getY(), candidate.getZ() + 0.5D, 0.82D);
                this.lastNavigationTarget = new Vec3(candidate.getX() + 0.5D, candidate.getY(), candidate.getZ() + 0.5D);
                this.lastNavigationRefreshTick = this.tickCount;
            }
        }
        if (this.tickCount % 100 == 0) this.scanNearbyWhilePatrolling();
    }

    private void scanNearbyWhilePatrolling() {
        if (!(this.level() instanceof ServerLevel serverLevel)) return;
        LivingEntity nearest = serverLevel.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(9.0D),
                        entity -> JurassicRebornBridge.isDinosaur(entity))
                .stream().min((a, b) -> Double.compare(this.distanceToSqr(a), this.distanceToSqr(b))).orElse(null);
        if (nearest != null) {
            this.triggerAnim("action", "scan");
            serverLevel.sendParticles(ParticleTypes.END_ROD, nearest.getX(), nearest.getEyeY(), nearest.getZ(),
                    7, 0.25, 0.18, 0.25, 0.015);
            if (!nearest.getUUID().equals(this.lastPatrolScanTarget)) {
                this.lastPatrolScanTarget = nearest.getUUID();
                notifyOwner(serverLevel, "BRAD: UNCATALOGUED TARGET DETECTED. " + JurassicRebornBridge.scanReport(nearest));
            }
        } else {
            this.lastPatrolScanTarget = null;
        }
    }

    private void updateDocking(ServerLevel serverLevel) {
        if (this.dockPosition == null) {
            this.order = Order.HOLD;
            return;
        }
        if (!serverLevel.getBlockState(this.dockPosition).is(ModBlocks.BRAD_DOCK.get())) {
            this.dockPosition = null;
            this.dockApproachPosition = null;
            this.order = Order.HOLD;
            this.getNavigation().stop();
            notifyOwner(serverLevel, "BRAD: CHARGING DOCK SIGNAL LOST. Unit is holding position.");
            return;
        }

        Vec3 dockCenter = Vec3.atCenterOf(this.dockApproachPosition == null
                ? this.dockPosition.above() : this.dockApproachPosition);
        double distance = this.position().distanceToSqr(dockCenter);
        if (distance > 3.2D) {
            if (this.tickCount % 20 == 0) {
                boolean noProgress = this.lastDockProgressPosition != null
                        && this.position().distanceToSqr(this.lastDockProgressPosition) < 0.04D;
                if (this.getNavigation().isDone() || noProgress) this.dockStallTicks += 20;
                else this.dockStallTicks = 0;
                this.lastDockProgressPosition = this.position();

                if (this.dockStallTicks >= 60) {
                    replanDockApproach(serverLevel);
                    this.dockStallTicks = 0;
                }
            }
            if ((this.tickCount % 8 == 0 || this.getNavigation().isDone())
                    && this.tickCount - this.lastNavigationRefreshTick >= 20) {
                this.getNavigation().moveTo(dockCenter.x, dockCenter.y, dockCenter.z, 1.08D);
                this.lastNavigationTarget = dockCenter;
                this.lastNavigationRefreshTick = this.tickCount;
            }
        } else {
            this.getNavigation().stop();
            this.dockStallTicks = 0;
            this.dockApproachPosition = null;
            this.batteryTicks = Math.min(24_000, this.batteryTicks + 12);
            if (this.tickCount % 20 == 0 && this.getHealth() < this.getMaxHealth()) {
                this.heal(1.0F);
            }
            if (this.batteryTicks >= 24_000) {
                this.order = Order.FOLLOW;
                notifyOwner(serverLevel, "BRAD: BATTERY FULL. SYSTEMS ONLINE.");
            }
        }
    }

    private void replanDockApproach(ServerLevel serverLevel) {
        BlockPos[] candidates = {
                this.dockPosition.north().above(),
                this.dockPosition.south().above(),
                this.dockPosition.east().above(),
                this.dockPosition.west().above()
        };
        for (int offset = 0; offset < candidates.length; offset++) {
            BlockPos candidate = candidates[(this.dockApproachAttempts + offset) % candidates.length];
            if (serverLevel.getBlockState(candidate).isAir()
                    && serverLevel.getBlockState(candidate.above()).isAir()
                    && serverLevel.getBlockState(candidate.below()).blocksMotion()) {
                this.dockApproachPosition = candidate.immutable();
                this.dockApproachAttempts = (this.dockApproachAttempts + offset + 1) % candidates.length;
                this.getNavigation().stop();
                this.lastNavigationRefreshTick = -100;
                notifyOwner(serverLevel, "BRAD: DOCK PATH BLOCKED. REPLANNING FROM AN ALTERNATE APPROACH.");
                return;
            }
        }
        this.dockApproachPosition = this.dockPosition.above();
        this.getNavigation().stop();
        this.lastNavigationRefreshTick = -100;
        notifyOwner(serverLevel, "BRAD: DOCK PATH BLOCKED. RETRYING DIRECT APPROACH.");
    }

    private void updateScanOrder(ServerLevel serverLevel) {
        if (this.orderedTargetUuid == null) {
            this.order = Order.FOLLOW;
            return;
        }
        var entity = serverLevel.getEntity(this.orderedTargetUuid);
        if (!(entity instanceof LivingEntity target) || !target.isAlive() || !JurassicRebornBridge.isDinosaur(target)) {
            this.orderedTargetUuid = null;
            this.order = Order.FOLLOW;
            notifyOwner(serverLevel, "BRAD: MEDICAL SCAN CANCELLED. TARGET LOST.");
            return;
        }

        double distance = this.distanceToSqr(target);
        if (distance > 100.0D || !this.hasLineOfSight(target)) {
            boolean targetMoved = this.lastNavigationTarget == null
                    || target.position().distanceToSqr(this.lastNavigationTarget) > 4.0D;
            boolean retryDue = this.tickCount - this.lastNavigationRefreshTick >= 20;
            if (retryDue && (this.getNavigation().isDone() || targetMoved)) {
                this.getNavigation().moveTo(target, 1.08D);
                this.lastNavigationTarget = target.position();
                this.lastNavigationRefreshTick = this.tickCount;
            }
            return;
        }

        this.getNavigation().stop();
        this.lastNavigationTarget = null;
        this.lookAt(target, 30.0F, 30.0F);
        this.triggerAnim("action", "scan");
        serverLevel.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getEyeY(), target.getZ(),
                16, 0.35D, 0.25D, 0.35D, 0.025D);
        Player operator = this.ownerUuid == null ? null : serverLevel.getPlayerByUUID(this.ownerUuid);
        if (operator != null) {
            operator.sendSystemMessage(Component.literal("BRAD MEDICAL SCAN: " + JurassicRebornBridge.scanReport(target)));
        }
        this.orderedTargetUuid = null;
        this.order = Order.FOLLOW;
    }

    private void updateSleepOrder(ServerLevel serverLevel) {
        if (this.orderedTargetUuid == null) {
            this.order = Order.FOLLOW;
            return;
        }
        var entity = serverLevel.getEntity(this.orderedTargetUuid);
        if (!(entity instanceof LivingEntity target) || !target.isAlive() || !JurassicRebornBridge.isDinosaur(target)) {
            this.orderedTargetUuid = null;
            this.order = Order.FOLLOW;
            return;
        }

        double distance = this.distanceToSqr(target);
        if (distance > 100.0D || !this.hasLineOfSight(target)) {
            boolean targetMoved = this.lastNavigationTarget == null
                    || target.position().distanceToSqr(this.lastNavigationTarget) > 4.0D;
            boolean retryDue = this.tickCount - this.lastNavigationRefreshTick >= 20;
            if (retryDue && (this.getNavigation().isDone() || targetMoved)) {
                this.getNavigation().moveTo(target, 1.12D);
                this.lastNavigationTarget = target.position();
                this.lastNavigationRefreshTick = this.tickCount;
            }
            return;
        }

        this.getNavigation().stop();
        this.lastNavigationTarget = null;
        this.lookAt(target, 30.0F, 30.0F);
        this.sleepOrderTicks++;
        if (this.sleepOrderTicks % 4 == 0) {
            serverLevel.sendParticles(ParticleTypes.SMOKE,
                    this.getX() + this.getLookAngle().x * 0.8,
                    this.getEyeY() - 0.12,
                    this.getZ() + this.getLookAngle().z * 0.8,
                    4, 0.06, 0.06, 0.06, 0.01);
        }
        if (this.sleepOrderTicks >= 24) {
            this.triggerAnim("action", "tranquilize");
            renderTranquilizerShot(serverLevel, target);
            boolean applied = JurassicRebornBridge.tranquilize(target, 2_400);
            if (applied) {
                serverLevel.sendParticles(ParticleTypes.CLOUD, target.getX(), target.getY() + 0.7, target.getZ(),
                        36, 0.85, 0.45, 0.85, 0.035);
                serverLevel.sendParticles(ParticleTypes.SMOKE, target.getX(), target.getY() + 1.0, target.getZ(),
                        48, 0.75, 0.5, 0.75, 0.02);
                notifyOwner(serverLevel, "BRAD: TARGET TRANQUILIZED. " + JurassicRebornBridge.scanReport(target));
            } else {
                notifyOwner(serverLevel, "BRAD: TRANQUILIZER FAILED. Jurassic Reborn API mismatch.");
            }
            this.orderedTargetUuid = null;
            this.order = Order.FOLLOW;
            this.sleepOrderTicks = 0;
        }
    }


    private void renderTranquilizerShot(ServerLevel serverLevel, LivingEntity target) {
        Vec3 forward = this.getLookAngle().normalize();
        Vec3 muzzle = this.position().add(0.0D, this.getBbHeight() * 0.72D, 0.0D).add(forward.scale(0.55D));
        Vec3 impact = new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.55D, target.getZ());
        double distance = muzzle.distanceTo(impact);
        int steps = Math.max(6, Math.min(48, (int) Math.ceil(distance * 4.0D)));
        serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, muzzle.x, muzzle.y, muzzle.z,
                5, 0.025D, 0.025D, 0.025D, 0.015D);
        for (int step = 0; step <= steps; step++) {
            Vec3 point = muzzle.lerp(impact, step / (double) steps);
            serverLevel.sendParticles(ParticleTypes.CRIT, point.x, point.y, point.z,
                    1, 0.004D, 0.004D, 0.004D, 0.0D);
        }
    }

    private void notifyOwner(ServerLevel serverLevel, String message) {
        if (this.ownerUuid == null || this.tickCount - this.lastOwnerNoticeTick < 20) return;
        Player owner = serverLevel.getPlayerByUUID(this.ownerUuid);
        if (owner != null) owner.sendSystemMessage(Component.literal(message));
        this.lastOwnerNoticeTick = this.tickCount;
    }

    private void messageOwner(Player player, String message) {
        player.sendSystemMessage(Component.literal(message));
    }

    public int getBatteryPercent() {
        if (this.level().isClientSide()) return this.entityData.get(SYNC_BATTERY);
        return Math.max(0, Math.min(100, (int) Math.round(this.batteryTicks * 100.0 / 24_000.0)));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.ownerUuid != null) tag.putUUID("MCOwner", this.ownerUuid);
        if (this.orderedTargetUuid != null) tag.putUUID("MCOrderedTarget", this.orderedTargetUuid);
        if (this.patrolAnchor != null) tag.putLong("MCPatrolAnchor", this.patrolAnchor.asLong());
        ListTag route = new ListTag();
        for (BlockPos waypoint : this.patrolWaypoints) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("Pos", waypoint.asLong());
            route.add(entry);
        }
        tag.put("MCPatrolWaypoints", route);
        tag.putInt("MCPatrolWaypointIndex", this.patrolWaypointIndex);
        if (this.dockPosition != null) tag.putLong("MCDockPosition", this.dockPosition.asLong());
        tag.putString("MCOrder", this.order.name());
        tag.putString("MCPatrolName", this.patrolName);
        tag.putInt("MCBatteryTicks", this.batteryTicks);
        tag.putInt("MCSleepOrderTicks", this.sleepOrderTicks);
        if (this.lastPatrolScanTarget != null) tag.putUUID("MCLastPatrolScanTarget", this.lastPatrolScanTarget);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.ownerUuid = tag.hasUUID("MCOwner") ? tag.getUUID("MCOwner") : null;
        this.orderedTargetUuid = tag.hasUUID("MCOrderedTarget") ? tag.getUUID("MCOrderedTarget") : null;
        this.patrolAnchor = tag.contains("MCPatrolAnchor") ? BlockPos.of(tag.getLong("MCPatrolAnchor")) : null;
        this.patrolWaypoints.clear();
        ListTag route = tag.getList("MCPatrolWaypoints", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(route.size(), 32); i++) {
            CompoundTag entry = route.getCompound(i);
            if (entry.contains("Pos")) this.patrolWaypoints.add(BlockPos.of(entry.getLong("Pos")));
        }
        this.patrolWaypointIndex = this.patrolWaypoints.isEmpty() ? 0
                : Math.floorMod(tag.getInt("MCPatrolWaypointIndex"), this.patrolWaypoints.size());
        this.dockPosition = tag.contains("MCDockPosition") ? BlockPos.of(tag.getLong("MCDockPosition")) : null;
        this.order = tag.contains("MCOrder") ? parseOrder(tag.getString("MCOrder")) : Order.FOLLOW;
        this.patrolName = tag.contains("MCPatrolName") ? tag.getString("MCPatrolName") : "Unnamed Patrol";
        this.batteryTicks = tag.contains("MCBatteryTicks") ? tag.getInt("MCBatteryTicks") : 24_000;
        this.sleepOrderTicks = tag.getInt("MCSleepOrderTicks");
        this.lastPatrolScanTarget = tag.hasUUID("MCLastPatrolScanTarget") ? tag.getUUID("MCLastPatrolScanTarget") : null;
    }

    private static Order parseOrder(String value) {
        try { return Order.valueOf(value); } catch (IllegalArgumentException ex) { return Order.FOLLOW; }
    }

    @Override
    public void registerControllers(software.bernie.geckolib.animation.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "locomotion", 4, state -> {
            if (!state.isMoving()) return state.setAndContinue(IDLE);
            return state.setAndContinue(this.getDeltaMovement().horizontalDistanceSqr() > 0.0025D ? RUN : WALK);
        }));
        controllers.add(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("scan", SCAN)
                .triggerableAnim("tranquilize", TRANQ));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
