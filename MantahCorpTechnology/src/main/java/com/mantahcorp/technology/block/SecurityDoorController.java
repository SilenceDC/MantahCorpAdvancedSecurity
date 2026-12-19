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

    public boolean manages(Player player) {
        return owner != null && owner.equals(player.getUUID()) || player.hasPermissions(2);
    }

    boolean allowsBrad(BradEntity brad) {
        return allowBrad && owner != null && owner.equals(brad.getOwnerUuid());
    }

    boolean allowsDinosaurs() {
        return allowDinosaurs;
    }

    boolean wantsOpen() {
        return targetOpen;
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
        int step = getBlockState().getValue(SecurityDoorBlock.TRAVEL);
        String motion = targetOpen ? (step == SecurityDoorBlock.OPEN ? "open" : "opening")
                : (step == 0 ? "closed" : "closing");
        return Component.translatable("door.mantahcorptech.status", worldPosition.toShortString(),
                Component.translatable("door.mantahcorptech.motion." + motion), step, lockdown, allowBrad, allowDinosaurs,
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
        if (closeAt != 0 && now >= closeAt) {
            targetOpen = false;
            closeAt = 0;
            setChanged();
        }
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
            if (step == 0 && next > 0) {
                server.playSound(null, worldPosition, SecurityDoorSounds.OPEN.get(), SoundSource.BLOCKS, 0.9F, 0.72F);
            } else if (step > 0 && next == 0) {
                server.playSound(null, worldPosition, SecurityDoorSounds.CLOSE.get(), SoundSource.BLOCKS, 0.9F, 0.68F);
            }
        }
        if (next != destination) schedule(2);
        // Scheduled ticks for a position are deduplicated. Bound the delay so a newer
        // command can take effect promptly even while an automatic close is pending.
        else if (closeAt > now) schedule((int) Math.min(5, closeAt - now));
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel && (closeAt != 0
                || getBlockState().getValue(SecurityDoorBlock.TRAVEL) != (targetOpen && !lockdown ? SecurityDoorBlock.OPEN : 0)
                || getBlockState().getValue(SecurityDoorBlock.LOCKED) != lockdown)) {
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
    }
}
