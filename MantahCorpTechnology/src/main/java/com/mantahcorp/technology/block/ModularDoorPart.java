package com.mantahcorp.technology.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

public final class ModularDoorPart extends BlockEntity {
    BlockPos anchor;
    UUID assembly;

    public ModularDoorPart(BlockPos pos, BlockState state) {
        super(ModBlocks.MODULAR_DOOR_PART.get(), pos, state);
    }

    void link(SecurityDoorController door) {
        anchor = door.getBlockPos();
        assembly = door.assembly;
        setChanged();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (anchor != null && level instanceof ServerLevel server && server.hasChunkAt(anchor)
                && server.getBlockEntity(anchor) instanceof SecurityDoorController door
                && assembly != null && assembly.equals(door.assembly)) {
            door.resumeIfActive();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (anchor != null && assembly != null) {
            tag.putLong("Anchor", anchor.asLong());
            tag.putUUID("Assembly", assembly);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        anchor = tag.contains("Anchor") ? BlockPos.of(tag.getLong("Anchor")) : null;
        assembly = tag.hasUUID("Assembly") ? tag.getUUID("Assembly") : null;
    }
}
