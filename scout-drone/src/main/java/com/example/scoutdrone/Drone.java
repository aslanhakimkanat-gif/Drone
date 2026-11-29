package com.example.scoutdrone;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Камера-дрон. Персонаж в это время стоит на месте. Настройки ниже. */
public class Drone {
    private static final double SPEED = 0.45;      // блоков за тик
    private static final double BOOST = 2.0;       // ускорение (клавиша бега)
    private static final double MAX_RANGE = 64;    // дальность связи в блоках
    private static final int BATTERY_TICKS = 1200; // 60 секунд
    private static final double HALF_SIZE = 0.2;   // дрон не пролетает сквозь стены

    /** Невидимый объект только на клиенте, в мир не добавляется. null = дрон выключен. */
    private ArmorStandEntity camera;
    private ClientPlayerEntity owner;
    private Input savedInput;
    private Perspective savedPerspective;
    private float savedYaw;
    private float savedPitch;
    private float lastHealth;
    private double eyeOffset;
    private Vec3d position;
    private int battery;

    public void toggle(MinecraftClient client) {
        if (camera == null) {
            start(client);
        } else {
            stop(client, "Дрон вернулся");
        }
    }

    private void start(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || player.isSleeping() || player.hasVehicle()) {
            return;
        }
        if (!player.isOnGround()) {
            player.sendMessage(Text.literal("Встаньте на землю, чтобы запустить дрон"), true);
            return;
        }

        owner = player;
        savedInput = player.input;
        savedPerspective = client.options.getPerspective();
        savedYaw = player.getYaw();
        savedPitch = player.getPitch();
        lastHealth = player.getHealth();
        battery = BATTERY_TICKS;
        position = player.getEyePos();

        camera = new ArmorStandEntity(client.world, position.x, position.y, position.z);
        camera.setInvisible(true);
        camera.setNoGravity(true);
        eyeOffset = camera.getEyeY() - camera.getY();
        placeCamera();
        placeCamera(); // дважды: чтобы прошлая и текущая позиции совпали
        followMouse();

        player.input = new Input(); // пустое управление: персонаж не двигается
        player.setVelocity(Vec3d.ZERO);
        player.setSprinting(false);
        client.options.setPerspective(Perspective.FIRST_PERSON);
        client.setCameraEntity(camera);
        player.playSound(SoundEvents.ENTITY_BEE_LOOP, 0.6f, 1.6f);
    }

    public void stop(MinecraftClient client, String message) {
        if (camera == null) {
            return;
        }
        camera = null;
        owner.input = savedInput;
        owner.setYaw(savedYaw);
        owner.setPitch(savedPitch);
        client.options.setPerspective(savedPerspective);
        if (client.player != null) {
            client.setCameraEntity(client.player);
            if (message != null) {
                client.player.sendMessage(Text.literal(message), true);
            }
        }
        owner = null;
    }

    public void tick(MinecraftClient client) {
        if (camera == null) {
            return;
        }
        if (client.player != owner || client.world == null || camera.getWorld() != client.world
                || !owner.isAlive()) {
            stop(client, null);
            return;
        }
        if (owner.getHealth() < lastHealth) {
            stop(client, "Вас атакуют! Дрон отключён");
            return;
        }
        lastHealth = owner.getHealth();
        if (--battery <= 0) {
            stop(client, "Батарея дрона разрядилась");
            return;
        }

        GameOptions options = client.options;
        // Во время полёта нельзя бить и использовать предметы.
        block(options.attackKey);
        // ПКМ с пультом в руке возвращает дрон.
        if (block(options.useKey) && owner.isHolding(DroneMod.REMOTE)) {
            stop(client, "Дрон вернулся");
            return;
        }

        int forward = axis(options.forwardKey, options.backKey);
        int side = axis(options.leftKey, options.rightKey);
        int up = axis(options.jumpKey, options.sneakKey);

        double yaw = Math.toRadians(owner.getYaw());
        Vec3d move = new Vec3d(
                -Math.sin(yaw) * forward + Math.cos(yaw) * side,
                up,
                Math.cos(yaw) * forward + Math.sin(yaw) * side);
        if (move.lengthSquared() > 0) {
            double speed = SPEED * (options.sprintKey.isPressed() ? BOOST : 1);
            move = move.normalize().multiply(speed);
        }

        // По каждой оси отдельно, чтобы дрон скользил вдоль стен.
        tryMove(client, move.x, 0, 0);
        tryMove(client, 0, move.y, 0);
        tryMove(client, 0, 0, move.z);
        placeCamera();
    }

    private void tryMove(MinecraftClient client, double dx, double dy, double dz) {
        Vec3d next = position.add(dx, dy, dz);
        Box box = new Box(next.x - HALF_SIZE, next.y - HALF_SIZE, next.z - HALF_SIZE,
                next.x + HALF_SIZE, next.y + HALF_SIZE, next.z + HALF_SIZE);
        Vec3d home = owner.getEyePos();
        boolean inRange = next.distanceTo(home) <= MAX_RANGE
                || next.distanceTo(home) < position.distanceTo(home);
        if (inRange && client.world.isSpaceEmpty(box)) {
            position = next;
        }
    }

    /** Запоминаем прошлую позицию, чтобы картинка двигалась плавно. */
    private void placeCamera() {
        double oldX = camera.getX();
        double oldY = camera.getY();
        double oldZ = camera.getZ();
        camera.setPosition(position.x, position.y - eyeOffset, position.z);
        camera.prevX = camera.lastRenderX = oldX;
        camera.prevY = camera.lastRenderY = oldY;
        camera.prevZ = camera.lastRenderZ = oldZ;
    }

    /** Мышь поворачивает персонажа, а мы переносим этот поворот на камеру. */
    public void followMouse() {
        if (camera == null) {
            return;
        }
        float yaw = owner.getYaw();
        float pitch = owner.getPitch();
        camera.setYaw(yaw);
        camera.setPitch(pitch);
        camera.prevYaw = yaw;
        camera.prevPitch = pitch;
        camera.headYaw = yaw;
        camera.prevHeadYaw = yaw;
    }

    public void drawHud(DrawContext context) {
        if (camera == null) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        int width = context.getScaledWindowWidth();
        int height = context.getScaledWindowHeight();
        int color = 0xFF40E0FF;

        // Уголки видоискателя
        for (int cx : new int[] {10, width - 30}) {
            for (int cy : new int[] {10, height - 60}) {
                int vx = cx < width / 2 ? cx : cx + 18;
                int hy = cy < height / 2 ? cy : cy + 18;
                context.fill(cx, hy, cx + 20, hy + 2, color);
                context.fill(vx, cy, vx + 2, cy + 20, color);
            }
        }

        int seconds = (battery + 19) / 20;
        int distance = (int) position.distanceTo(owner.getEyePos());
        context.drawTextWithShadow(client.textRenderer,
                Text.literal("ДРОН  батарея: " + seconds + " с"), 18, 18,
                seconds <= 10 ? 0xFFFF5050 : color);
        context.drawTextWithShadow(client.textRenderer,
                Text.literal("Дальность: " + distance + " / " + (int) MAX_RANGE), 18, 30, color);
        context.drawTextWithShadow(client.textRenderer,
                Text.literal("Пробел вверх, Shift вниз, G или пульт: назад"), 18, 42, 0xFFCCCCCC);
    }

    private static int axis(KeyBinding positive, KeyBinding negative) {
        return (positive.isPressed() ? 1 : 0) - (negative.isPressed() ? 1 : 0);
    }

    /** Отменяет действие клавиши. Возвращает true, если её только что нажали. */
    private static boolean block(KeyBinding key) {
        boolean pressed = false;
        while (key.wasPressed()) {
            pressed = true;
        }
        key.setPressed(false);
        return pressed;
    }
}
