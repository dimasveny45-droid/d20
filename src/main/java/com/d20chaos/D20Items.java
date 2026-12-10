package com.d20chaos;

import net.fabricmc.fabric.api.itemgroup.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public final class D20Items {
    public static final ResourceKey<Item> D20_DICE_KEY =
            ResourceKey.create(Registries.ITEM, D20.id("d20_dice"));

    public static final Item D20_DICE = Registry.register(
            BuiltInRegistries.ITEM,
            D20_DICE_KEY,
            new D20DiceItem(new Item.Properties().setId(D20_DICE_KEY).stacksTo(16))
    );

    private D20Items() {
    }

    public static void initialize() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> entries.accept(D20_DICE));
    }
}
