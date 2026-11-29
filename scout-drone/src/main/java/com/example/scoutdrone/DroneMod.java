package com.example.scoutdrone;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

public class DroneMod implements ModInitializer {
    public static final double MAX_RANGE = 64; // дальность пульта в блоках

    public static final Item REMOTE = new RemoteItem(new Item.Settings().maxCount(1));
    public static final Item CAMERA = new Item(new Item.Settings().maxCount(1));
    public static final Item DRONE = new DroneItem(new Item.Settings().maxCount(1));

    public static final EntityType<DroneEntity> DRONE_ENTITY = EntityType.Builder
            .<DroneEntity>create(DroneEntity::new, SpawnGroup.MISC)
            .dimensions(0.7f, 0.35f)
            .eyeHeight(0.2f)
            .maxTrackingRange(8)
            .trackingTickInterval(1)
            .build("drone");

    @Override
    public void onInitialize() {
        Registry.register(Registries.ENTITY_TYPE, id("drone"), DRONE_ENTITY);
        Registry.register(Registries.ITEM, id("drone"), DRONE);
        Registry.register(Registries.ITEM, id("remote"), REMOTE);
        Registry.register(Registries.ITEM, id("camera"), CAMERA);

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> {
            entries.add(DRONE);
            entries.add(REMOTE);
            entries.add(CAMERA);
        });

        PayloadTypeRegistry.playC2S().register(DroneInputPayload.ID, DroneInputPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(DroneInputPayload.ID,
                (payload, context) -> control(context.player(), payload));
    }

    /** Сервер проверяет команду с пульта и передаёт её дрону. */
    private static void control(ServerPlayerEntity player, DroneInputPayload payload) {
        Entity entity = player.getServerWorld().getEntityById(payload.entityId());
        if (!(entity instanceof DroneEntity drone) || !player.isAlive() || !player.isHolding(REMOTE)
                || player.distanceTo(drone) > MAX_RANGE + 8) {
            return;
        }
        if (!Float.isFinite(payload.x()) || !Float.isFinite(payload.y())
                || !Float.isFinite(payload.z()) || !Float.isFinite(payload.yaw())) {
            return;
        }
        drone.control(new Vec3d(payload.x(), payload.y(), payload.z()), payload.yaw());
    }

    public static Identifier id(String path) {
        return Identifier.of("scoutdrone", path);
    }
}
