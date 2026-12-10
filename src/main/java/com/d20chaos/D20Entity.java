package com.d20chaos;

import com.mojang.math.Transformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class D20Entity extends ThrowableItemProjectile {
    private static final double HORIZONTAL_FRICTION = 0.78D;
    private static final double ROLLING_FRICTION = 0.985D;
    private static final double STOP_SPEED = 0.05D;
    private static final int MAX_FLIGHT_TICKS = 60;
    private static final int RESULT_DISPLAY_TICKS = 30;

    private boolean hasHitBlock;
    private boolean showingResult;
    private int flightTicks;
    private int displayTicks;
    private int resultRoll;
    private Display.TextDisplay resultDisplay;

    public D20Entity(EntityType<? extends D20Entity> entityType, Level level) {
        super(entityType, level);
    }

    public D20Entity(Level level, LivingEntity owner, ItemStack stack) {
        super(D20Entities.D20_DICE, owner, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return D20Items.D20_DICE;
    }

    @Override
    protected void onHitBlock(BlockHitResult hitResult) {
        if (level().isClientSide()) {
            return;
        }

        hasHitBlock = true;

        Vec3 velocity = getDeltaMovement();
        Direction face = hitResult.getDirection();
        Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        double dot = velocity.x * normal.x + velocity.y * normal.y + velocity.z * normal.z;
        Vec3 reflected = velocity.subtract(normal.scale(2.0D * dot));

        // Для горизонтальных поверхностей используем заданный коэффициент отскока Y.
        double bouncedY = face.getAxis() == Direction.Axis.Y
                ? -velocity.y * 0.45D
                : reflected.y;

        // Трение по X/Z применяется в момент контакта с блоком.
        setDeltaMovement(
                reflected.x * HORIZONTAL_FRICTION,
                bouncedY,
                reflected.z * HORIZONTAL_FRICTION
        );

        // Чуть выдвигаем кубик от поверхности, чтобы он не застревал внутри блока.
        Vec3 safePosition = hitResult.getLocation().add(normal.scale(0.02D));
        setPos(safePosition.x, safePosition.y, safePosition.z);
    }

    @Override
    protected void onHitEntity(EntityHitResult hitResult) {
        if (level().isClientSide()) {
            return;
        }

        Entity target = hitResult.getEntity();
        Entity thrower = getOwner();

        if (target != thrower && (target instanceof Mob || target instanceof Player)) {
            int roll = level().getRandom().nextInt(20) + 1;
            DiceEvents.trigger(
                    DiceEvents.Mode.TARGET,
                    level(),
                    target.position(),
                    thrower,
                    target,
                    roll
            );
        }

        // При попадании в сущность кубик не продолжает полёт.
        discard();
    }

    @Override
    public void tick() {
        boolean wasShowingResultAtTickStart = showingResult;
        super.tick();

        if (level().isClientSide()) {
            if (!showingResult) {
                animateRolling();
            }
            return;
        }

        if (wasShowingResultAtTickStart) {
            displayTicks++;
            if (displayTicks >= RESULT_DISPLAY_TICKS && level() instanceof ServerLevel serverLevel) {
                finishResult(serverLevel);
            }
            return;
        }

        // Результат мог быть создан обработчиком столкновения внутри super.tick().
        if (showingResult) {
            return;
        }

        flightTicks++;
        Vec3 velocity = getDeltaMovement();

        if (hasHitBlock) {
            // Небольшое постоянное замедление имитирует качение по земле.
            setDeltaMovement(
                    velocity.x * ROLLING_FRICTION,
                    velocity.y,
                    velocity.z * ROLLING_FRICTION
            );
            velocity = getDeltaMovement();

            double horizontalSpeed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
            if (horizontalSpeed < STOP_SPEED && Math.abs(velocity.y) < STOP_SPEED) {
                showResult();
                return;
            }
        }

        // Страховка: кубик всегда завершает бросок не позднее 3 секунд полёта.
        if (flightTicks >= MAX_FLIGHT_TICKS) {
            showResult();
        }
    }

    private void animateRolling() {
        Vec3 velocity = getDeltaMovement();
        double horizontalSpeed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        if (horizontalSpeed < 0.001D) {
            return;
        }

        // Скорость напрямую задаёт скорость визуального вращения кубика.
        float spin = (float) (horizontalSpeed * 90.0D);
        setYRot(getYRot() + spin);
        setXRot(getXRot() + spin * 0.7F);
    }

    private void showResult() {
        if (showingResult || !(level() instanceof ServerLevel serverLevel)) {
            return;
        }

        showingResult = true;
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        resultRoll = serverLevel.getRandom().nextInt(20) + 1;
        displayTicks = 0;

        Display.TextDisplay display = new Display.TextDisplay(EntityType.TEXT_DISPLAY, serverLevel);
        display.setPos(getX(), getY() + 0.7D, getZ());
        display.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        display.setTransformation(new Transformation(
                new Vector3f(0.0F, 0.0F, 0.0F),
                new Quaternionf(),
                new Vector3f(2.0F, 2.0F, 2.0F),
                new Quaternionf()
        ));
        display.setText(createResultText(resultRoll));
        display.setLineWidth(200);
        display.setTextOpacity((byte) 0xFF);
        display.setBackgroundColor(0x00000000);
        display.setFlags(Display.TextDisplay.FLAG_SHADOW);

        serverLevel.addFreshEntity(display);
        resultDisplay = display;

        serverLevel.playSound(
                null,
                blockPosition(),
                SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.PLAYERS,
                0.8F,
                1.0F
        );
    }

    private static Component createResultText(int roll) {
        if (roll == 1) {
            return Component.literal("1").withStyle(ChatFormatting.RED);
        }
        if (roll == 20) {
            return Component.literal("20").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        }
        return Component.literal(Integer.toString(roll)).withStyle(ChatFormatting.AQUA);
    }

    private void finishResult(ServerLevel serverLevel) {
        if (resultDisplay != null && !resultDisplay.isRemoved()) {
            resultDisplay.discard();
        }

        DiceEvents.trigger(
                DiceEvents.Mode.WORLD,
                serverLevel,
                position(),
                getOwner(),
                null,
                resultRoll
        );
        discard();
    }
}
