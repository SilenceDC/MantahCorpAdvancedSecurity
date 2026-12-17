package com.mantahcorp.technology.client.climate;

import com.mantahcorp.technology.dome.DomeShape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

import java.util.Objects;

/** Omit shell glass from chunk meshes during projection. Collision and skylight stay intact. */
public final class PanelModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Boolean> HIDDEN = new ModelProperty<>();
    private static volatile DomeShape projected;

    public PanelModel(BakedModel original) { super(original); }

    public static void project(DomeShape shape) {
        DomeShape old = projected;
        if (Objects.equals(old, shape)) return;
        projected = shape;
        invalidate(old);
        invalidate(shape);
    }

    private static void invalidate(DomeShape s) {
        Minecraft mc = Minecraft.getInstance();
        if (s == null || mc.level == null) return;
        int r = (int) s.radius() + 1;
        int x = (int) Math.floor(s.cx()), y = (int) s.cy(), z = (int) Math.floor(s.cz());
        mc.levelRenderer.setBlocksDirty(x-r, y, z-r, x+r, y+(int)s.height()+1, z+r);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        if (hidden(pos)) {
            return data.derive().with(HIDDEN, true).build();
        }
        return super.getModelData(level, pos, state, data);
    }

    static boolean hidden(BlockPos pos) {
        DomeShape s = projected;
        return s != null && DomeShape.shellKind(pos.getX() - (int)Math.floor(s.cx()),
                pos.getY() - (int)s.cy(), pos.getZ() - (int)Math.floor(s.cz()),
                (int)s.radius(), (int)s.height()) == DomeShape.KIND_PANEL;
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return data.has(HIDDEN) ? ChunkRenderTypeSet.none() : super.getRenderTypes(state, random, data);
    }
}
