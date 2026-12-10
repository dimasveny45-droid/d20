package com.d20chaos;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class D20DiceItem extends Item {
    public D20DiceItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // Shift + ПКМ: немедленный бросок на самого игрока.
        if (player.isShiftKeyDown()) {
            if (level instanceof ServerLevel serverLevel) {
                int roll = serverLevel.getRandom().nextInt(20) + 1;
                DiceEvents.trigger(
                        DiceEvents.Mode.SELF,
                        serverLevel,
                        player.position(),
                        player,
                        player,
                        roll
                );
                stack.consume(1, player);
                player.awardStat(Stats.ITEM_USED.get(this));
            }
            return InteractionResult.SUCCESS;
        }

        // Обычный ПКМ: физический бросок со скоростью снежка.
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.playSound(
                    null,
                    player.getX(), player.getY(), player.getZ(),
                    SoundEvents.SNOWBALL_THROW,
                    SoundSource.NEUTRAL,
                    0.5F,
                    0.9F + serverLevel.getRandom().nextFloat() * 0.2F
            );

            Projectile.spawnProjectileFromRotation(
                    D20Entity::new,
                    serverLevel,
                    stack,
                    player,
                    0.0F,
                    1.5F,
                    1.0F
            );

            stack.consume(1, player);
            player.awardStat(Stats.ITEM_USED.get(this));
        }

        return InteractionResult.SUCCESS;
    }
}
