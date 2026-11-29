package com.example.scoutdrone;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class DroneClient implements ClientModInitializer {
    private final Drone drone = new Drone();

    @Override
    public void onInitializeClient() {
        KeyBinding toggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.scoutdrone.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.scoutdrone"));

        RemoteItem.clientAction = () -> drone.toggle(MinecraftClient.getInstance());

        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            while (toggle.wasPressed()) {
                drone.toggle(client);
            }
            drone.tick(client);
        });

        HudRenderCallback.EVENT.register((context, tickCounter) -> {
            drone.followMouse();
            drone.drawHud(context);
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> drone.stop(client, null));
    }
}
