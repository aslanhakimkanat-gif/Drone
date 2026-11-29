package com.example.scoutdrone;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Клиент -> сервер: куда лететь. */
public record DroneInputPayload(int entityId, float x, float y, float z, float yaw) implements CustomPayload {
    public static final CustomPayload.Id<DroneInputPayload> ID =
            new CustomPayload.Id<>(DroneMod.id("input"));

    public static final PacketCodec<RegistryByteBuf, DroneInputPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, DroneInputPayload::entityId,
            PacketCodecs.FLOAT, DroneInputPayload::x,
            PacketCodecs.FLOAT, DroneInputPayload::y,
            PacketCodecs.FLOAT, DroneInputPayload::z,
            PacketCodecs.FLOAT, DroneInputPayload::yaw,
            DroneInputPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
