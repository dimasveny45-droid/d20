package com.d20chaos;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class D20Entities {
    public static final ResourceKey<EntityType<?>> D20_DICE_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, D20.id("d20_dice"));

    public static final EntityType<D20Entity> D20_DICE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            D20_DICE_KEY,
            EntityType.Builder.<D20Entity>of(D20Entity::new, MobCategory.MISC)
                    .sized(0.35F, 0.35F)
                    .clientTrackingRange(6)
                    .updateInterval(2)
                    .build(D20_DICE_KEY)
    );

    private D20Entities() {
    }

    public static void initialize() {
    }
}
