package com.example.scoutdrone;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.Comparator;

/** Пульт на стороне клиента: подключение к дрону, полёт и камера. */
public class Drone {
    private static final double SPEED = 0.35;   // блоков за тик
    private static final double BOOST = 2.0;    // ускорение (клавиша бега)
    private static final int TAKEOFF_TICKS = 12;

    /** Дрон, которым управляем. null = пульт не подключён. */
    private DroneEntity target;
    private ClientPlayerEntity owner;
    private Input savedInput;
    private float lastHealth;
    private int takeoff;

    private boolean cameraOn;
    private Perspective savedPerspective;
    private float savedYaw;
    private float savedPitch;

    /** Клавиша R. */
    public void toggleControl(MinecraftClient client) {
        if (target != null) {
            stop(client, "Дрон идёт на посадку");
            return;
        }
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            return;
        }
        if (!player.isHolding(DroneMod.REMOTE)) {
            message(client, "Возьмите пульт в руку");
            return;
        }
        double range = DroneMod.MAX_RANGE;
        DroneEntity nearest = client.world
                .getEntitiesByClass(DroneEntity.class, player.getBoundingBox().expand(range),
                        drone -> player.distanceTo(drone) <= range)
                .stream()
                .min(Comparator.comparingDouble(player::distanceTo))
                .orElse(null);
        if (nearest == null) {
            message(client, "Рядом нет дрона");
            return;
        }

        target = nearest;
        owner = player;
        savedInput = player.input;
        lastHealth = player.getHealth();
        takeoff = TAKEOFF_TICKS;
        player.input = new Input(); // персонаж стоит, пока вы управляете дроном
        player.setSprinting(false);
        message(client, "Дрон запущен");
    }

    /** Клавиша G. */
    public void toggleCamera(MinecraftClient client) {
        if (cameraOn) {
            cameraOff(client);
        } else if (target == null) {
            message(client, "Сначала запустите дрон (R)");
        } else if (!target.hasCamera()) {
            message(client, "В дроне нет камеры. Положите её в инвентарь дрона");
        } else {
            cameraOn = true;
            savedPerspective = client.options.getPerspective();
            savedYaw = owner.getYaw();
            savedPitch = owner.getPitch();
            client.options.setPerspective(Perspective.FIRST_PERSON);
            client.setCameraEntity(target);
            followMouse();
        }
    }

    private void cameraOff(MinecraftClient client) {
        if (!cameraOn) {
            return;
        }
        cameraOn = false;
        owner.setYaw(savedYaw);
        owner.setPitch(savedPitch);
        client.options.setPerspective(savedPerspective);
        if (client.player != null) {
            client.setCameraEntity(client.player);
        }
    }

    public void stop(MinecraftClient client, String text) {
        if (target == null) {
            return;
        }
        cameraOff(client);
        owner.input = savedInput;
        target = null;
        owner = null;
        if (text != null) {
            message(client, text);
        }
    }

    public void tick(MinecraftClient client) {
        if (target == null) {
            return;
        }
        if (client.player != owner || client.world == null || target.getWorld() != client.world
                || target.isRemoved() || !owner.isAlive()) {
            stop(client, "Связь с дроном потеряна");
            return;
        }
        if (owner.getHealth() < lastHealth) {
            stop(client, "Вас атакуют! Пульт отключён");
            return;
        }
        lastHealth = owner.getHealth();
        if (!owner.isHolding(DroneMod.REMOTE)) {
            stop(client, "Пульт убран, дрон садится");
            return;
        }
        if (owner.distanceTo(target) > DroneMod.MAX_RANGE + 4) {
            stop(client, "Дрон слишком далеко");
            return;
        }
        if (cameraOn && !target.hasCamera()) {
            cameraOff(client);
        }

        GameOptions options = client.options;
        // Пока управляем дроном, персонаж ничего не бьёт и не использует.
        block(options.attackKey);
        block(options.useKey);

        int forward = axis(options.forwardKey, options.backKey);
        int side = axis(options.leftKey, options.rightKey);
        int up = axis(options.jumpKey, options.sneakKey);
        if (takeoff > 0) {
            takeoff--;
            up = 1;
        }

        double yaw = Math.toRadians(owner.getYaw());
        Vec3d move = new Vec3d(
                -Math.sin(yaw) * forward + Math.cos(yaw) * side,
                up,
                Math.cos(yaw) * forward + Math.sin(yaw) * side);
        if (move.lengthSquared() > 0) {
            double speed = SPEED * (options.sprintKey.isPressed() ? BOOST : 1);
            move = move.normalize().multiply(speed);
        }
        // Не улетаем за пределы связи.
        Vec3d next = target.getPos().add(move);
        if (next.distanceTo(owner.getPos()) > DroneMod.MAX_RANGE
                && next.distanceTo(owner.getPos()) > target.getPos().distanceTo(owner.getPos())) {
            move = Vec3d.ZERO;
        }

        ClientPlayNetworking.send(new DroneInputPayload(target.getId(),
                (float) move.x, (float) move.y, (float) move.z, owner.getYaw()));
    }

    /** При включённой камере мышь поворачивает вид дрона. */
    public void followMouse() {
        if (!cameraOn) {
            return;
        }
        float yaw = owner.getYaw();
        float pitch = owner.getPitch();
        target.setYaw(yaw);
        target.setPitch(pitch);
        target.prevYaw = yaw;
        target.prevPitch = pitch;
    }

    public void drawHud(DrawContext context) {
        if (target == null) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        int width = context.getScaledWindowWidth();
        int height = context.getScaledWindowHeight();
        int color = 0xFF40E0FF;

        if (cameraOn) {
            // Уголки видоискателя
            for (int cx : new int[] {10, width - 30}) {
                for (int cy : new int[] {10, height - 60}) {
                    int vx = cx < width / 2 ? cx : cx + 18;
                    int hy = cy < height / 2 ? cy : cy + 18;
                    context.fill(cx, hy, cx + 20, hy + 2, color);
                    context.fill(vx, cy, vx + 2, cy + 20, color);
                }
            }
        }

        int distance = (int) owner.distanceTo(target);
        String camera = !target.hasCamera() ? "камеры нет" : cameraOn ? "G: выключить камеру" : "G: камера";
        context.drawTextWithShadow(client.textRenderer,
                Text.literal("ДРОН  дальность: " + distance + " / " + (int) DroneMod.MAX_RANGE), 18, 18, color);
        context.drawTextWithShadow(client.textRenderer,
                Text.literal("R: посадить, " + camera), 18, 30, 0xFFCCCCCC);
    }

    private static void message(MinecraftClient client, String text) {
        if (client.player != null) {
            client.player.sendMessage(Text.literal(text), true);
        }
    }

    private static int axis(KeyBinding positive, KeyBinding negative) {
        return (positive.isPressed() ? 1 : 0) - (negative.isPressed() ? 1 : 0);
    }

    private static void block(KeyBinding key) {
        while (key.wasPressed()) {
            // забираем нажатие
        }
        key.setPressed(false);
    }
}
