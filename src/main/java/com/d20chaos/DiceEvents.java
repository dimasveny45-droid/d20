package com.d20chaos;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.EnchantmentInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Таблица случайных событий D20.
 * Все игровые изменения выполняются только на серверном мире.
 */
public final class DiceEvents {
    private DiceEvents() {
    }

    public enum Mode {
        SELF,
        TARGET,
        WORLD
    }

    private static final String[] ADJECTIVES = {
            "Бешеный", "Подозрительный", "Святой", "Токсичный", "Чёткий",
            "Проклятый", "Легендарный", "Случайный", "Хитрый", "Эпичный"
    };

    private static final String[] MOB_NAMES = {
            "Олег", "Налоговый инспектор", "Свидетель", "Кредитор", "Бобёр",
            "Дед", "Сын маминой подруги", "Бухгалтер", "Стажёр", "Босс качалки"
    };

    private static final String[] REACTIONS_ON_ONE = {
            "Ну ты и везунчик наоборот...",
            "Судьба сказала: не сегодня!",
            "Полный провал!"
    };

    private static final String[] REACTIONS_ON_TWENTY = {
            "НЕВЕРОЯТНОЕ ВЕЗЕНИЕ!",
            "БОГИ РАНДОМА В ШОКЕ!",
            "ДЖЕКПОТ!"
    };

    private static final String[] NORMAL_REACTIONS = {
            "Рандом покрутил усы.",
            "Сервер задумался и одобрил.",
            "Это было подозрительно красиво.",
            "Судьба нажала кнопку «рандом»."
    };

    private static final String[] LOOT_NAMES = {
            "Палка-выручалка", "Карась возмездия", "Лопата судьбы",
            "Артефакт сомнительного происхождения", "Талисман великого пикселя",
            "Реликвия последнего дедлайна", "Амулет уверенного клика"
    };

    private static final String[] SAFE_ENCHANTMENT_IDS = {
            "protection", "fire_protection", "blast_protection", "projectile_protection",
            "feather_falling", "respiration", "aqua_affinity", "unbreaking", "mending",
            "depth_strider", "frost_walker", "swift_sneak", "soul_speed", "efficiency",
            "silk_touch", "fortune"
    };

    private static final Set<String> UNSAFE_ENTITY_PATHS = Set.of(
            "ender_dragon", "wither", "warden"
    );

    private static final Set<String> UNSAFE_BLOCK_PATHS = Set.of(
            "bedrock", "barrier", "command_block", "chain_command_block",
            "repeating_command_block", "end_portal", "end_gateway", "nether_portal",
            "structure_block", "structure_void", "jigsaw", "tnt"
    );

    private static final Set<String> NEGATIVE_EFFECT_PATHS = Set.of(
            "slowness", "mining_fatigue", "instant_damage", "nausea", "blindness",
            "hunger", "weakness", "poison", "wither", "levitation", "darkness",
            "bad_omen", "trial_omen", "raid_omen", "infested", "oozing", "weaving",
            "wind_charged"
    );

    /**
     * Сигнатура подтверждена по D20DiceItem.java и D20Entity.java из архива.
     */
    public static void trigger(Mode mode, Level level, Vec3 pos,
                               Entity thrower, Entity target, int roll) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        if (mode == null || pos == null) {
            return;
        }

        int safeRoll = Math.max(1, Math.min(20, roll));
        String eventDescription;

        switch (mode) {
            case SELF -> eventDescription = handleSelf(serverLevel, pos, thrower, target, safeRoll);
            case TARGET -> eventDescription = handleTarget(serverLevel, pos, thrower, target, safeRoll);
            case WORLD -> eventDescription = handleWorld(serverLevel, pos, thrower, safeRoll);
            default -> eventDescription = "Кубик выпал из матрицы реальности.";
        }

        broadcastRoll(serverLevel, pos, thrower, safeRoll, eventDescription, mode);
    }

    // ---------------------------------------------------------------------
    // SELF: событие применяется к самому бросившему игроку.
    // ---------------------------------------------------------------------

    private static String handleSelf(ServerLevel level, Vec3 pos,
                                     Entity thrower, Entity target, int roll) {
        LivingEntity self = target instanceof LivingEntity living
                ? living
                : (thrower instanceof LivingEntity living ? living : null);

        if (self == null) {
            return "Но героя рядом не оказалось. Кубик сыграл сам с собой.";
        }

        RandomSource random = level.getRandom();

        if (roll == 1) {
            addEffect(self, "blindness", 120, 0);
            addEffect(self, "nausea", 120, 0);
            self.setDeltaMovement(self.getDeltaMovement().x, 2.4D, self.getDeltaMovement().z);
            spawnSmallMobPack(level, self.position(), "silverfish", 5);
            return "Критический фейл: ослепление, головокружение и пять чешуйниц-комментаторов!";
        }

        if (roll <= 8) {
            switch (random.nextInt(4)) {
                case 0 -> {
                    Entity boat = createEntity(level, "oak_boat");
                    if (boat != null) {
                        boat.moveTo(self.getX(), self.getY(), self.getZ(), self.getYRot(), 0.0F);
                        if (level.addFreshEntity(boat)) {
                            self.startRiding(boat, true);
                        }
                    }
                    addEffect(self, "levitation", 100, 2);
                    return "Премиум-такси прибыло: лодка на суше и левитация III. Логика вышла из чата.";
                }
                case 1 -> {
                    int x = floorBlockCoordinate(self.getX() + random.nextInt(-500, 501));
                    int z = floorBlockCoordinate(self.getZ() + random.nextInt(-500, 501));
                    int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    self.teleportTo(x + 0.5D, surfaceY + 45.0D, z + 0.5D);
                    addEffect(self, "slow_falling", 80, 0);
                    return "Экспресс-телепорт: координаты обновлены, земля теперь где-то далеко внизу.";
                }
                case 2 -> {
                    randomBuffCocktail(self);
                    return "Коктейль баффов смешан без рецепта. Не спрашивай состав.";
                }
                default -> {
                    if (self instanceof net.minecraft.world.entity.player.Player player) {
                        ItemStack consolation = new ItemStack(Items.ROTTEN_FLESH);
                        consolation.set(DataComponents.CUSTOM_NAME,
                                Component.literal("Утешительный приз").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                        player.setItemInHand(InteractionHand.OFF_HAND, consolation);
                    } else {
                        spawnItem(level, self.position(), new ItemStack(Items.ROTTEN_FLESH));
                    }
                    return "Утешительный приз получен. Коллекция мусора пополнена.";
                }
            }
        }

        if (roll <= 14) {
            if (random.nextBoolean()) {
                dropRandomEnchantedLoot(level, self.position());
                addEffect(self, "speed", 600, 3);
                addEffect(self, "jump_boost", 600, 3);
                return "Выпал странный артефакт, а ноги перешли в режим турбо.";
            }

            if (self instanceof net.minecraft.world.entity.player.Player player) {
                ItemStack offhand = player.getOffhandItem();
                if (!offhand.isEmpty()) {
                    spawnItem(level, player.position(), offhand.copy());
                    return "Левая рука обнаружила функцию копирования. Предмет продублирован.";
                }
            }

            dropRandomEnchantedLoot(level, self.position());
            addEffect(self, "speed", 600, 3);
            addEffect(self, "jump_boost", 600, 3);
            return "Случайный лут и турбо-режим. Баланс покинул сервер.";
        }

        if (roll <= 19) {
            switch (random.nextInt(3)) {
                case 0 -> {
                    spawnTreasureDrop(level, self.position());
                    return "Дождь сокровищ! Инвентарь просит дополнительную страницу.";
                }
                case 1 -> {
                    self.setHealth(self.getMaxHealth());
                    addEffect(self, "absorption", 1200, 1);
                    level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                            self.getX(), self.getY() + 1.0D, self.getZ(),
                            35, 0.6D, 0.9D, 0.6D, 0.15D);
                    return "Полное восстановление и золотые сердца. Персонаж на гарантии.";
                }
                default -> {
                    addEffect(self, "regeneration", 1200, 1);
                    addEffect(self, "haste", 1200, 2);
                    addEffect(self, "strength", 1200, 1);
                    return "Три мощных баффа на минуту. Теперь даже шахта боится тебя.";
                }
            }
        }

        spawnTreasureDrop(level, self.position());
        dropRandomEnchantedLoot(level, self.position());
        spawnChimeraMob(level, self.position());
        spawnItem(level, self.position(), new ItemStack(Items.TOTEM_OF_UNDYING));
        spawnItem(level, self.position(), new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
        if (self instanceof net.minecraft.world.entity.player.Player player) {
            player.giveExperienceLevels(10);
        }
        return "D20 БИНГО: сокровища, артефакт, химера, тотем, яблоко и +10 уровней!";
    }

    // ---------------------------------------------------------------------
    // TARGET: событие применяется к сущности, в которую попал кубик.
    // ---------------------------------------------------------------------

    private static String handleTarget(ServerLevel level, Vec3 pos,
                                       Entity thrower, Entity target, int roll) {
        if (!(target instanceof LivingEntity victim)) {
            return "Цель не распознана. Кубик оставил ей загадочный взгляд.";
        }

        RandomSource random = level.getRandom();

        if (roll == 1) {
            victim.setHealth(victim.getMaxHealth());
            addEffect(victim, "strength", 600, 1);

            if (thrower instanceof LivingEntity throwerLiving) {
                throwerLiving.setDeltaMovement(
                        throwerLiving.getDeltaMovement().x,
                        2.2D,
                        throwerLiving.getDeltaMovement().z
                );
                addEffect(throwerLiving, "blindness", 100, 0);
            }
            return "Промах судьбы: цель полностью исцелена и получила Силу II, а бросивший взлетел.";
        }

        if (roll <= 8) {
            if (random.nextBoolean()) {
                float healAmount = 5.0F + random.nextInt(21);
                victim.heal(healAmount);
                level.sendParticles(ParticleTypes.HEART,
                        victim.getX(), victim.getY() + 1.0D, victim.getZ(),
                        12, 0.5D, 0.6D, 0.5D, 0.05D);
                return "Цель получила лечение на " + (int) healAmount + " HP. Кубик внезапно стал доктором.";
            }

            randomBuffCocktail(victim);
            ItemStack sillyHelmet = new ItemStack(random.nextBoolean()
                    ? Items.CARVED_PUMPKIN
                    : Items.ANVIL);
            victim.setItemSlot(EquipmentSlot.HEAD, sillyHelmet);
            return "Цель получила коктейль эффектов и странный головной убор. Модный приговор вынесен.";
        }

        if (roll <= 14) {
            if (!(victim instanceof net.minecraft.world.entity.player.Player)
                    && random.nextBoolean()) {
                spawnChimeraMob(level, victim.position());
                victim.discard();
                return "Цель заменена башней из случайных мобов. Старый состав распущен.";
            }

            if (victim instanceof net.minecraft.world.entity.player.Player) {
                int damage = 5 + random.nextInt(21);
                victim.hurtServer(level, level.damageSources().generic(), damage);
                victim.igniteForTicks(80);
                return "Цель получила " + damage + " урона и временный режим гриля.";
            }

            teleportAround(level, victim, 250);
            return "Цель отправлена в незапланированное путешествие на 250 блоков.";
        }

        if (roll <= 19) {
            spawnLightning(level, victim.position(), thrower);
            float damage = 30.0F + random.nextInt(21);
            victim.hurtServer(level, level.damageSources().generic(), damage);
            pushAway(victim, thrower, pos, 2.2D, 0.9D);
            spawnItem(level, victim.position(), new ItemStack(Items.EMERALD, 3 + random.nextInt(4)));
            dropRandomEnchantedLoot(level, victim.position());
            level.sendParticles(ParticleTypes.CRIT,
                    victim.getX(), victim.getY() + 1.0D, victim.getZ(),
                    24, 0.7D, 0.8D, 0.7D, 0.2D);
            return "Молния, " + (int) damage + " урона, мощный отброс и изумруды. Сцена достойна повтора.";
        }

        victim.hurtServer(level, level.damageSources().generic(), 100.0F);
        spawnLightning(level, victim.position(), thrower);
        spawnLightning(level, victim.position().add(1.5D, 0.0D, 0.0D), thrower);
        spawnLightning(level, victim.position().add(-1.5D, 0.0D, 0.0D), thrower);
        pushAway(victim, thrower, pos, 3.2D, 1.1D);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                victim.getX(), victim.getY() + 1.0D, victim.getZ(),
                55, 0.8D, 1.0D, 0.8D, 0.2D);
        spawnTreasureDrop(level, victim.position());
        return "АННИГИЛЯЦИЯ D20: 100 урона, три молнии, тотемные частицы и сундук сокровищ!";
    }

    // ---------------------------------------------------------------------
    // WORLD: событие применяется к месту броска и ближайшим игрокам.
    // ---------------------------------------------------------------------

    private static String handleWorld(ServerLevel level, Vec3 pos, Entity thrower, int roll) {
        RandomSource random = level.getRandom();

        if (roll == 1) {
            spawnGiantSlimeOnBat(level, pos);
            spawnAnvilRain(level, pos, 15);
            for (ServerPlayer player : playersNear(level, pos, 24.0D)) {
                addEffect(player, "blindness", 160, 0);
            }
            return "Налоговая инспекция прибыла на гигантском слизне. Сверху идёт дождь из наковален.";
        }

        if (roll <= 9) {
            switch (random.nextInt(4)) {
                case 0 -> {
                    spawnChimeraMob(level, pos);
                    return "Из портала рандома вышла химера. У неё явно нет плана на день.";
                }
                case 1 -> {
                    chaosTerraform(level, pos);
                    return "Ландшафт обновлён до версии «что вообще происходит».";
                }
                case 2 -> {
                    spawnChickenRain(level, pos, 20);
                    return "Двадцать куриц, молния и аромат жареного пикселя.";
                }
                default -> {
                    spawnRabbitSquad(level, pos, 10);
                    return "Десять кроликов высадились на карту. Один получил титул мини-босса.";
                }
            }
        }

        if (roll <= 15) {
            dropRandomEnchantedLoot(level, pos);
            chaosTerraform(level, pos);
            for (ServerPlayer player : playersNear(level, pos, 15.0D)) {
                randomBuffCocktail(player);
            }
            return "Артефакт, перестройка ландшафта и бафф-коктейль для зрителей. Патчноуты не успевают.";
        }

        if (roll <= 19) {
            spawnTreasureDrop(level, pos);
            spawnFriendlyGolem(level, pos);
            for (ServerPlayer player : playersNear(level, pos, 24.0D)) {
                addEffect(player, "regeneration", 2400, 1);
                addEffect(player, "luck", 2400, 2);
            }
            return "Щедрый режим: сокровища, железный телохранитель и Регенерация с Удачей III.";
        }

        spawnTreasureDrop(level, pos);
        dropRandomEnchantedLoot(level, pos);
        spawnChimeraMob(level, pos);
        spawnItem(level, pos, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
        spawnItem(level, pos, new ItemStack(Items.TOTEM_OF_UNDYING));
        spawnFirework(level, pos.add(0.0D, 1.0D, 0.0D), 0xFF3B30, 0xFFD60A);
        spawnFirework(level, pos.add(1.5D, 1.0D, 0.0D), 0x34C759, 0x5E5CE6);
        spawnFirework(level, pos.add(-1.5D, 1.0D, 0.0D), 0x0A84FF, 0xFF2D55);
        spawnFirework(level, pos.add(0.0D, 1.0D, 1.5D), 0xBF5AF2, 0x64D2FF);
        spawnFirework(level, pos.add(0.0D, 1.0D, -1.5D), 0xFF9F0A, 0x30D158);
        return "БИНГО! Тройное комбо, тотем, зачарованное яблоко и пять салютов. Сервер сияет!";
    }

    // ---------------------------------------------------------------------
    // Конструктор 1: башня из случайных мобов.
    // ---------------------------------------------------------------------

    public static void spawnChimeraMob(ServerLevel level, Vec3 pos) {
        List<EntityType<?>> mobTypes = BuiltInRegistries.ENTITY_TYPE.stream()
                .filter(type -> Mob.class.isAssignableFrom(type.getBaseClass()))
                .filter(DiceEvents::isSafeEntityType)
                .toList();

        if (mobTypes.isEmpty()) {
            return;
        }

        RandomSource random = level.getRandom();
        int count = 2 + random.nextInt(2);
        Mob previous = null;
        Mob top = null;

        for (int i = 0; i < count; i++) {
            EntityType<?> type = mobTypes.get(random.nextInt(mobTypes.size()));
            Entity created = type.create(level, EntitySpawnReason.TRIGGERED);
            if (!(created instanceof Mob mob)) {
                continue;
            }

            mob.moveTo(pos.x, pos.y + 0.15D + i * 0.15D, pos.z,
                    random.nextFloat() * 360.0F, 0.0F);
            if (!level.addFreshEntity(mob)) {
                mob.discard();
                continue;
            }

            if (previous != null) {
                mob.startRiding(previous, true);
            }
            previous = mob;
            top = mob;
        }

        if (top == null) {
            return;
        }

        String customName = pick(random, ADJECTIVES) + " " + pick(random, MOB_NAMES);
        top.setCustomName(Component.literal(customName).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        top.setCustomNameVisible(true);

        List<Item> headItems = safeLootItems();
        if (!headItems.isEmpty()) {
            Item hat = headItems.get(random.nextInt(headItems.size()));
            top.setItemSlot(EquipmentSlot.HEAD, new ItemStack(hat));
        }

        String[] chimeraEffects = {
                "speed", "jump_boost", "glowing", "fire_resistance"
        };
        String chosenEffect = pick(random, chimeraEffects);
        int effectLevel = (chosenEffect.equals("speed") || chosenEffect.equals("jump_boost")) ? 2 : 0;
        addEffect(top, chosenEffect, 20 * 30, effectLevel);

        level.sendParticles(ParticleTypes.POOF,
                pos.x, pos.y + 1.0D, pos.z, 18,
                0.5D, 0.8D, 0.5D, 0.08D);
    }

    // ---------------------------------------------------------------------
    // Конструктор 2: зачарованный небоевой предмет.
    // Боевые предметы и оружейные зачарования намеренно исключены.
    // ---------------------------------------------------------------------

    public static void dropRandomEnchantedLoot(ServerLevel level, Vec3 pos) {
        RandomSource random = level.getRandom();
        List<Item> itemCandidates = safeLootItems();
        List<Holder.Reference<Enchantment>> enchantments = safeEnchantments();

        ItemStack stack;
        if (itemCandidates.isEmpty()) {
            stack = new ItemStack(Items.DIAMOND_CHESTPLATE);
        } else {
            Item item = itemCandidates.get(random.nextInt(itemCandidates.size()));
            stack = new ItemStack(item);
        }

        int enchantmentCount = 2 + random.nextInt(3);
        List<Holder.Reference<Enchantment>> available = new ArrayList<>(enchantments);
        int actualCount = Math.min(enchantmentCount, available.size());

        for (int i = 0; i < actualCount; i++) {
            Holder.Reference<Enchantment> enchantment = available.remove(random.nextInt(available.size()));
            stack.enchant(enchantment, 5 + random.nextInt(11));
        }

        stack.set(DataComponents.CUSTOM_NAME,
                Component.literal(pick(random, LOOT_NAMES))
                        .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));

        spawnItem(level, pos, stack);
    }

    // ---------------------------------------------------------------------
    // Конструктор 3: безопасная случайная перестройка участка.
    // ---------------------------------------------------------------------

    public static void chaosTerraform(ServerLevel level, Vec3 pos) {
        List<Block> safeBlocks = BuiltInRegistries.BLOCK.stream()
                .filter(DiceEvents::isSafeSolidBlock)
                .toList();

        if (safeBlocks.isEmpty()) {
            return;
        }

        RandomSource random = level.getRandom();
        Block first = safeBlocks.get(random.nextInt(safeBlocks.size()));
        Block second = safeBlocks.get(random.nextInt(safeBlocks.size()));
        BlockPos origin = BlockPos.containing(pos);

        Block[] funnyBlocks = {
                Blocks.MELON, Blocks.CAKE, Blocks.SPONGE, Blocks.GOLD_BLOCK
        };

        int changed = 0;
        int attempts = 0;
        while (changed < 36 && attempts < 120) {
            attempts++;
            int dx = random.nextInt(-4, 5);
            int dy = random.nextInt(-2, 3);
            int dz = random.nextInt(-4, 5);

            if (dx * dx + dy * dy + dz * dz > 20) {
                continue;
            }

            BlockPos blockPos = origin.offset(dx, dy, dz);
            if (!level.isInWorldBounds(blockPos) || !level.isLoaded(blockPos)) {
                continue;
            }

            BlockState current = level.getBlockState(blockPos);
            if (current.isAir() || !current.blocksMotion()
                    || !isSafeBlock(current.getBlock())
                    || level.getBlockEntity(blockPos) != null) {
                continue;
            }

            Block replacement;
            if (random.nextInt(100) < 18) {
                replacement = funnyBlocks[random.nextInt(funnyBlocks.length)];
            } else {
                replacement = random.nextBoolean() ? first : second;
            }

            if (isSafeBlock(replacement)) {
                level.setBlock(blockPos, replacement.defaultBlockState(), 3);
                changed++;
            }
        }

        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                pos.x, pos.y + 0.5D, pos.z,
                28, 4.0D, 2.0D, 4.0D, 0.1D);
    }

    // ---------------------------------------------------------------------
    // Конструктор 4: щедрый лут и пара разноцветных фейерверков.
    // ---------------------------------------------------------------------

    public static void spawnTreasureDrop(ServerLevel level, Vec3 pos) {
        RandomSource random = level.getRandom();

        spawnItem(level, pos, new ItemStack(Items.DIAMOND, 2 + random.nextInt(7)));
        Item netherite = random.nextBoolean() ? Items.NETHERITE_SCRAP : Items.NETHERITE_INGOT;
        spawnItem(level, pos, new ItemStack(netherite, 1 + (random.nextInt(4) == 0 ? 1 : 0)));
        spawnItem(level, pos, new ItemStack(Items.GOLDEN_APPLE, 1 + random.nextInt(3)));
        spawnItem(level, pos, new ItemStack(Items.EXPERIENCE_BOTTLE, 15));
        spawnItem(level, pos, new ItemStack(Items.EMERALD, 2 + random.nextInt(7)));

        List<Holder.Reference<Enchantment>> enchantments = safeEnchantments();
        if (!enchantments.isEmpty()) {
            Holder.Reference<Enchantment> enchantment = enchantments.get(random.nextInt(enchantments.size()));
            ItemStack book = EnchantmentHelper.createBook(
                    new EnchantmentInstance(enchantment, 5 + random.nextInt(11)));
            book.set(DataComponents.CUSTOM_NAME,
                    Component.literal("Книга внезапной мудрости")
                            .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            spawnItem(level, pos, book);
        }

        spawnFirework(level, pos.add(-0.7D, 1.0D, 0.0D), 0xFF2D55, 0xFFD60A);
        spawnFirework(level, pos.add(0.7D, 1.0D, 0.0D), 0x0A84FF, 0x30D158);
    }

    // ---------------------------------------------------------------------
    // Конструктор 5: 2–4 случайных положительных эффекта.
    // ---------------------------------------------------------------------

    public static void randomBuffCocktail(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }

        List<Holder.Reference<MobEffect>> effects = BuiltInRegistries.MOB_EFFECT.listElements()
                .filter(DiceEvents::isPositiveEffect)
                .toList();

        if (effects.isEmpty()) {
            addEffect(entity, "speed", 200, 0);
            return;
        }

        RandomSource random = level.getRandom();
        List<Holder.Reference<MobEffect>> available = new ArrayList<>(effects);
        int count = Math.min(2 + random.nextInt(3), available.size());

        for (int i = 0; i < count; i++) {
            Holder.Reference<MobEffect> effect = available.remove(random.nextInt(available.size()));
            int duration = (8 + random.nextInt(18)) * 20;
            int amplifier = random.nextInt(5);
            entity.addEffect(new MobEffectInstance(effect, duration, amplifier));
        }
    }

    // ---------------------------------------------------------------------
    // Вспомогательные методы.
    // ---------------------------------------------------------------------

    private static void broadcastRoll(ServerLevel level, Vec3 pos, Entity thrower,
                                      int roll, String eventDescription, Mode mode) {
        RandomSource random = level.getRandom();
        String reaction;
        if (roll == 1) {
            reaction = pick(random, REACTIONS_ON_ONE);
        } else if (roll == 20) {
            reaction = pick(random, REACTIONS_ON_TWENTY);
        } else {
            reaction = pick(random, NORMAL_REACTIONS);
        }

        String nickname = thrower == null ? "Неизвестный герой" : thrower.getName().getString();
        ChatFormatting modeColor = switch (mode) {
            case SELF -> ChatFormatting.AQUA;
            case TARGET -> ChatFormatting.RED;
            case WORLD -> ChatFormatting.LIGHT_PURPLE;
        };

        Component message = Component.literal("[" + nickname + "] ")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("крутанул D20 -> выпало ")
                        .withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(Integer.toString(roll) + "! ")
                        .withStyle(roll == 1 ? ChatFormatting.RED
                                : roll == 20 ? ChatFormatting.GOLD : ChatFormatting.GREEN,
                                ChatFormatting.BOLD))
                .append(Component.literal(reaction + " ")
                        .withStyle(modeColor, ChatFormatting.BOLD))
                .append(Component.literal(eventDescription)
                        .withStyle(ChatFormatting.WHITE));

        for (ServerPlayer player : playersNear(level, pos, 15.0D)) {
            player.sendSystemMessage(message);
        }
    }

    private static List<ServerPlayer> playersNear(ServerLevel level, Vec3 pos, double radius) {
        double radiusSquared = radius * radius;
        return level.getPlayers(player ->
                player.distanceToSqr(pos.x, pos.y, pos.z) <= radiusSquared);
    }

    private static void addEffect(LivingEntity entity, String effectPath,
                                  int durationTicks, int amplifier) {
        Holder<MobEffect> holder = BuiltInRegistries.MOB_EFFECT
                .get(Identifier.fromNamespaceAndPath("minecraft", effectPath))
                .orElse(null);
        if (holder != null) {
            entity.addEffect(new MobEffectInstance(holder, durationTicks, amplifier));
        }
    }

    private static boolean isPositiveEffect(Holder.Reference<MobEffect> effect) {
        Identifier id = effect.key().location();
        return !NEGATIVE_EFFECT_PATHS.contains(id.getPath());
    }

    private static List<Holder.Reference<Enchantment>> safeEnchantments() {
        Set<String> allowed = Set.of(SAFE_ENCHANTMENT_IDS);
        return BuiltInRegistries.ENCHANTMENT.listElements()
                .filter(holder -> allowed.contains(holder.key().location().getPath()))
                .toList();
    }

    private static List<Item> safeLootItems() {
        return BuiltInRegistries.ITEM.listElements()
                .filter(holder -> isSafeLootItem(holder.value()))
                .map(Holder.Reference::value)
                .toList();
    }

    private static boolean isSafeLootItem(Item item) {
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        if (id == null) {
            return false;
        }

        String path = id.getPath();
        return !path.contains("sword")
                && !path.endsWith("_axe")
                && !path.endsWith("_pickaxe")
                && !path.endsWith("_shovel")
                && !path.endsWith("_hoe")
                && !path.contains("_spear")
                && !path.contains("trident")
                && !path.contains("bow")
                && !path.contains("crossbow")
                && !path.equals("mace")
                && !path.endsWith("_arrow")
                && !path.contains("spawn_egg")
                && !path.contains("tnt")
                && !UNSAFE_BLOCK_PATHS.contains(path)
                && !path.contains("portal")
                && !path.contains("command_block");
    }

    private static boolean isSafeEntityType(EntityType<?> type) {
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        return id != null && !UNSAFE_ENTITY_PATHS.contains(id.getPath());
    }

    private static boolean isSafeSolidBlock(Block block) {
        return isSafeBlock(block) && block.defaultBlockState().blocksMotion();
    }

    private static boolean isSafeBlock(Block block) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(block);
        if (id == null) {
            return false;
        }

        String path = id.getPath();
        return !UNSAFE_BLOCK_PATHS.contains(path)
                && !path.contains("portal")
                && !path.contains("command_block")
                && !path.equals("tnt");
    }

    private static Entity createEntity(ServerLevel level, String path) {
        Holder.Reference<EntityType<?>> holder = BuiltInRegistries.ENTITY_TYPE
                .get(Identifier.fromNamespaceAndPath("minecraft", path))
                .orElse(null);
        return holder == null ? null : holder.value().create(level, EntitySpawnReason.TRIGGERED);
    }

    private static void spawnSmallMobPack(ServerLevel level, Vec3 pos, String entityId, int count) {
        RandomSource random = level.getRandom();
        for (int i = 0; i < count; i++) {
            Entity entity = createEntity(level, entityId);
            if (entity instanceof Mob mob) {
                double angle = random.nextDouble() * Math.PI * 2.0D;
                mob.moveTo(pos.x + Math.cos(angle) * 1.8D,
                        pos.y + 0.2D,
                        pos.z + Math.sin(angle) * 1.8D,
                        random.nextFloat() * 360.0F, 0.0F);
                level.addFreshEntity(mob);
            }
        }
    }

    private static void spawnItem(ServerLevel level, Vec3 pos, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }

        RandomSource random = level.getRandom();
        ItemEntity itemEntity = new ItemEntity(
                level, pos.x, pos.y + 0.35D, pos.z, stack);
        itemEntity.setDeltaMovement(
                (random.nextDouble() - 0.5D) * 0.18D,
                0.18D + random.nextDouble() * 0.12D,
                (random.nextDouble() - 0.5D) * 0.18D);
        level.addFreshEntity(itemEntity);
    }

    private static void spawnFirework(ServerLevel level, Vec3 pos, int colorA, int colorB) {
        FireworkExplosion explosion = new FireworkExplosion(
                FireworkExplosion.Shape.BURST,
                IntList.of(colorA, colorB),
                IntList.of(0xFFFFFF),
                true,
                true
        );
        level.createFireworks(pos.x, pos.y, pos.z,
                0.0D, 0.18D, 0.0D,
                List.of(explosion), true);
    }

    private static void spawnLightning(ServerLevel level, Vec3 pos, Entity thrower) {
        Entity entity = createEntity(level, "lightning_bolt");
        if (entity instanceof LightningBolt bolt) {
            bolt.setPos(pos.x, pos.y, pos.z);
            if (thrower instanceof ServerPlayer serverPlayer) {
                bolt.setCause(serverPlayer);
            }
            level.addFreshEntity(bolt);
        }
    }

    private static void pushAway(LivingEntity victim, Entity thrower, Vec3 center,
                                 double horizontalPower, double verticalPower) {
        Vec3 direction;
        if (thrower != null && thrower != victim) {
            direction = victim.position().subtract(thrower.position());
        } else {
            direction = victim.position().subtract(center);
        }

        direction = new Vec3(direction.x, 0.0D, direction.z);
        if (direction.lengthSqr() < 1.0E-5D) {
            direction = new Vec3(1.0D, 0.0D, 0.0D);
        }
        direction = direction.normalize();
        victim.setDeltaMovement(victim.getDeltaMovement().add(
                direction.x * horizontalPower,
                verticalPower,
                direction.z * horizontalPower));
    }

    private static void teleportAround(ServerLevel level, Entity entity, int distance) {
        RandomSource random = level.getRandom();
        double angle = random.nextDouble() * Math.PI * 2.0D;
        int x = floorBlockCoordinate(entity.getX() + Math.cos(angle) * distance);
        int z = floorBlockCoordinate(entity.getZ() + Math.sin(angle) * distance);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 2;
        entity.teleportTo(x + 0.5D, y, z + 0.5D);
    }

    private static void spawnGiantSlimeOnBat(ServerLevel level, Vec3 pos) {
        Entity batEntity = createEntity(level, "bat");
        Entity slimeEntity = createEntity(level, "slime");
        if (!(batEntity instanceof Mob bat) || !(slimeEntity instanceof Slime slime)) {
            if (batEntity != null) batEntity.discard();
            if (slimeEntity != null) slimeEntity.discard();
            return;
        }

        bat.moveTo(pos.x, pos.y + 0.5D, pos.z, 0.0F, 0.0F);
        slime.moveTo(pos.x, pos.y + 1.5D, pos.z, 0.0F, 0.0F);
        slime.setSize(8, true);
        slime.setCustomName(Component.literal("Налоговая инспекция")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        slime.setCustomNameVisible(true);

        level.addFreshEntity(bat);
        level.addFreshEntity(slime);
        slime.startRiding(bat, true);
    }

    private static void spawnAnvilRain(ServerLevel level, Vec3 pos, int count) {
        RandomSource random = level.getRandom();
        BlockPos origin = BlockPos.containing(pos);
        for (int i = 0; i < count; i++) {
            int dx = random.nextInt(-5, 6);
            int dz = random.nextInt(-5, 6);
            int dy = 7 + random.nextInt(9);
            BlockPos spawnPos = origin.offset(dx, dy, dz);
            if (!level.isInWorldBounds(spawnPos) || !level.isLoaded(spawnPos)) {
                continue;
            }

            FallingBlockEntity falling = FallingBlockEntity.fall(
                    level, spawnPos, Blocks.ANVIL.defaultBlockState());
            if (falling != null) {
                falling.setHurtsEntities(4.0F, 24);
            }
        }
    }

    private static void spawnChickenRain(ServerLevel level, Vec3 pos, int count) {
        RandomSource random = level.getRandom();
        for (int i = 0; i < count; i++) {
            Entity chickenEntity = createEntity(level, "chicken");
            if (!(chickenEntity instanceof Mob chicken)) {
                continue;
            }

            double dx = random.nextDouble() * 10.0D - 5.0D;
            double dz = random.nextDouble() * 10.0D - 5.0D;
            chicken.moveTo(pos.x + dx, pos.y + 5.0D + random.nextInt(5),
                    pos.z + dz, random.nextFloat() * 360.0F, 0.0F);
            level.addFreshEntity(chicken);
        }

        spawnLightning(level, pos, null);
        spawnItem(level, pos, new ItemStack(Items.COOKED_CHICKEN, 2 + random.nextInt(4)));
        level.sendParticles(ParticleTypes.FLAME,
                pos.x, pos.y + 1.0D, pos.z,
                20, 2.5D, 1.0D, 2.5D, 0.04D);
    }

    private static void spawnRabbitSquad(ServerLevel level, Vec3 pos, int count) {
        RandomSource random = level.getRandom();
        for (int i = 0; i < count; i++) {
            Entity rabbitEntity = createEntity(level, "rabbit");
            if (!(rabbitEntity instanceof Rabbit rabbit)) {
                continue;
            }

            double angle = random.nextDouble() * Math.PI * 2.0D;
            double distance = 1.0D + random.nextDouble() * 4.0D;
            rabbit.moveTo(pos.x + Math.cos(angle) * distance,
                    pos.y + 0.2D,
                    pos.z + Math.sin(angle) * distance,
                    random.nextFloat() * 360.0F, 0.0F);
            if (i == 0) {
                rabbit.setCustomName(Component.literal("Кролик-убийца")
                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                rabbit.setCustomNameVisible(true);
                addEffect(rabbit, "speed", 1200, 2);
                addEffect(rabbit, "strength", 1200, 1);
            } else {
                rabbit.setCustomName(Component.literal("Кроличья команда")
                        .withStyle(ChatFormatting.WHITE));
            }
            level.addFreshEntity(rabbit);
        }
    }

    private static void spawnFriendlyGolem(ServerLevel level, Vec3 pos) {
        Entity entity = createEntity(level, "iron_golem");
        if (!(entity instanceof IronGolem golem)) {
            if (entity != null) entity.discard();
            return;
        }

        golem.moveTo(pos.x + 2.0D, pos.y, pos.z, 0.0F, 0.0F);
        golem.setPlayerCreated(true);
        golem.setCustomName(Component.literal("Телохранитель на минималках")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        golem.setCustomNameVisible(true);
        golem.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
        level.addFreshEntity(golem);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                golem.getX(), golem.getY() + 1.0D, golem.getZ(),
                18, 0.6D, 1.0D, 0.6D, 0.08D);
    }

    private static int floorBlockCoordinate(double value) {
        return (int) Math.floor(value);
    }

    private static String pick(RandomSource random, String[] values) {
        return values[random.nextInt(values.length)];
    }
}
