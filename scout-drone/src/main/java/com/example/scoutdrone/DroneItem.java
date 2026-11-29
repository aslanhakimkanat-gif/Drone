package com.example.scoutdrone;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** ПКМ по блоку ставит дрон. */
public class DroneItem extends Item {
    public DroneItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        World world = context.getWorld();
        BlockPos pos = context.getBlockPos().offset(context.getSide());
        PlayerEntity player = context.getPlayer();
        if (!world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()) {
            return ActionResult.FAIL;
        }
        if (!world.isClient) {
            DroneEntity drone = new DroneEntity(DroneMod.DRONE_ENTITY, world);
            drone.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                    context.getPlayerYaw(), 0);
            world.spawnEntity(drone);
            context.getStack().decrementUnlessCreative(1, player);
        }
        return ActionResult.success(world.isClient);
    }
}
