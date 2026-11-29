package com.example.scoutdrone;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** Пульт: ПКМ запускает дрон. Возврат обрабатывается в Drone.tick. */
public class RemoteItem extends Item {
    /** Действие задаёт клиентская часть мода, на сервере оно не вызывается. */
    public static Runnable clientAction = () -> {};

    public RemoteItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (world.isClient) {
            clientAction.run();
        }
        return TypedActionResult.success(user.getStackInHand(hand), world.isClient);
    }
}
