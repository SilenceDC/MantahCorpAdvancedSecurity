package com.mantahcorp.technology.entity;

import com.mantahcorp.technology.util.JurassicRebornBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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
    private List<CaptureDroneEntity> cachedSquad = List.of();
    private int lastSquadRefresh = -100;

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 8.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.ARMOR, 4.0D);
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
        this.cornerIndex = corner;
        this.originalTargetNoAi = JurassicRebornBridge.isNoAi(target);
        this.originalTargetNoGravity = target.isNoGravity();
        this.setPos(target.getX(), target.getY() + 4.0D, target.getZ());
        this.triggerAnim("action", "deploy");
    }

    public UUID getTargetUuid() { return this.targetUuid; }
    public UUID getGroupUuid() { return this.groupUuid; }
    public UUID getOwnerUuid() { return this.ownerUuid; }
    public int getCornerIndex() { return this.cornerIndex; }

    public void setGasCommand(boolean enabled) {
        this.gasCommand = enabled;
    }

    public boolean hasGasCommand() { return this.gasCommand; }

    public void setDestination(BlockPos blockPos) {
        this.destinationX = blockPos.getX() + 0.5D;
        this.destinationY = blockPos.getY() + 0.5D;
        this.destinationZ = blockPos.getZ() + 0.5D;
        this.hasDestination = true;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() || !(this.level() instanceof ServerLevel serverLevel)) return;

        if (this.targetUuid == null || this.groupUuid == null) {
            this.discard();
            return;
        }
        Entity entity = serverLevel.getEntity(this.targetUuid);
        if (!(entity instanceof LivingEntity target) || !target.isAlive() || !JurassicRebornBridge.isDinosaur(target)) {
            if (this.cornerIndex == 0) releaseTargetIfCaptured(serverLevel, null);
            this.discard();
            return;
        }

        Vec3 desired = getDesiredPosition(target);
        Vec3 next = this.position().lerp(desired, 0.24D);
        if (serverLevel.noCollision(this, this.getBoundingBox().move(next.subtract(this.position())))) {
            this.setPos(next);
        }
        this.setYRot((float) (Math.atan2(desired.z - this.getZ(), desired.x - this.getX()) * (180.0D / Math.PI)) - 90.0F);

        if (this.gasTicksRemaining > 0) {
            if (this.tickCount % 2 == 0) {
                serverLevel.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() - 0.3D, this.getZ(),
                        3, 0.28D, 0.22D, 0.28D, 0.012D);
                serverLevel.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() - 0.35D, this.getZ(),
                        4, 0.34D, 0.24D, 0.34D, 0.008D);
            }
            this.gasTicksRemaining--;
        }

        // Only the lead unit performs the formation query, and it refreshes the result four
        // times per second rather than making four large AABB entity queries every game tick.
        List<CaptureDroneEntity> squad = List.of();
        if (this.cornerIndex == 0) {
            if (this.tickCount - this.lastSquadRefresh >= 5 || this.cachedSquad.isEmpty()) {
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
                    this.captured = true;
                    for (CaptureDroneEntity drone : squad) drone.captured = true;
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
                if (this.tickCount % 12 == 0) renderPerimeter(serverLevel, target);
            }
        }

        if (this.cornerIndex != 0 && this.captured && this.tickCount % 40 == 0
                && getSquad(serverLevel, target).size() != 4) {
            releaseGroup(serverLevel, this.groupUuid, this.targetUuid);
            return;
        }

        if (this.tickCount % 20 == 0) {
            serverLevel.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() - 0.12D, this.getZ(),
                    2, 0.08D, 0.03D, 0.08D, 0.01D);
        }
    }

    private Vec3 getDesiredPosition(LivingEntity target) {
        double angle = (this.cornerIndex * Math.PI / 2.0D) + Math.PI / 4.0D;
        double radius = 4.15D;
        double x = target.getX() + Math.cos(angle) * radius;
        double z = target.getZ() + Math.sin(angle) * radius;
        double y = target.getY() + Math.max(2.8D, target.getBbHeight() + 1.55D);
        return new Vec3(x, y, z);
    }

    private List<CaptureDroneEntity> getSquad(ServerLevel serverLevel, LivingEntity target) {
        AABB search = target.getBoundingBox().inflate(40.0D, 16.0D, 40.0D);
        return serverLevel.getEntitiesOfClass(CaptureDroneEntity.class, search,
                drone -> this.groupUuid.equals(drone.groupUuid) && this.targetUuid.equals(drone.targetUuid));
    }

    private void moveContainedTarget(LivingEntity target, ServerLevel serverLevel) {
        if (!this.hasDestination) return;
        Vec3 destination = new Vec3(this.destinationX, this.destinationY, this.destinationZ);
        Vec3 delta = destination.subtract(target.position());
        double distance = delta.length();
        if (distance < 0.55D) {
            this.hasDestination = false;
            for (CaptureDroneEntity drone : getSquad(serverLevel, target)) drone.hasDestination = false;
            notifyOwner(serverLevel, "MANTAH CORP: TRANSPORT COMPLETE. TARGET STATIONARY.");
            return;
        }

        Vec3 step = delta.normalize().scale(Math.min(0.055D, distance));
        AABB nextBox = target.getBoundingBox().move(step);
        if (serverLevel.noCollision(target, nextBox)) {
            target.setPos(target.position().add(step));
        } else if (this.destinationNoticeCooldown-- <= 0) {
            notifyOwner(serverLevel, "MANTAH CORP: TRANSPORT PATH BLOCKED. Choose a clear destination.");
            this.destinationNoticeCooldown = 100;
        }
    }

    /** Emits a sparse, animated particle lattice. It is intentionally visual-only, not collision geometry. */
    private void renderPerimeter(ServerLevel serverLevel, LivingEntity target) {
        Vec3[] corners = new Vec3[4];
        for (int i = 0; i < 4; i++) {
            double angle = (i * Math.PI / 2.0D) + Math.PI / 4.0D;
            corners[i] = new Vec3(target.getX() + Math.cos(angle) * 4.15D,
                    target.getY() + Math.max(2.8D, target.getBbHeight() + 1.55D),
                    target.getZ() + Math.sin(angle) * 4.15D);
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
                for (int level = 0; level <= 2; level++) {
                    double y = baseY + (height * level / 2.0D);
                    serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 1, 0.018D, 0.018D, 0.018D, 0.0D);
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
        for (CaptureDroneEntity drone : squad) drone.discard();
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
