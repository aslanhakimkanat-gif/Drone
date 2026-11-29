package com.example.scoutdrone;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/** Рисует дрон в мире с помощью его 3D-модели предмета. */
public class DroneRenderer extends EntityRenderer<DroneEntity> {
    private final ItemRenderer itemRenderer;
    private final ItemStack stack = new ItemStack(DroneMod.DRONE);

    public DroneRenderer(EntityRendererFactory.Context context) {
        super(context);
        itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(DroneEntity drone, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light) {
        matrices.push();
        // В полёте дрон слегка покачивается.
        double bob = drone.isFlying() ? Math.sin((drone.age + tickDelta) * 0.3) * 0.03 : 0;
        matrices.translate(0, 0.25 + bob, 0);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yaw));
        itemRenderer.renderItem(stack, ModelTransformationMode.NONE, light, OverlayTexture.DEFAULT_UV,
                matrices, vertexConsumers, drone.getWorld(), drone.getId());
        matrices.pop();
        super.render(drone, yaw, tickDelta, matrices, vertexConsumers, light);
    }

    @Override
    public Identifier getTexture(DroneEntity drone) {
        return PlayerScreenHandler.BLOCK_ATLAS_TEXTURE;
    }
}
