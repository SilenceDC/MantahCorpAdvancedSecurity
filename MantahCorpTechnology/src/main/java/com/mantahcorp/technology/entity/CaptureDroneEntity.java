package com.mantahcorp.technology.entity;

import com.mantahcorp.technology.util.JurassicRebornBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.UUID;

/** One of four independently rendered hover drones in a containment squad. */
public class CaptureDroneEntity extends PathfinderMob implements GeoEntity {
    private static final RawAnimation HOVER = RawAnimation.begin().thenLoop("animation.drone.hover");
    private static final RawAnimation DEPLOY = RawAnimation.begin().thenPlay("animation.drone.deploy");
    private static final EntityDataAccessor<String> SYNC_TARGET = SynchedEntityData.defineId(CaptureDroneEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SYNC_GROUP = SynchedEntityData.defineId(CaptureDroneEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SYNC_OWNER = SynchedEntityData.defineId(CaptureDroneEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> SYNC_CAPTURED = SynchedEntityData.defineId(CaptureDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SYNC_HAS_DESTINATION = SynchedEntityData.defineId(CaptureDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final double[] CORNER_X = { Math.cos(Math.PI / 4.0D), Math.cos(3.0D * Math.PI / 4.0D),
            Math.cos(5.0D * Math.PI / 4.0D), Math.cos(7.0D * Math.PI / 4.0D) };
    private static final double[] CORNER_Z = { Math.sin(Math.PI / 4.0D), Math.sin(3.0D * Math.PI / 4.0D),
            Math.sin(5.0D * Math.PI / 4.0D), Math.sin(7.0D * Math.PI / 4.0D) };
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private UUID targetUuid;
    private UUID groupUuid;
    private UUID ownerUuid;
    private int cornerIndex;
    private boolean originalTargetNoAi;
    private boolean originalTargetNoGravity;
    private boolean captured;
    private boolean gasCommand;
    private boolean gasApplied;
    private int gasTicksRemaining;
    private double destinationX;
    private double destinationY;
    private double destinationZ;
    private boolean hasDestination;
    private int destinationNoticeCooldown;
    private int blockedMoveTicks;
    private List<CaptureDroneEntity> cachedSquad = List.of();
    private int lastSquadRefresh = -100;
    private transient LivingEntity cachedTarget;
    private int lastTargetLookupTick = -100;

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 8.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.ARMOR, 4.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SYNC_TARGET, "");
        builder.define(SYNC_GROUP, "");
        builder.define(SYNC_OWNER, "");
        builder.define(SYNC_CAPTURED, false);
        builder.define(SYNC_HAS_DESTINATION, false);
    }

    private void syncClientState() {
        this.entityData.set(SYNC_TARGET, this.targetUuid == null ? "" : this.targetUuid.toString());
        this.entityData.set(SYNC_GROUP, this.groupUuid == null ? "" : this.groupUuid.toString());
        this.entityData.set(SYNC_OWNER, this.ownerUuid == null ? "" : this.ownerUuid.toString());
        this.entityData.set(SYNC_CAPTURED, this.captured);
        this.entityData.set(SYNC_HAS_DESTINATION, this.hasDestination);
    }

    private UUID syncedUuid(EntityDataAccessor<String> accessor) {
        String value = this.entityData.get(accessor);
        if (value.isEmpty()) return null;
        try { return UUID.fromString(value); } catch (IllegalArgumentException ignored) { return null; }
    }

    public CaptureDroneEntity(EntityType<? extends CaptureDroneEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.setNoAi(true);
        this.setSilent(true);
        this.setPersistenceRequired();
    }

    public void assignMission(LivingEntity target, UUID group, UUID owner, int corner) {
        this.targetUuid = target.getUUID();
        this.groupUuid = group;
        this.ownerUuid = owner;
        syncClientState();
        this.cachedTarget = target;
        this.cornerIndex = corner;
        this.originalTargetNoAi = JurassicRebornBridge.isNoAi(target);
        this.originalTargetNoGravity = target.isNoGravity();

        // Start each unit in its own approach lane. Previously all four spawned at
        // exactly the same coordinates, making their first collision checks fight
        // against one another and often leaving the formation stacked.
        double approachHeight = Math.max(2.8D, target.getBbHeight() + 1.55D) + 1.2D;
        double[] approachRadii = { 6.5D, 5.5D, 7.5D };
        double[] heightAdjustments = { 0.0D, 1.0D, -1.0D };
        boolean placed = false;
        for (double radius : approachRadii) {
            for (double heightAdjustment : heightAdjustments) {
                Vec3 candidate = new Vec3(
                        target.getX() + CORNER_X[this.cornerIndex] * radius,
                        target.getY() + approachHeight + heightAdjustment,
                        target.getZ() + CORNER_Z[this.cornerIndex] * radius);
                AABB candidateBox = this.getBoundingBox().move(candidate.subtract(this.position()));
                if (this.level().noCollision(this, candidateBox)) {
                    this.setPos(candidate);
                    placed = true;
                    break;
                }
            }
            if (placed) break;
        }
        if (!placed) {
            this.setPos(target.getX() + CORNER_X[this.cornerIndex] * 6.5D,
                    target.getY() + approachHeight,
                    target.getZ() + CORNER_Z[this.cornerIndex] * 6.5D);
        }
        this.triggerAnim("action", "deploy");
    }

    public UUID getTargetUuid() { return this.level().isClientSide() ? syncedUuid(SYNC_TARGET) : this.targetUuid; }
    public UUID getGroupUuid() { return this.level().isClientSide() ? syncedUuid(SYNC_GROUP) : this.groupUuid; }
    public UUID getOwnerUuid() { return this.level().isClientSide() ? syncedUuid(SYNC_OWNER) : this.ownerUuid; }
    public boolean isCaptured() { return this.level().isClientSide() ? this.entityData.get(SYNC_CAPTURED) : this.captured; }
    public boolean hasDestination() { return this.level().isClientSide() ? this.entityData.get(SYNC_HAS_DESTINATION) : this.hasDestination; }
    public int getCornerIndex() { return this.cornerIndex; }

    public void setGasCommand(boolean enabled) {
        this.gasCommand = enabled;
    }

    public boolean hasGasCommand() { return this.gasCommand; }

    public void setDestination(BlockPos blockPos) {
        this.destinationX = blockPos.getX() + 0.5D;
        // Entity positions use feet-level Y coordinates. The controller already
        // passes the air block above the selected floor, so do not add another half block.
        this.destinationY = blockPos.getY();
        this.destinationZ = blockPos.getZ() + 0.5D;
        this.hasDestination = true;
        this.entityData.set(SYNC_HAS_DESTINATION, true);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() || !(this.level() instanceof ServerLevel serverLevel)) return;

        if (this.targetUuid == null || this.groupUuid == null) {
            this.discard();
            return;
        }
        if (this.cachedTarget == null || this.cachedTarget.isRemoved()
                || this.tickCount - this.lastTargetLookupTick >= 20) {
            Entity entity = serverLevel.getEntity(this.targetUuid);
            this.cachedTarget = entity instanceof LivingEntity living ? living : null;
            this.lastTargetLookupTick = this.tickCount;
        }
        LivingEntity target = this.cachedTarget;
        if (target == null || !target.isAlive() || !JurassicRebornBridge.isDinosaur(target)) {
            if (this.cornerIndex == 0) releaseTargetIfCaptured(serverLevel, null);
            this.discard();
            return;
        }

        // Repair dinosaurs suspended by an older build's freeze-in-midair behaviour.
        if (this.cornerIndex == 0 && this.captured && !this.originalTargetNoGravity
                && !this.hasDestination && !hasGroundSupport(target, serverLevel)) {
            for (CaptureDroneEntity drone : getSquad(serverLevel, target)) {
                drone.captured = false;
                drone.hasDestination = false;
                drone.entityData.set(SYNC_CAPTURED, false);
                drone.entityData.set(SYNC_HAS_DESTINATION, false);
            }
            this.captured = false;
            target.setNoGravity(false);
            JurassicRebornBridge.setNoAi(target, this.originalTargetNoAi);
            target.setDeltaMovement(new Vec3(0.0D,
                    Math.min(target.getDeltaMovement().y, -0.08D), 0.0D));
            notifyOwner(serverLevel, "MANTAH CORP: TARGET RELEASED TEMPORARILY TO SETTLE ON THE GROUND.");
        }

        Vec3 desired = getDesiredPosition(target);
        if ((this.tickCount & 1) == 0) moveTowardsFormation(desired, serverLevel);
        this.setYRot((float) (Math.atan2(desired.z - this.getZ(), desired.x - this.getX()) * (180.0D / Math.PI)) - 90.0F);

        if (this.gasTicksRemaining > 0) {
            if (this.cornerIndex == 0 && this.tickCount % 6 == 0) {
                serverLevel.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() - 0.3D, this.getZ(),
                        2, 0.22D, 0.16D, 0.22D, 0.008D);
                serverLevel.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() - 0.35D, this.getZ(),
                        2, 0.24D, 0.18D, 0.24D, 0.006D);
            }
            this.gasTicksRemaining--;
        }

        // Only the lead unit performs the formation query, and it refreshes the result four
        // times per second rather than making four large AABB entity queries every game tick.
        List<CaptureDroneEntity> squad = List.of();
        if (this.cornerIndex == 0) {
            if (this.tickCount - this.lastSquadRefresh >= 10 || this.cachedSquad.isEmpty()) {
                this.cachedSquad = getSquad(serverLevel, target);
                this.lastSquadRefresh = this.tickCount;
            }
            squad = this.cachedSquad;
            if (this.captured && squad.size() != 4) {
                releaseGroup(serverLevel, this.groupUuid, this.targetUuid);
                return;
            }
            boolean formationReady = squad.size() == 4 && squad.stream().allMatch(drone -> {
                Vec3 expected = drone.getDesiredPosition(target);
                return drone.position().distanceToSqr(expected) < 0.85D;
            });

            if (formationReady) {
                if (!this.captured) {
                    // Wait for a gravity-enabled dinosaur to stand on a real surface.
                    // Freezing NoGravity at its current Y is what caused airborne targets
                    // to remain suspended indefinitely.
                    if (!this.originalTargetNoGravity && !target.isInWater()
                            && !hasGroundSupport(target, serverLevel)) {
                        if (target.isNoGravity()) target.setNoGravity(false);
                        JurassicRebornBridge.setNoAi(target, this.originalTargetNoAi);
                        return;
                    }
                    this.captured = true;
                    for (CaptureDroneEntity drone : squad) {
                        drone.captured = true;
                        drone.entityData.set(SYNC_CAPTURED, true);
                    }
                    JurassicRebornBridge.setNoAi(target, true);
                    target.setNoGravity(true);
                    target.setDeltaMovement(Vec3.ZERO);
                    notifyOwner(serverLevel, "MANTAH CORP: FOUR-DRONE CONTAINMENT FIELD ESTABLISHED.");
                }
                if (this.gasCommand && !this.gasApplied) {
                    boolean tranquilized = JurassicRebornBridge.tranquilize(target, 2_400);
                    // Mark the order as processed even if an incompatible entity/API rejects it;
                    // this prevents four drones from retrying and spamming the operator every tick.
                    this.gasApplied = true;
                    if (tranquilized) {
                        for (CaptureDroneEntity drone : squad) drone.gasTicksRemaining = 44;
                        serverLevel.sendParticles(ParticleTypes.CLOUD, target.getX(), target.getY() + 0.9D, target.getZ(),
                                72, 1.2D, 0.8D, 1.2D, 0.035D);
                        notifyOwner(serverLevel, "MANTAH CORP: SEDATIVE GAS RELEASED. TARGET TRANQUILIZED. "
                                + JurassicRebornBridge.scanReport(target));
                    } else {
                        notifyOwner(serverLevel, "MANTAH CORP: SEDATIVE GAS FAILED. Jurassic Reborn API mismatch.");
                    }
                }
                target.setDeltaMovement(Vec3.ZERO);
                moveContainedTarget(target, serverLevel);
                if (this.tickCount % 30 == 0) renderPerimeter(serverLevel, target);
            }
        }

        if (this.tickCount % 20 == 0) syncClientState();
    }

    private boolean hasGroundSupport(LivingEntity target, ServerLevel serverLevel) {
        // Probe slightly below the entity's feet. A solid collision here means the
        // dinosaur is standing on a surface rather than being held in mid-air.
        AABB groundProbe = target.getBoundingBox().move(0.0D, -0.08D, 0.0D);
        return !serverLevel.noCollision(target, groundProbe);
    }

    private void moveTowardsFormation(Vec3 desired, ServerLevel serverLevel) {
        Vec3 delta = desired.subtract(this.position());
        double distance = delta.length();
        if (distance < 0.025D) return;

        double stepLength = Math.min(0.24D, distance * 0.42D);
        Vec3 step = delta.scale(stepLength / distance);
        if (serverLevel.noCollision(this, this.getBoundingBox().move(step))) {
            this.setPos(this.position().add(step));
            return;
        }

        // Try sliding around a nearby obstruction on one axis at a time instead of
        // getting stuck because the direct diagonal movement is blocked.
        Vec3[] axisSteps = {
                new Vec3(step.x, 0.0D, 0.0D),
                new Vec3(0.0D, 0.0D, step.z),
                new Vec3(0.0D, step.y, 0.0D)
        };
        for (Vec3 axisStep : axisSteps) {
            if (axisStep.lengthSqr() < 1.0E-6D) continue;
            if (serverLevel.noCollision(this, this.getBoundingBox().move(axisStep))) {
                this.setPos(this.position().add(axisStep));
                return;
            }
        }
    }

    private Vec3 getDesiredPosition(LivingEntity target) {
        double radius = 4.15D;
        double x = target.getX() + CORNER_X[this.cornerIndex & 3] * radius;
        double z = target.getZ() + CORNER_Z[this.cornerIndex & 3] * radius;
        double y = target.getY() + Math.max(2.8D, target.getBbHeight() + 1.55D);
        return new Vec3(x, y, z);
    }

    private List<CaptureDroneEntity> getSquad(ServerLevel serverLevel, LivingEntity target) {
        AABB search = target.getBoundingBox().inflate(12.0D, 8.0D, 12.0D);
        return serverLevel.getEntitiesOfClass(CaptureDroneEntity.class, search,
                drone -> this.groupUuid.equals(drone.groupUuid) && this.targetUuid.equals(drone.targetUuid));
    }

    private void moveContainedTarget(LivingEntity target, ServerLevel serverLevel) {
        if (!this.hasDestination) return;
        Vec3 destination = new Vec3(this.destinationX, this.destinationY, this.destinationZ);
        Vec3 delta = destination.subtract(target.position());
        double distance = delta.length();
        if (distance < 0.40D) {
            this.hasDestination = false;
            for (CaptureDroneEntity drone : getSquad(serverLevel, target)) {
                drone.hasDestination = false;
                drone.entityData.set(SYNC_HAS_DESTINATION, false);
            }
            this.blockedMoveTicks = 0;
            notifyOwner(serverLevel, "MANTAH CORP: TRANSPORT COMPLETE. TARGET SECURED AT GROUND LEVEL.");
            return;
        }

        Vec3 step = delta.scale(Math.min(0.085D, distance) / distance);
        boolean moved = false;
        AABB directBox = target.getBoundingBox().move(step);
        if (serverLevel.noCollision(target, directBox)) {
            target.setPos(target.position().add(step));
            moved = true;
        } else {
            // Slide along one clear axis around fences, rocks and building corners.
            // We never move through a solid block merely to reach the marker.
            Vec3[] axisSteps = {
                    new Vec3(step.x, 0.0D, 0.0D),
                    new Vec3(0.0D, 0.0D, step.z),
                    new Vec3(0.0D, step.y, 0.0D)
            };
            for (Vec3 axisStep : axisSteps) {
                if (axisStep.lengthSqr() < 1.0E-6D) continue;
                if (serverLevel.noCollision(target, target.getBoundingBox().move(axisStep))) {
                    target.setPos(target.position().add(axisStep));
                    moved = true;
                    break;
                }
            }
        }

        if (moved) {
            this.blockedMoveTicks = 0;
        } else {
            this.blockedMoveTicks++;
            if (this.blockedMoveTicks >= 30 && this.destinationNoticeCooldown <= 0) {
                notifyOwner(serverLevel, "MANTAH CORP: TRANSPORT ROUTE OBSTRUCTED. Move the destination or clear a path.");
                this.destinationNoticeCooldown = 100;
                this.blockedMoveTicks = 0;
            }
        }
        if (this.destinationNoticeCooldown > 0) this.destinationNoticeCooldown--;
    }

    /** Emits a brief orange perimeter pulse every 30 ticks; it is visual-only, not collision geometry. */
    private void renderPerimeter(ServerLevel serverLevel, LivingEntity target) {
        Vec3[] corners = new Vec3[4];
        for (int i = 0; i < 4; i++) {
            corners[i] = new Vec3(target.getX() + CORNER_X[i] * 4.15D,
                    target.getY() + Math.max(2.8D, target.getBbHeight() + 1.55D),
                    target.getZ() + CORNER_Z[i] * 4.15D);
        }
        double baseY = target.getY() + 0.05D;
        double height = Math.max(2.65D, target.getBbHeight() + 0.7D);
        // Sparse electric shimmer reads as a transparent containment membrane without
        // filling the entire space with bright, opaque-looking particles.
        for (int side = 0; side < 4; side++) {
            Vec3 a = corners[side];
            Vec3 b = corners[(side + 1) % 4];
            for (int along = 0; along <= 2; along++) {
                double t = along / 2.0D;
                double x = a.x + (b.x - a.x) * t;
                double z = a.z + (b.z - a.z) * t;
                for (int level = 0; level <= 1; level++) {
                    double y = baseY + (height * level);
                    serverLevel.sendParticles(ParticleTypes.FLAME, x, y, z, 1, 0.01D, 0.01D, 0.01D, 0.0D);
                }
            }
        }
    }

    private void notifyOwner(ServerLevel serverLevel, String message) {
        if (this.ownerUuid == null) return;
        Player owner = serverLevel.getPlayerByUUID(this.ownerUuid);
        if (owner != null) owner.sendSystemMessage(Component.literal(message));
    }

    public static void releaseGroup(ServerLevel serverLevel, UUID groupUuid, UUID targetUuid) {
        if (groupUuid == null || targetUuid == null) return;
        Entity entity = serverLevel.getEntity(targetUuid);
        if (entity == null) return;
        List<CaptureDroneEntity> squad = serverLevel.getEntitiesOfClass(CaptureDroneEntity.class,
                entity.getBoundingBox().inflate(48.0D, 24.0D, 48.0D),
                drone -> groupUuid.equals(drone.groupUuid));
        if (entity instanceof LivingEntity target) {
            boolean originalNoAi = !squad.isEmpty() && squad.get(0).originalTargetNoAi;
            boolean originalNoGravity = !squad.isEmpty() && squad.get(0).originalTargetNoGravity;
            JurassicRebornBridge.setNoAi(target, originalNoAi);
            target.setNoGravity(originalNoGravity);
            target.setDeltaMovement(Vec3.ZERO);
        }
        for (CaptureDroneEntity drone : squad) { drone.syncClientState(); drone.discard(); }
    }

    private void releaseTargetIfCaptured(ServerLevel serverLevel, LivingEntity target) {
        if (this.groupUuid != null) releaseGroup(serverLevel, this.groupUuid, this.targetUuid);
        else if (target != null && this.captured) {
            JurassicRebornBridge.setNoAi(target, this.originalTargetNoAi);
            target.setNoGravity(this.originalTargetNoGravity);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.targetUuid != null) tag.putUUID("MCTarget", this.targetUuid);
        if (this.groupUuid != null) tag.putUUID("MCGroup", this.groupUuid);
        if (this.ownerUuid != null) tag.putUUID("MCOwner", this.ownerUuid);
        tag.putInt("MCCorner", this.cornerIndex);
        tag.putBoolean("MCOriginalNoAi", this.originalTargetNoAi);
        tag.putBoolean("MCOriginalNoGravity", this.originalTargetNoGravity);
        tag.putBoolean("MCCaptured", this.captured);
        tag.putBoolean("MCGasCommand", this.gasCommand);
        tag.putBoolean("MCGasApplied", this.gasApplied);
        tag.putInt("MCGasTicksRemaining", this.gasTicksRemaining);
        tag.putBoolean("MCHasDestination", this.hasDestination);
        tag.putDouble("MCDestinationX", this.destinationX);
        tag.putDouble("MCDestinationY", this.destinationY);
        tag.putDouble("MCDestinationZ", this.destinationZ);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.targetUuid = tag.hasUUID("MCTarget") ? tag.getUUID("MCTarget") : null;
        this.groupUuid = tag.hasUUID("MCGroup") ? tag.getUUID("MCGroup") : null;
        this.ownerUuid = tag.hasUUID("MCOwner") ? tag.getUUID("MCOwner") : null;
        this.cornerIndex = tag.getInt("MCCorner");
        this.originalTargetNoAi = tag.getBoolean("MCOriginalNoAi");
        this.originalTargetNoGravity = tag.getBoolean("MCOriginalNoGravity");
        this.captured = tag.getBoolean("MCCaptured");
        this.gasCommand = tag.getBoolean("MCGasCommand");
        this.gasApplied = tag.getBoolean("MCGasApplied");
        this.gasTicksRemaining = tag.getInt("MCGasTicksRemaining");
        this.hasDestination = tag.getBoolean("MCHasDestination");
        this.destinationX = tag.getDouble("MCDestinationX");
        this.destinationY = tag.getDouble("MCDestinationY");
        this.destinationZ = tag.getDouble("MCDestinationZ");
    }

    @Override
    public void registerControllers(software.bernie.geckolib.animation.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "hover", 3, state -> state.setAndContinue(HOVER)));
        controllers.add(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("deploy", DEPLOY));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
