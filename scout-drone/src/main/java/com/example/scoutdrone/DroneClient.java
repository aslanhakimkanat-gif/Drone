package com.example.scoutdrone;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class DroneClient implements ClientModInitializer {
    private final Drone drone = new Drone();

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(DroneMod.DRONE_ENTITY, DroneRenderer::new);

        KeyBinding launch = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.scoutdrone.launch", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.scoutdrone"));
        KeyBinding camera = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.scoutdrone.camera", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.scoutdrone"));

        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            while (launch.wasPressed()) {
                drone.toggleControl(client);
            }
            while (camera.wasPressed()) {
                drone.toggleCamera(client);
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
