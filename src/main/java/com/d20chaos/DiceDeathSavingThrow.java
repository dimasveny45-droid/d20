package com.d20chaos;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class DiceDeathSavingThrow {
    private DiceDeathSavingThrow() {
    }

    public static void register() {
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, damageSource, damageAmount) -> {
            if (!(entity instanceof ServerPlayer player)) {
                return true;
            }

            if (!consumeOneDie(player.getInventory())) {
                return true;
            }

            if (!(player.level() instanceof ServerLevel serverLevel)) {
                return true;
            }

            int roll = serverLevel.getRandom().nextInt(20) + 1;

            if (roll == 1) {
                announce(player, "выбросил натуральную 1! Спасбросок провален — судьба решила иначе.");
                strikeWithLightning(player, serverLevel);
                return true;
            }

            if (roll >= 2 && roll <= 9) {
                announce(player, "не прошёл спасбросок (" + roll + "). Персонаж погибает.");
                return true;
            }

            if (roll >= 10 && roll <= 19) {
                player.setHealth(1.0F);
                player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 80, 0));
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 1));
                announce(player, "успешно прошёл спасбросок (" + roll + ") и удержался на грани жизни!");
                return false;
            }

            // Натуральная 20: критический успех.
            player.setHealth(player.getMaxHealth());
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 300, 1));
            player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 300, 1));
            serverLevel.sendParticles(
                    ParticleTypes.TOTEM_OF_UNDYING,
                    player.getX(), player.getY() + 1.0D, player.getZ(),
                    80,
                    0.6D, 1.0D, 0.6D,
                    0.15D
            );
            knockBackNearbyEnemies(player, serverLevel);
            announce(player, "выбросил натуральную 20! КРИТИЧЕСКИЙ УСПЕХ — полное восстановление!");
            return false;
        });
    }

    private static boolean consumeOneDie(Inventory inventory) {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(D20Items.D20_DICE)) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }

    private static void strikeWithLightning(ServerPlayer player, ServerLevel level) {
        LightningBolt lightning = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
        if (lightning != null) {
            lightning.moveTo(player.getX(), player.getY(), player.getZ());
            level.addFreshEntity(lightning);
        }
    }

    private static void knockBackNearbyEnemies(ServerPlayer player, ServerLevel level) {
        for (LivingEntity nearby : level.getEntitiesOfClass(
                LivingEntity.class,
                player.getBoundingBox().inflate(4.0D),
                candidate -> candidate != player
                        && candidate.isAlive()
                        && (candidate instanceof Mob || candidate instanceof ServerPlayer)
                        && !candidate.isAlliedTo(player)
        )) {
            Vec3 away = nearby.position().subtract(player.position());
            double distance = away.horizontalDistance();
            if (distance < 0.001D) {
                continue;
            }

            // LivingEntity.knockback вычитает переданный вектор, поэтому направление инвертировано.
            nearby.knockback(1.6D, -away.x / distance, -away.z / distance);
        }
    }

    private static void announce(ServerPlayer player, String message) {
        player.getServer().getPlayerList().broadcastSystemMessage(
                Component.literal(player.getName().getString() + " " + message),
                false
        );
    }
}
