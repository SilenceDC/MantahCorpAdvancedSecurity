package com.mantahcorp.technology;

import com.mantahcorp.technology.data.ConsoleLinks;
import com.mantahcorp.technology.entity.BradEntity;
import com.mantahcorp.technology.entity.CaptureDroneEntity;
import com.mantahcorp.technology.entity.ModEntities;
import com.mantahcorp.technology.item.ContainmentControllerItem;
import com.mantahcorp.technology.item.ModItems;
import com.mantahcorp.technology.util.JurassicRebornBridge;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import java.util.List;

public final class StationOrders {
    public static final List<String> SQUADS = List.of("Alpha", "Bravo", "Charlie");

    static LiteralArgumentBuilder<CommandSourceStack> commands() {
        return Commands.literal("station").then(Commands.argument("keyboard", BlockPosArgument.blockPos())
                .then(Commands.argument("slot", IntegerArgumentType.integer(0,SQUADS.size()-1))
                .then(Commands.argument("order", StringArgumentType.word())
                .then(Commands.argument("target", IntegerArgumentType.integer(0)).executes(StationOrders::run)))));
    }

    private static int reply(ServerPlayer player, String text) {
        player.sendSystemMessage(Component.literal(text));
        return 1;
    }

    private static int run(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        var player = ctx.getSource().getPlayerOrException();
        var level = player.serverLevel();
        BlockPos console = BlockPosArgument.getBlockPos(ctx,"keyboard");
        if (!ConsoleLinks.get(level).valid(level,console,player)) return 0;
        String squad = SQUADS.get(IntegerArgumentType.getInteger(ctx,"slot"));
        String order = StringArgumentType.getString(ctx,"order");
        var area = player.getBoundingBox().inflate(128);
        var brads = level.getEntitiesOfClass(BradEntity.class, area,
                b -> b.isAlive() && b.isOwnedBy(player) && squad.equals(b.getPersistentData().getString("MCSquad")));
        var drones = level.getEntitiesOfClass(CaptureDroneEntity.class, area,
                d -> player.getUUID().equals(d.getOwnerUuid()) && squad.equals(d.getPersistentData().getString("MCSquad")));
        switch (order) {
            case "launch", "launch_standard" -> {
                boolean elite = order.equals("launch");
                if (!brads.isEmpty()) return reply(player, squad + " already has a local BRAD.");
                ItemStack beacon = player.getInventory().items.stream().filter(s -> s.is(elite ? ModItems.BRAD_BEACON.get() : ModItems.STANDARD_BEACON.get()))
                        .findFirst().orElse(ItemStack.EMPTY);
                if (!player.isCreative() && beacon.isEmpty()) return reply(player, elite ? "Load a BRAD-X beacon." : "Load a standard BRAD beacon.");
                var unit = new BradEntity(elite ? ModEntities.BRAD_X.get() : ModEntities.BRAD.get(), level);
                for (BlockPos p : BlockPos.betweenClosed(console.offset(-3,-1,-3),console.offset(3,1,3))) {
                    if (!level.hasChunkAt(p) || !level.getWorldBorder().isWithinBounds(p)
                            || !level.getBlockState(p.below()).isFaceSturdy(level,p.below(),net.minecraft.core.Direction.UP)
                            || !level.getFluidState(p).isEmpty()) continue;
                    unit.moveTo(p.getX()+0.5,p.getY(),p.getZ()+0.5,player.getYRot(),0);
                    if (!level.noCollision(unit) || !level.getEntities(unit,unit.getBoundingBox()).isEmpty()) continue;
                    unit.setOwner(player);
                    unit.getPersistentData().putString("MCSquad",squad);
                    unit.setCustomName(Component.literal(squad+" / "+unit.unitName()));
                    if (!level.addFreshEntity(unit)) return 0;
                    if (!player.isCreative()) beacon.shrink(1);
                    return reply(player, squad + " " + unit.unitName() + " deployed.");
                }
                return reply(player,elite ? "Clear a three-block-high space near the keyboard for BRAD-X."
                        : "Clear a two-block-high space near the keyboard for BRAD.");
            }
            case "release" -> {
                if (drones.isEmpty()) return reply(player, "No local drone flight for " + squad);
                var drone = drones.getFirst();
                CaptureDroneEntity.releaseGroup(level,drone.getGroupUuid(),drone.getTargetUuid());
                return reply(player, squad + " containment released.");
            }
            case "hold", "follow", "tranq" -> {
                if (brads.isEmpty()) return reply(player, "Deploy a BRAD for " + squad + " first.");
                BradEntity unit = brads.getFirst();
                if (order.equals("hold")) unit.commandHold(player);
                else if (order.equals("follow")) unit.commandFollow(player);
                else return ModCommands.tranquilize(ctx.getSource(),unit.getId(),IntegerArgumentType.getInteger(ctx,"target"));
                return 1;
            }
            case "capture", "gas" -> {
                if (!drones.isEmpty()) return reply(player, squad + " is busy. Release its flight first.");
                var entity = level.getEntity(IntegerArgumentType.getInteger(ctx,"target"));
                if (!(entity instanceof LivingEntity target) || !target.isAlive() || player.distanceToSqr(target)>6400
                        || !JurassicRebornBridge.isDinosaur(target)) return reply(player,"Target unavailable.");
                if (!level.getEntitiesOfClass(CaptureDroneEntity.class,area,
                        d -> target.getUUID().equals(d.getTargetUuid())).isEmpty())
                    return reply(player,"This dinosaur already has a containment flight.");
                ContainmentControllerItem.deploySquad(level,player,target,order.equals("gas"),squad);
                return 1;
            }
            default -> { return 0; }
        }
    }
}
