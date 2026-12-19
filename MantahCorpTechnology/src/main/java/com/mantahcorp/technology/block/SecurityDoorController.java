package com.mantahcorp.technology.block;

import com.mantahcorp.technology.dome.DomeSavedData;
import com.mantahcorp.technology.entity.BradEntity;
import com.mantahcorp.technology.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

public final class SecurityDoorController extends BlockEntity {
    private UUID owner;
    private UUID credential = UUID.randomUUID();
    private UUID dome;
    private boolean allowBrad;
    private boolean allowDinosaurs;
    private boolean lockdown;
    private boolean targetOpen;
    private long closeAt;
    UUID assembly;
    int width;
    int height;
    private int modularTravel;

    public SecurityDoorController(BlockPos pos, BlockState state) {
        super(ModBlocks.DOOR_CONTROLLER.get(), pos, state);
    }

    void initialize(Player player) {
        owner = player.getUUID();
        credential = UUID.randomUUID();
        dome = null;
        allowBrad = allowDinosaurs = lockdown = targetOpen = false;
        closeAt = 0;
        setChanged();
    }

    void initializeModular(Player player, int width, int height) {
        initialize(player);
        assembly = UUID.randomUUID();
        this.width = width;
        this.height = height;
        modularTravel = 0;
        setChanged();
    }

    boolean areaLoaded() {
        return isModular() && ModularDoorBlock.areaLoaded(level, worldPosition,
                SecurityDoorBlock.facing(getBlockState()), width);
    }

    private boolean isModular() {
        return getBlockState().getBlock() instanceof ModularDoorBlock;
    }

    boolean isDomeEntrance() {
        return isModular() ? getBlockState().getValue(ModularDoorBlock.STYLE) == 2
                : getBlockState().is(ModBlocks.DOME_ENTRANCE.get());
    }

    private int travel() {
        return isModular() ? modularTravel : getBlockState().getValue(SecurityDoorBlock.TRAVEL);
    }

    private int maxTravel() {
        return isModular() ? ModularDoorBlock.OPEN : SecurityDoorBlock.OPEN;
    }

    public boolean manages(Player player) {
        return owner != null && owner.equals(player.getUUID()) || player.hasPermissions(2);
    }

    boolean allowsBrad(BradEntity brad) {
        return allowBrad && owner != null && owner.equals(brad.getOwnerUuid());
    }

    boolean allowsDinosaurs() {
        return allowDinosaurs;
    }

    boolean acceptsEntityRequest() {
        return !lockdown && !targetOpen && travel() == 0;
    }

    private boolean acceptsCard(Player player, ItemStack stack) {
        if (!stack.is(ModItems.DOOR_KEYCARD.get())) return false;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.hasUUID("DoorCredential") && credential.equals(tag.getUUID("DoorCredential"))
                && tag.hasUUID("Cardholder") && player.getUUID().equals(tag.getUUID("Cardholder"));
    }

    ItemStack issue(Player recipient) {
        ItemStack card = new ItemStack(ModItems.DOOR_KEYCARD.get());
        CompoundTag tag = new CompoundTag();
        tag.putUUID("DoorCredential", credential);
        tag.putUUID("Cardholder", recipient.getUUID());
        CustomData.set(DataComponents.CUSTOM_DATA, card, tag);
        card.set(DataComponents.CUSTOM_NAME, Component.translatable("door.mantahcorptech.issued_card",
                recipient.getScoreboardName(), worldPosition.toShortString()));
        return card;
    }

    void revokeCards() {
        credential = UUID.randomUUID();
        setChanged();
    }

    void setBrad(boolean enabled) {
        allowBrad = enabled;
        setChanged();
    }

    void setDinosaurs(boolean enabled) {
        allowDinosaurs = enabled;
        setChanged();
    }

    void assignDome(UUID id) {
        dome = id;
        setChanged();
    }

    public void showStatus(Player player) {
        if (manages(player)) player.displayClientMessage(status(), false);
        else deny(player, "denied");
    }

    Component status() {
        ServerLevel server = (ServerLevel) level;
        DomeSavedData.Record assigned = dome == null ? null : DomeSavedData.get(server).find(dome);
        int step = travel();
        String motion = targetOpen ? (step == maxTravel() ? "open" : "opening")
                : (step == 0 ? "closed" : "closing");
        return Component.translatable("door.mantahcorptech.status", worldPosition.toShortString(),
                Component.translatable("door.mantahcorptech.motion." + motion),
                step * 100 / maxTravel(), lockdown, allowBrad, allowDinosaurs,
                dome == null ? "-" : assigned == null ? dome.toString() : assigned.name);
    }

    public void use(Player player, ItemStack card, boolean manual) {
        if (lockdown) {
            deny(player, "locked");
        } else if (manual ? manages(player) : acceptsCard(player, card)) {
            setTarget(!targetOpen);
            player.displayClientMessage(Component.translatable("door.mantahcorptech." +
                    (targetOpen ? "opening" : "closing")), true);
        } else {
            deny(player, "denied");
        }
    }

    private void deny(Player player, String reason) {
        player.displayClientMessage(Component.translatable("door.mantahcorptech." + reason), true);
        if (player instanceof ServerPlayer listener) {
            listener.playNotifySound(SecurityDoorSounds.DENIED.get(), SoundSource.BLOCKS, 0.6F, 0.7F);
        }
    }

    void setLockdown(boolean enabled) {
        lockdown = enabled;
        if (enabled) {
            targetOpen = false;
            closeAt = 0;
        }
        setChanged();
        schedule(1);
    }

    boolean setTarget(boolean open) {
        if (open && lockdown) return false;
        targetOpen = open;
        closeAt = 0;
        setChanged();
        schedule(1);
        return true;
    }

    void requestOpen() {
        if (setTarget(true) && level instanceof ServerLevel server) {
            closeAt = server.getGameTime() + 80;
            setChanged();
        }
    }

    private void schedule(int delay) {
        if (level instanceof ServerLevel server) {
            server.scheduleTick(worldPosition, getBlockState().getBlock(), delay);
        }
    }

    void advance(ServerLevel server, SecurityDoorBlock block) {
        BlockState state = getBlockState();
        int step = state.getValue(SecurityDoorBlock.TRAVEL);
        long now = server.getGameTime();
        applyAutoClose(now);
        int destination = targetOpen && !lockdown ? SecurityDoorBlock.OPEN : 0;
        Direction direction = SecurityDoorBlock.facing(state);
        if (step > destination && !block.canCloseTo(server, worldPosition, direction, step - 1)) {
            if (state.getValue(SecurityDoorBlock.LOCKED) != lockdown) {
                block.updateParts(server, worldPosition, direction, step, lockdown);
            }
            schedule(10);
            return;
        }

        int next = step + Integer.compare(destination, step);
        if (next != step || state.getValue(SecurityDoorBlock.LOCKED) != lockdown) {
            block.updateParts(server, worldPosition, direction, next, lockdown);
            playMovementSound(server, step, next);
        }
        if (next != destination) schedule(2);
        // Scheduled ticks for a position are deduplicated. Bound the delay so a newer
        // command can take effect promptly even while an automatic close is pending.
        else if (closeAt > now) schedule((int) Math.min(5, closeAt - now));
    }

    void advanceModular(ServerLevel server, ModularDoorBlock block) {
        if (assembly == null) return;
        long now = server.getGameTime();
        applyAutoClose(now);
        int destination = targetOpen && !lockdown ? ModularDoorBlock.OPEN : 0;
        int next = modularTravel + Integer.compare(destination, modularTravel);
        // All chunks containing parts must be available before any leaf moves.
        boolean loaded = areaLoaded();
        if (!loaded || (next != modularTravel && !block.canMove(server, this, modularTravel, next))) {
            updateIndicator(server);
            if (loaded) schedule(10);
            return;
        }
        if (next != modularTravel) {
            block.updateParts(server, this, modularTravel, next, indicator(next));
            playMovementSound(server, modularTravel, next);
            modularTravel = next;
            setChanged();
        } else {
            updateIndicator(server);
        }
        if (next != destination) schedule(1);
        else if (closeAt > now) schedule((int) Math.min(5, closeAt - now));
    }

    private int indicator(int step) {
        return lockdown ? 2 : step == 0 ? 0 : 1;
    }

    private void updateIndicator(ServerLevel server) {
        BlockState state = getBlockState();
        if (state.getValue(ModularDoorBlock.INDICATOR) != indicator(modularTravel)) {
            server.setBlock(worldPosition, state.setValue(ModularDoorBlock.INDICATOR, indicator(modularTravel)),
                    net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    private void applyAutoClose(long now) {
        if (closeAt != 0 && now >= closeAt) {
            targetOpen = false;
            closeAt = 0;
            setChanged();
        }
    }

    private void playMovementSound(ServerLevel server, int from, int to) {
        if (from == 0 && to > 0) {
            server.playSound(null, worldPosition, SecurityDoorSounds.OPEN.get(), SoundSource.BLOCKS, 0.9F, 0.72F);
        } else if (from > 0 && to == 0) {
            server.playSound(null, worldPosition, SecurityDoorSounds.CLOSE.get(), SoundSource.BLOCKS, 0.9F, 0.68F);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        resumeIfActive();
    }

    void resumeIfActive() {
        if (level instanceof ServerLevel && (closeAt != 0
                || travel() != (targetOpen && !lockdown ? maxTravel() : 0)
                || (isModular() ? getBlockState().getValue(ModularDoorBlock.INDICATOR) != indicator(modularTravel)
                                : getBlockState().getValue(SecurityDoorBlock.LOCKED) != lockdown))) {
            schedule(1);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) tag.putUUID("Owner", owner);
        if (dome != null) tag.putUUID("Dome", dome);
        tag.putUUID("Credential", credential);
        tag.putBoolean("Brad", allowBrad);
        tag.putBoolean("Dinosaurs", allowDinosaurs);
        tag.putBoolean("Lockdown", lockdown);
        tag.putBoolean("Open", targetOpen);
        tag.putLong("CloseAt", closeAt);
        if (assembly != null) {
            tag.putUUID("Assembly", assembly);
            tag.putInt("Width", width);
            tag.putInt("Height", height);
            tag.putInt("Travel", modularTravel);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        dome = tag.hasUUID("Dome") ? tag.getUUID("Dome") : null;
        if (tag.hasUUID("Credential")) credential = tag.getUUID("Credential");
        allowBrad = tag.getBoolean("Brad");
        allowDinosaurs = tag.getBoolean("Dinosaurs");
        lockdown = tag.getBoolean("Lockdown");
        targetOpen = !lockdown && tag.getBoolean("Open");
        closeAt = lockdown ? 0 : tag.getLong("CloseAt");
        if (tag.hasUUID("Assembly") && ModularDoorBlock.validSize(tag.getInt("Width"), tag.getInt("Height"))) {
            assembly = tag.getUUID("Assembly");
            width = tag.getInt("Width");
            height = tag.getInt("Height");
            modularTravel = Math.clamp(tag.getInt("Travel"), 0, ModularDoorBlock.OPEN);
        }
    }
}
