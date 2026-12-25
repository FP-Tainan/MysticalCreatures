package net.mysticalcreatures.item;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.alex.AlexEffects;
import net.mysticalcreatures.entity.alex.AlexShot;
import net.mysticalcreatures.entity.alex.Bunfungus;
import net.mysticalcreatures.entity.alex.Flutter;
import net.mysticalcreatures.entity.alex.VoidPortal;
import net.mysticalcreatures.entity.alex.VoidWorm;
import org.jspecify.annotations.Nullable;

/** O que vem das criaturas do Alex's Mobs: os despojos, os arreios do laviatã, as armas de sangue, o talhador e a isca do verme. */
public final class AlexItems {
    public static Item BONE_SERPENT_TOOTH, FARSEER_ARM, SOUL_HEART, STRADDLITE, STRADDLE_SADDLE, STRADDLE_HELMET, MOSQUITO_PROBOSCIS, BLOOD_SAC, HEMOLYMPH_SAC, WARPED_MUSCLE, MOSQUITO_LARVA, WARPED_MIXTURE, BLOOD_SPRAYER, HEMOLYMPH_BLASTER, VOID_WORM_EYE, VOID_WORM_MANDIBLE, MYSTERIOUS_WORM, DIMENSIONAL_CARVER, STRADPOLE_BUCKET;
    public static Item CAPSID, CHORUS_ON_A_STICK, COSMIC_COD, COSMIC_COD_BUCKET, MIMICREAM, ELASTIC_TENDON, UNSETTLING_KIMONO, GHOSTLY_PICKAXE, SKREECHER_SOUL, MUNGAL_SPORES;
    public static Item CENTIPEDE_LEG, DROPBEAR_CLAW, FROSTSTALKER_HORN, GUSTER_EYE, ROCKY_SHELL, FISH_BONES, SKELEWAG_SWORD, PIGSHOES, POTTED_FLUTTER, POCKET_SAND, FROSTSTALKER_HELMET, ROCKY_CHESTPLATE, CENTIPEDE_LEGGINGS, SOMBRERO;
    /** O que o sapo distorcido come. */
    public static final TagKey<Item> INSECTS = TagKey.create(Registries.ITEM, MysticalCreatures.id("insects"));
    private static final TagKey<Item> PICKAXE_REPAIR = TagKey.create(Registries.ITEM, MysticalCreatures.id("repairs_ghostly_pickaxe"));
    private static final TagKey<Item> SWORD_REPAIR = TagKey.create(Registries.ITEM, MysticalCreatures.id("repairs_skelewag_sword"));
    public static final ResourceKey<EquipmentAsset> KIMONO = asset("unsettling_kimono");
    /** Um em cada quarenta escambos de um piglin traz também os sapatos de porco. */
    private static final float SHOES = 0.025F;

    private AlexItems() {}

    static void register() {
        AlexEffects.register();
        BONE_SERPENT_TOOTH = item("bone_serpent_tooth", Item::new, new Item.Properties().fireResistant());
        FARSEER_ARM = item("farseer_arm", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
        SOUL_HEART = item("soul_heart", Item::new, new Item.Properties());
        STRADDLITE = item("straddlite", Item::new, new Item.Properties().fireResistant());
        STRADDLE_SADDLE = item("straddle_saddle", Item::new, lore(new Item.Properties().stacksTo(1).fireResistant(), "straddle_saddle"));
        STRADDLE_HELMET = item("straddle_helmet", Item::new, lore(new Item.Properties().stacksTo(1).fireResistant(), "straddle_helmet"));
        MOSQUITO_PROBOSCIS = item("mosquito_proboscis", Item::new, new Item.Properties());
        BLOOD_SAC = item("blood_sac", Item::new, new Item.Properties());
        HEMOLYMPH_SAC = item("hemolymph_sac", Item::new, new Item.Properties());
        WARPED_MUSCLE = item("warped_muscle", Item::new, new Item.Properties());
        MOSQUITO_LARVA = item("mosquito_larva", Item::new, new Item.Properties());
        WARPED_MIXTURE = item("warped_mixture", Item::new, lore(new Item.Properties().stacksTo(1).craftRemainder(Items.GLASS_BOTTLE).usingConvertsTo(Items.GLASS_BOTTLE), "warped_mixture"));
        BLOOD_SPRAYER = item("blood_sprayer", properties -> new Sprayer(properties, AlexShot.Flavor.BLOOD, 0.9, 6), lore(new Item.Properties().durability(100).rarity(Rarity.UNCOMMON), "blood_sprayer"));
        HEMOLYMPH_BLASTER = item("hemolymph_blaster", properties -> new Sprayer(properties, AlexShot.Flavor.HEMOLYMPH, 1.5, 10), lore(new Item.Properties().durability(150).rarity(Rarity.RARE), "hemolymph_blaster"));
        VOID_WORM_EYE = item("void_worm_eye", Item::new, new Item.Properties().rarity(Rarity.RARE).fireResistant());
        VOID_WORM_MANDIBLE = item("void_worm_mandible", Item::new, new Item.Properties().fireResistant());
        MYSTERIOUS_WORM = item("mysterious_worm", Item::new, lore(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), "mysterious_worm"));
        DIMENSIONAL_CARVER = item("dimensional_carver", Carver::new, lore(new Item.Properties().durability(20).rarity(Rarity.EPIC).fireResistant(), "dimensional_carver"));
        CAPSID = item("capsid", Item::new, new Item.Properties());
        CHORUS_ON_A_STICK = item("chorus_on_a_stick", Item::new, lore(new Item.Properties().stacksTo(1), "chorus_on_a_stick"));
        COSMIC_COD = item("cosmic_cod", Item::new, new Item.Properties().food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.3F).build(),
                Consumables.defaultFood().onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(AlexEffects.ENDER_FLU, 12000), 0.15F)).build()));
        MIMICREAM = item("mimicream", Cream::new, lore(new Item.Properties(), "mimicream"));
        ELASTIC_TENDON = item("elastic_tendon", Item::new, new Item.Properties());
        UNSETTLING_KIMONO = item("unsettling_kimono", Item::new, lore(ModItems.armor(ArmorType.CHESTPLATE, 8, 3, 15, 0.0F, 0.0F, SoundEvents.ARMOR_EQUIP_LEATHER, KIMONO).repairable(ItemTags.WOOL), "unsettling_kimono"));
        GHOSTLY_PICKAXE = item("ghostly_pickaxe", GhostlyPickaxe::new, lore(new Item.Properties().pickaxe(new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 700, 20.0F, 2.0F, 14, PICKAXE_REPAIR), 1.0F, -2.8F), "ghostly_pickaxe"));
        SKREECHER_SOUL = item("skreecher_soul", Item::new, new Item.Properties());
        MUNGAL_SPORES = item("mungal_spores", Spores::new, lore(new Item.Properties(), "mungal_spores"));
        CENTIPEDE_LEG = item("centipede_leg", Item::new, new Item.Properties());
        DROPBEAR_CLAW = item("dropbear_claw", Item::new, new Item.Properties().fireResistant());
        FROSTSTALKER_HORN = item("froststalker_horn", Item::new, new Item.Properties());
        GUSTER_EYE = item("guster_eye", Item::new, new Item.Properties());
        ROCKY_SHELL = item("rocky_shell", Item::new, new Item.Properties());
        FISH_BONES = item("fish_bones", Item::new, new Item.Properties());
        // sem espera entre os golpes, e apara como um escudo
        SKELEWAG_SWORD = item("skelewag_sword", BlockingSword::new, lore(new Item.Properties().sword(new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 430, 6.0F, 0.0F, 14, SWORD_REPAIR), 3.5F, 0.0F)
                .delayedComponent(DataComponents.BLOCKS_ATTACKS, context -> new BlocksAttacks(0.25F, 1.0F, List.of(new BlocksAttacks.DamageReduction(90.0F, Optional.empty(), 0.0F, 1.0F)),
                        new BlocksAttacks.ItemDamageFunction(3.0F, 1.0F, 1.0F), Optional.of(context.getOrThrow(DamageTypeTags.BYPASSES_SHIELD)), Optional.of(SoundEvents.SHIELD_BLOCK), Optional.of(SoundEvents.SHIELD_BREAK))), "skelewag_sword"));
        PIGSHOES = item("pigshoes", Item::new, lore(new Item.Properties().stacksTo(1), "pigshoes"));
        POTTED_FLUTTER = item("potted_flutter", PottedFlutter::new, lore(new Item.Properties().stacksTo(1).component(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY), "potted_flutter"));
        POCKET_SAND = item("pocket_sand", PocketSand::new, lore(new Item.Properties().durability(220), "pocket_sand"));
        FROSTSTALKER_HELMET = item("froststalker_helmet", Item::new, lore(ModItems.armor(ArmorType.HELMET, 9, 3, 15, 0.5F, 0.0F, SoundEvents.ARMOR_EQUIP_LEATHER, asset("froststalker_helmet")).repairable(FROSTSTALKER_HORN), "froststalker_helmet"));
        ROCKY_CHESTPLATE = item("rocky_chestplate", Item::new, lore(ModItems.armor(ArmorType.CHESTPLATE, 20, 7, 10, 0.5F, 0.0F, SoundEvents.ARMOR_EQUIP_TURTLE, asset("rocky_chestplate")).repairable(ROCKY_SHELL), "rocky_chestplate"));
        CENTIPEDE_LEGGINGS = item("centipede_leggings", Item::new, lore(ModItems.armor(ArmorType.LEGGINGS, 20, 6, 22, 0.5F, 0.0F, SoundEvents.ARMOR_EQUIP_TURTLE, asset("centipede_leggings")).repairable(CENTIPEDE_LEG), "centipede_leggings"));
        SOMBRERO = item("sombrero", Item::new, lore(ModItems.armor(ArmorType.HELMET, 14, 2, 30, 0.5F, 0.0F, SoundEvents.ARMOR_EQUIP_LEATHER, asset("sombrero")).repairable(Items.WHEAT), "sombrero"));
        RockRoll.register();
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            if (key.equals(BuiltInLootTables.PIGLIN_BARTERING)) table.withPool(LootPool.lootPool().when(LootItemRandomChanceCondition.randomChance(SHOES)).add(LootItem.lootTableItem(PIGSHOES)));
        });
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> GhostlyPickaxe.keep(context, drops));
    }

    private static ResourceKey<EquipmentAsset> asset(String id) {
        return ResourceKey.create(EquipmentAssets.ROOT_ID, MysticalCreatures.id(id));
    }

    /** O balde precisa do bicho já registrado; os outros itens vêm antes dos bichos. */
    public static void registerBucket() {
        STRADPOLE_BUCKET = item("stradpole_bucket", properties -> new MobBucketItem(Kind.byId("stradpole").type(), Fluids.LAVA, SoundEvents.BUCKET_EMPTY_LAVA, properties),
                new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET).component(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY));
        // o do bacalhau não leva água: ele nada no ar
        COSMIC_COD_BUCKET = item("cosmic_cod_bucket", properties -> new MobBucketItem(Kind.byId("cosmic_cod").type(), Fluids.EMPTY, SoundEvents.BUCKET_EMPTY_FISH, properties),
                new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET).component(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY));
    }

    /** Vestido com o quimono, só os mortos-vivos que você feriu o veem como inimigo. */
    public static boolean unsettles(Mob beast, LivingEntity target) {
        return target.getItemBySlot(EquipmentSlot.CHEST).is(UNSETTLING_KIMONO) && beast.is(EntityTypeTags.UNDEAD) && beast.getLastHurtByMob() != target;
    }

    private static Item.Properties lore(Item.Properties properties, String key) {
        return properties.component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("tooltip.mysticalcreatures." + key).withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false)))));
    }

    private static Item item(String id, Function<Item.Properties, Item> factory, Item.Properties properties) {
        return IceItems.register(id, factory, properties);
    }

    /** No End, a isca que cai no vazio acorda o verme. */
    public static void watchTheVoid(ServerLevel level) {
        if (level.dimension() != Level.END || level.getGameTime() % 5 != 0) return;
        for (ItemEntity item : level.getEntities(EntityTypes.ITEM, item -> item.isAlive() && isBait(level, item))) lure(level, item);
    }

    /** A isca já caiu abaixo do mundo. */
    public static boolean isBait(ServerLevel level, ItemEntity item) {
        return item.getItem().is(MYSTERIOUS_WORM) && item.getY() < level.getMinY() - 10.0;
    }

    /** O verme sobe de onde a isca caiu. */
    public static void lure(ServerLevel level, ItemEntity item) {
        Vec3 at = new Vec3(item.getX(), level.getMinY() - 4.0, item.getZ());
        item.discard();
        VoidWorm.summon(level, at);
    }

    /** O creme do mimicubo copia o que falta: um quarto da durabilidade do item da outra mão. */
    private static final class Cream extends Item {
        Cream(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack worn = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            if (!worn.isDamaged()) return InteractionResult.PASS;
            if (!level.isClientSide()) {
                worn.setDamageValue(Math.max(0, worn.getDamageValue() - Math.max(1, worn.getMaxDamage() / 4)));
                player.getItemInHand(hand).consume(1, player);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SLIME_JUMP_SMALL, SoundSource.PLAYERS, 0.8F, 1.2F);
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Com o inventário cheio, o que ela quebra fica guardado nela, até nove pilhas, e volta quando houver lugar. */
    public static final class GhostlyPickaxe extends Item {
        private static final int ROOM = 9;

        GhostlyPickaxe(Properties properties) {
            super(properties);
        }

        public static List<ItemStack> kept(ItemStack pickaxe) {
            NonNullList<ItemStack> kept = NonNullList.withSize(ROOM, ItemStack.EMPTY);
            pickaxe.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(kept);
            return kept;
        }

        private static void store(ItemStack pickaxe, List<ItemStack> kept) {
            if (kept.stream().allMatch(ItemStack::isEmpty)) pickaxe.remove(DataComponents.CONTAINER);
            else pickaxe.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(kept));
        }

        /** Do que o bloco solta, o que não cabe no jogador entra na picareta. */
        static void keep(LootContext context, List<ItemStack> drops) {
            if (!context.hasParameter(LootContextParams.BLOCK_STATE) || !(context.getOptional(LootContextParams.THIS_ENTITY) instanceof Player player)) return;
            ItemStack pickaxe = player.getMainHandItem();
            if (!pickaxe.is(GHOSTLY_PICKAXE) || player.getInventory().getFreeSlot() != -1) return;
            SimpleContainer room = new SimpleContainer(kept(pickaxe).toArray(ItemStack[]::new));
            for (int i = 0; i < drops.size(); i++) {
                ItemStack drop = drops.get(i).copy();
                player.getInventory().add(drop);
                drops.set(i, drop.isEmpty() ? ItemStack.EMPTY : room.addItem(drop));
            }
            drops.removeIf(ItemStack::isEmpty);
            store(pickaxe, room.getItems());
        }

        @Override
        public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity owner) {
            // na última batida, larga o que guardava
            if (level instanceof ServerLevel server && stack.nextDamageWillBreak()) {
                for (ItemStack kept : kept(stack)) if (!kept.isEmpty()) owner.spawnAtLocation(server, kept);
                stack.remove(DataComponents.CONTAINER);
            }
            return super.mineBlock(stack, level, state, pos, owner);
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
            super.inventoryTick(stack, level, owner, slot);
            if (!(owner instanceof Player player) || player.tickCount % 3 != 0 || !stack.has(DataComponents.CONTAINER)) return;
            List<ItemStack> kept = kept(stack);
            boolean moved = false;
            for (ItemStack item : kept) {
                if (item.isEmpty()) continue;
                int before = item.getCount();
                player.getInventory().add(item);
                if (item.getCount() == before) continue;
                moved = true;
                break;
            }
            if (moved) store(stack, kept);
        }

        @Override
        public void onDestroyed(ItemEntity item) {
            ItemUtils.onContainerDestroyed(item, kept(item.getItem()).stream().filter(kept -> !kept.isEmpty()));
            item.getItem().remove(DataComponents.CONTAINER);
        }
    }

    /** Os esporos do mungo: um coelho que os come vira um bunfungus. */
    private static final class Spores extends Item {
        Spores(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (!(target instanceof Rabbit rabbit) || rabbit.isBaby() || !rabbit.isAlive()) return InteractionResult.PASS;
            if (player.level() instanceof ServerLevel level) {
                if (Bunfungus.grownFrom(level, rabbit) == null) return InteractionResult.FAIL;
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** A espada do skelewag: segurar o botão a põe na frente, como um escudo. */
    private static final class BlockingSword extends Item {
        BlockingSword(Properties properties) {
            super(properties);
        }

        @Override
        public ItemUseAnimation getUseAnimation(ItemStack stack) {
            return ItemUseAnimation.BLOCK;
        }
    }

    /** O vaso com a flutter dentro: posto no chão, ela acorda. */
    private static final class PottedFlutter extends Item {
        PottedFlutter(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) return InteractionResult.FAIL;
            Player player = context.getPlayer();
            if (Flutter.unpack(level, context.getItemInHand(), Vec3.atBottomCenterOf(pos), context.getRotation() + 180.0F, player) == null) return InteractionResult.FAIL;
            level.playSound(null, pos, SoundEvents.DECORATED_POT.placeSound().orElseThrow().value(), SoundSource.BLOCKS, 1.0F, 1.0F);
            if (player == null) context.getItemInHand().shrink(1);
            else context.getItemInHand().consume(1, player);
            return InteractionResult.SUCCESS;
        }
    }

    /** Atira a areia do inventário na cara dos outros. */
    private static final class PocketSand extends Item {
        PocketSand(Properties properties) {
            super(properties);
        }

        private static ItemStack sand(Player player) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (stack.is(ItemTags.SAND)) return stack;
            }
            return ItemStack.EMPTY;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand), sand = sand(player);
            if (sand.isEmpty() && !player.hasInfiniteMaterials()) return InteractionResult.FAIL;
            if (level instanceof ServerLevel server) {
                Vec3 way = player.getViewVector(1.0F);
                AlexShot.shoot(server, AlexShot.Flavor.SAND, player, player.getEyePosition().add(way.scale(0.6)).subtract(0.0, 0.15, 0.0), way, 1.2, null);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SAND.breakSound().orElseThrow().value(), SoundSource.PLAYERS, 0.5F, 0.4F + player.getRandom().nextFloat() * 0.4F);
                sand.consume(1, player);
                stack.hurtAndBreak(1, player, hand);
            }
            player.getCooldowns().addCooldown(stack, 2);
            return InteractionResult.SUCCESS;
        }
    }

    /** Atira o sangue guardado; vazia, não quebra: enche de novo com uma bolsa do inventário. */
    private static final class Sprayer extends Item {
        private final AlexShot.Flavor flavor;
        private final double speed;
        private final int rest;

        Sprayer(Properties properties, AlexShot.Flavor flavor, double speed, int rest) {
            super(properties);
            this.flavor = flavor;
            this.speed = speed;
            this.rest = rest;
        }

        private Item sac() {
            return this.flavor == AlexShot.Flavor.BLOOD ? BLOOD_SAC : HEMOLYMPH_SAC;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.nextDamageWillBreak()) return this.refill(level, player, stack);
            if (level instanceof ServerLevel server) {
                Vec3 way = player.getViewVector(1.0F);
                AlexShot.shoot(server, this.flavor, player, player.getEyePosition().add(way.scale(0.6)).subtract(0.0, 0.15, 0.0), way, this.speed, null);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LLAMA_SPIT, SoundSource.PLAYERS, 0.8F, this.flavor == AlexShot.Flavor.BLOOD ? 1.3F : 0.8F);
                stack.hurtAndBreak(1, player, hand);
            }
            player.getCooldowns().addCooldown(stack, this.rest);
            return InteractionResult.SUCCESS;
        }

        private InteractionResult refill(Level level, Player player, ItemStack stack) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack sac = player.getInventory().getItem(i);
                if (!sac.is(this.sac())) continue;
                if (!level.isClientSide()) {
                    sac.consume(1, player);
                    stack.setDamageValue(0);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0F, 0.8F);
                }
                player.getCooldowns().addCooldown(stack, 20);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.FAIL;
        }
    }

    /** Depois de cinco segundos talhando o ar, abre um rasgo que leva ao lugar onde o jogador renasce. */
    private static final class Carver extends Item {
        private static final int CARVES = 100, REST = 200, LIFE = 600;

        Carver(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity user) {
            return CARVES;
        }

        @Override
        public ItemUseAnimation getUseAnimation(ItemStack stack) {
            return ItemUseAnimation.BRUSH;
        }

        @Override
        public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
            if (left % 10 != 0 || level.isClientSide()) return;
            level.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 0.6F + 0.8F * (CARVES - left) / CARVES);
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
            if (!(user instanceof ServerPlayer player) || !(level instanceof ServerLevel server)) return stack;
            TeleportTransition home = player.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.DO_NOTHING);
            Vec3 way = Vec3.directionFromRotation(0.0F, player.getYRot());
            VoidPortal portal = VoidPortal.open(server, player.position().add(way.scale(2.5)).add(0.0, 1.5, 0.0), Direction.getApproximateNearest(way.scale(-1.0)), LIFE);
            portal.leadTo(home.newLevel().dimension(), home.position());
            player.getCooldowns().addCooldown(stack, REST);
            stack.hurtAndBreak(1, player, player.getUsedItemHand());
            return stack;
        }
    }
}
