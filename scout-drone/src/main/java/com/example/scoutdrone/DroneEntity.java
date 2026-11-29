package com.example.scoutdrone;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.screen.HopperScreenHandler;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class DroneEntity extends Entity {
    private static final double MAX_SPEED = 0.8;   // блоков за тик
    private static final double FALL_SPEED = 0.15; // плавная посадка без пульта
    private static final int SLOTS = 5;

    private static final TrackedData<Boolean> HAS_CAMERA =
            DataTracker.registerData(DroneEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private final SimpleInventory inventory = new SimpleInventory(SLOTS) {
        @Override
        public boolean canPlayerUse(PlayerEntity player) {
            return !DroneEntity.this.isRemoved() && player.squaredDistanceTo(DroneEntity.this) < 64;
        }
    };

    private Vec3d input = Vec3d.ZERO;
    private int controlTicks;

    // Плавное движение на клиенте
    private double targetX;
    private double targetY;
    private double targetZ;
    private float targetYaw;
    private int lerpSteps;

    public DroneEntity(EntityType<? extends DroneEntity> type, World world) {
        super(type, world);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(HAS_CAMERA, false);
    }

    public boolean hasCamera() {
        return dataTracker.get(HAS_CAMERA);
    }

    public boolean isFlying() {
        return !isOnGround();
    }

    /** Команда с пульта (на сервере). Действует несколько тиков. */
    public void control(Vec3d velocity, float yaw) {
        input = velocity.length() > MAX_SPEED ? velocity.normalize().multiply(MAX_SPEED) : velocity;
        controlTicks = 5;
        setYaw(yaw);
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) {
            if (lerpSteps > 0) {
                setPosition(getX() + (targetX - getX()) / lerpSteps,
                        getY() + (targetY - getY()) / lerpSteps,
                        getZ() + (targetZ - getZ()) / lerpSteps);
                setYaw(getYaw() + MathHelper.wrapDegrees(targetYaw - getYaw()) / lerpSteps);
                lerpSteps--;
            }
            return;
        }

        dataTracker.set(HAS_CAMERA, inventory.count(DroneMod.CAMERA) > 0);

        Vec3d velocity;
        if (controlTicks > 0) {
            controlTicks--;
            velocity = input;
        } else {
            velocity = new Vec3d(0, -FALL_SPEED, 0);
        }
        setVelocity(velocity);
        move(MovementType.SELF, velocity);
    }

    @Override
    public void updateTrackedPositionAndAngles(double x, double y, double z, float yaw, float pitch,
                                               int interpolationSteps) {
        targetX = x;
        targetY = y;
        targetZ = z;
        targetYaw = yaw;
        lerpSteps = 3;
    }

    @Override
    public boolean canHit() {
        return !isRemoved();
    }

    /** ПКМ по дрону открывает его инвентарь. */
    @Override
    public ActionResult interact(PlayerEntity player, Hand hand) {
        if (!getWorld().isClient) {
            player.openHandledScreen(new SimpleNamedScreenHandlerFactory(
                    (syncId, playerInventory, p) -> new HopperScreenHandler(syncId, playerInventory, inventory),
                    Text.literal("Инвентарь дрона")));
        }
        return ActionResult.success(getWorld().isClient);
    }

    /** Удар игрока разбирает дрон: он и содержимое выпадают. */
    @Override
    public boolean damage(DamageSource source, float amount) {
        if (getWorld().isClient || isRemoved() || !(source.getAttacker() instanceof PlayerEntity player)) {
            return false;
        }
        ItemScatterer.spawn(getWorld(), this, inventory);
        inventory.clear();
        if (!player.getAbilities().creativeMode) {
            dropItem(DroneMod.DRONE);
        }
        discard();
        return true;
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        DefaultedList<ItemStack> stacks = DefaultedList.ofSize(SLOTS, ItemStack.EMPTY);
        for (int i = 0; i < SLOTS; i++) {
            stacks.set(i, inventory.getStack(i));
        }
        Inventories.writeNbt(nbt, stacks, getWorld().getRegistryManager());
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        DefaultedList<ItemStack> stacks = DefaultedList.ofSize(SLOTS, ItemStack.EMPTY);
        Inventories.readNbt(nbt, stacks, getWorld().getRegistryManager());
        for (int i = 0; i < SLOTS; i++) {
            inventory.setStack(i, stacks.get(i));
        }
    }
}
