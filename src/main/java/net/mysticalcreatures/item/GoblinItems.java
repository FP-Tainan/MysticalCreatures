package net.mysticalcreatures.item;

import java.util.List;
import java.util.Optional;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.AttachedDecorBlock;
import net.mysticalcreatures.block.CoinPileBlock;
import net.mysticalcreatures.block.ModBlocks;
import net.mysticalcreatures.entity.BeastBall;
import net.mysticalcreatures.entity.Creature;

/**
 * Os itens do Goblins Tyranny que as criaturas goblin soltam ou usam: couros e crânio (enfeites de parede e chão),
 * tangas, armas, escudo, martelos que chamam grobôs, bombas e a bolsa delas, sucata, carne, moedas (e os montes),
 * armadura do glitteron, orelhas falsas (com o efeito de disfarce) e o lingote. Os números são os do original.
 */
public final class GoblinItems {
    public static Holder<MobEffect> DISGUISE;
    public static Block GOAT_HIDE, COW_HIDE, WOLF_HIDE, BEAR_HIDE, SHAMAN_SKULL;
    public static final Block[] COIN_PILES = new Block[6];
    public static Item PURPLE_LOINCLOTH, BLUE_LOINCLOTH, RED_LOINCLOTH, GOBLIN_SWORD, GOBLIN_AXE, GOBLIN_SPEAR, GOBLIN_SHIELD, GOBLIN_HAMMER,
            UPGRADED_GOBLIN_HAMMER, BOMB, FIRE_BOMB, GAS_BOMB, BOMB_BAG, ENGINEER_SCRAP, GOBLIN_MEAT, GOBLIN_COIN, GLITTERON_ARMOR,
            FAKE_GOBLIN_EARS, GOBLIN_INGOT;

    /** Conserto do machado e do escudo: a sucata de netherita. */
    public static final TagKey<Item> NETHERITE_SCRAP_REPAIR = itemTag("repairs_with_netherite_scrap");
    /** Conserto do martelo: a sucata do engenheiro. */
    public static final TagKey<Item> ENGINEER_SCRAP_REPAIR = itemTag("repairs_with_engineer_scrap");
    /** Conserto do martelo melhorado: o lingote goblin. */
    public static final TagKey<Item> GOBLIN_INGOT_REPAIR = itemTag("repairs_with_goblin_ingot");

    private GoblinItems() {}

    public static void register() {
        DISGUISE = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ResourceKey.create(Registries.MOB_EFFECT,
                MysticalCreatures.id("goblin_disguise")), new Disguise());

        // couros: tapetes de pele no chão, na parede ou no teto; sem colisão e quebram na hora
        GOAT_HIDE = hide("goat_hide");
        COW_HIDE = hide("cow_hide");
        WOLF_HIDE = hide("wolf_hide");
        BEAR_HIDE = hide("bear_hide");

        // tangas: só o peito, como couro com outro desenho (defesa 3, durabilidade 80, conserto com pele de coelho)
        PURPLE_LOINCLOTH = loincloth("purple_loincloth");
        BLUE_LOINCLOTH = loincloth("blue_loincloth");
        RED_LOINCLOTH = loincloth("red_loincloth");

        // armas: o machado e a lança são espadas no original (o machado não descasca nem desarma escudo)
        GOBLIN_SWORD = ModItems.register("goblin_sword", Item::new, new Item.Properties()
                .sword(tool(1256, 6.0F, 3.0F, 22, ItemTags.IRON_TOOL_MATERIALS), 3.0F, -2.4F));
        GOBLIN_AXE = ModItems.register("goblin_axe", Item::new, new Item.Properties()
                .sword(tool(2031, 6.0F, 6.0F, 22, NETHERITE_SCRAP_REPAIR), 3.0F, -3.0F).fireResistant());
        GOBLIN_SPEAR = ModItems.register("goblin_spear", Item::new, new Item.Properties()
                .sword(tool(1256, 6.0F, 4.0F, 22, ItemTags.IRON_TOOL_MATERIALS), 3.0F, -2.6F));
        GOBLIN_SHIELD = ModItems.register("goblin_shield", ShieldItem::new, shield());
        // martelos: picaretas de ferro que, num bloco, chamam um grobô domado; o melhorado minera como o básico
        // (no original, como pedra, o que parece erro)
        GOBLIN_HAMMER = ModItems.register("goblin_hammer", p -> new Hammer(p, 100), new Item.Properties()
                .pickaxe(new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 1256, 7.0F, 5.0F, 14, ENGINEER_SCRAP_REPAIR), 1.0F, -3.0F));
        UPGRADED_GOBLIN_HAMMER = ModItems.register("upgraded_goblin_hammer", p -> new Hammer(p, 60), new Item.Properties()
                .pickaxe(new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 2031, 9.0F, 8.0F, 15, GOBLIN_INGOT_REPAIR), 1.0F, -3.0F).fireResistant());

        BOMB = bomb("bomb", BeastBall.Type.BOMB);
        FIRE_BOMB = bomb("fire_bomb", BeastBall.Type.FIRE_BOMB);
        GAS_BOMB = bomb("gas_bomb", BeastBall.Type.GAS_BOMB);
        BOMB_BAG = ModItems.register("bomb_bag", BombBag::new, new Item.Properties().stacksTo(16));
        ENGINEER_SCRAP = ModItems.register("engineer_scrap", Item::new, new Item.Properties());
        // a carne: 6 de fome, 2,1 s para comer e Veneno I por 4 s
        GOBLIN_MEAT = ModItems.register("goblin_meat", Item::new, new Item.Properties()
                .food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.5F).build(), Consumables.defaultFood().consumeSeconds(2.1F)
                        .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.POISON, 80, 0), 1.0F)).build())
                .component(DataComponents.LORE, lore("goblin_meat")));
        GOBLIN_COIN = ModItems.register("goblin_coin", Coin::new, new Item.Properties());
        for (int i = 0; i < 6; i++) COIN_PILES[i] = coinPile(i + 1);
        SHAMAN_SKULL = ModBlocks.registerWithItem("shaman_skull", p -> new AttachedDecorBlock(p,
                        net.minecraft.world.phys.shapes.Shapes.or(Block.box(5.4, 0.0, 0.58543, 10.6, 3.84794, 4.58543), Block.box(4.4, 0.0, 4.58543, 11.6, 3.84794, 11.58543)),
                        net.minecraft.world.phys.shapes.Shapes.or(Block.box(5.4, 0.58543, 12.15206, 10.6, 4.58543, 16.0), Block.box(4.4, 4.58543, 12.15206, 11.6, 11.58543, 16.0)),
                        net.minecraft.world.phys.shapes.Shapes.or(Block.box(5.4, 12.15206, 0.58543, 10.6, 16.0, 4.58543), Block.box(4.4, 12.15206, 4.58543, 11.6, 16.0, 11.58543))),
                BlockBehaviour.Properties.of().sound(BlockSoundSets.BONE_BLOCK).strength(0.0F, 10.0F).noOcclusion().isRedstoneConductor((s, l, p) -> false),
                new Item.Properties());
        GLITTERON_ARMOR = ModItems.register("glitteron_armor", Item::new, new Item.Properties().stacksTo(1).fireResistant());
        // orelhas falsas: capacete de defesa 2, durabilidade 55, encantável (25); quem as usa tem o disfarce
        FAKE_GOBLIN_EARS = ModItems.register("fake_goblin_ears", Ears::new, ModItems.armor(ArmorType.HELMET, 5, 2, 25, 0.0F, 0.0F,
                SoundEvents.ARMOR_EQUIP_LEATHER, asset("fake_goblin_ears")).repairable(Items.PAPER).component(DataComponents.LORE, lore("fake_goblin_ears")));
        GOBLIN_INGOT = ModItems.register("goblin_ingot", Item::new, new Item.Properties().fireResistant());
    }

    private static TagKey<Item> itemTag(String name) {
        return TagKey.create(Registries.ITEM, MysticalCreatures.id(name));
    }

    private static ResourceKey<EquipmentAsset> asset(String name) {
        return ResourceKey.create(EquipmentAssets.ROOT_ID, MysticalCreatures.id(name));
    }

    private static ToolMaterial tool(int durability, float speed, float damage, int enchantment, TagKey<Item> repair) {
        return new ToolMaterial(BlockTags.INCORRECT_FOR_STONE_TOOL, durability, speed, damage, enchantment, repair);
    }

    /** A descrição em cinza, uma linha por chave (tooltip.mysticalcreatures.&lt;id&gt;, .2...). */
    private static ItemLore lore(String id) {
        List<Component> lines = id.equals("fake_goblin_ears")
                ? List.of(gray("tooltip.mysticalcreatures.fake_goblin_ears"), gray("tooltip.mysticalcreatures.fake_goblin_ears.2"))
                : List.of(gray("tooltip.mysticalcreatures." + id));
        return new ItemLore(lines);
    }

    private static Component gray(String key) {
        return Component.translatable(key).withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false));
    }

    private static Block hide(String id) {
        return ModBlocks.registerWithItem(id, p -> new AttachedDecorBlock(p, Block.box(2.0, 0.0, 1.0, 14.0, 1.0, 15.0),
                        Block.box(2.0, 1.0, 15.0, 14.0, 15.0, 16.0), Block.box(2.0, 15.0, 1.0, 14.0, 16.0, 15.0)),
                BlockBehaviour.Properties.of().sound(BlockSoundSets.WOOL).strength(0.0F, 10.0F).noCollision().noOcclusion()
                        .pushReaction(PushReaction.POPPED).isRedstoneConductor((s, l, p) -> false),
                new Item.Properties());
    }

    private static Item loincloth(String id) {
        return ModItems.register(id, Item::new, ModItems.armor(ArmorType.CHESTPLATE, 5, 3, 0, 0.0F, 0.0F, SoundEvents.ARMOR_EQUIP_LEATHER, asset(id))
                .repairable(Items.RABBIT_HIDE));
    }

    /** O escudo goblin: o bloqueio do escudo do jogo, com 1666 de durabilidade, resistente a fogo. */
    private static Item.Properties shield() {
        return new Item.Properties().durability(1666).fireResistant().repairable(NETHERITE_SCRAP_REPAIR)
                .equippableUnswappable(EquipmentSlot.OFFHAND)
                .delayedComponent(DataComponents.BLOCKS_ATTACKS, context -> new BlocksAttacks(0.25F, 1.0F,
                        List.of(new BlocksAttacks.DamageReduction(90.0F, Optional.empty(), 0.0F, 1.0F)), new BlocksAttacks.ItemDamageFunction(3.0F, 1.0F, 1.0F),
                        Optional.of(context.getOrThrow(DamageTypeTags.BYPASSES_SHIELD)), Optional.of(SoundEvents.SHIELD_BLOCK), Optional.of(SoundEvents.SHIELD_BREAK)))
                .component(DataComponents.BREAK_SOUND, SoundEvents.SHIELD_BREAK);
    }

    private static Item bomb(String id, BeastBall.Type type) {
        return ModItems.register(id, p -> new Bomb(p, type), new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    }

    /** Os montes de 1 a 6 moedas: só a moeda os põe, e eles não aparecem na aba. */
    private static Block coinPile(int coins) {
        String id = "goblin_coins_" + coins;
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, MysticalCreatures.id(id));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, new CoinPileBlock(BlockBehaviour.Properties.of()
                .sound(BlockSoundSets.SMALL_AMETHYST_BUD).strength(0.0F, 5.0F).noOcclusion().pushReaction(PushReaction.POPPED)
                .offsetType(BlockBehaviour.OffsetType.XZ).dynamicShape().setId(key), coins));
        ModItems.registerHidden(id, p -> new BlockItem(block, p), new Item.Properties().useBlockDescriptionPrefix());
        return block;
    }

    // ---------------------------------------------------------------- comportamentos

    /** Martelo: num bloco, chama um grobô domado em cima dele e doma os grobôs ali em volta. */
    static final class Hammer extends Item {
        private final int cooldown;

        Hammer(Item.Properties properties, int cooldown) {
            super(properties);
            this.cooldown = cooldown;
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Player player = context.getPlayer();
            if (player == null) return InteractionResult.PASS;
            if (context.getLevel() instanceof ServerLevel level) {
                ItemStack stack = context.getItemInHand();
                BlockPos pos = context.getClickedPos();
                player.getCooldowns().addCooldown(stack, this.cooldown);
                stack.hurtAndBreak(5, player, context.getHand());
                SoundEvent sound = MysticalCreatures.sound("goblins.crafting");
                if (sound != null) level.playSound(null, pos, sound, SoundSource.NEUTRAL, 1.0F, 1.5F);
                Creature grobot = Kind.byId("grobot").type().create(level, EntitySpawnReason.MOB_SUMMONED);
                if (grobot != null) {
                    grobot.snapTo(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, player.getYRot(), 0.0F);
                    grobot.setYHeadRot(player.getYRot());
                    grobot.setYBodyRot(player.getYRot());
                    grobot.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.MOB_SUMMONED, null);
                    level.addFreshEntity(grobot);
                }
                // a caixa do original: do canto do bloco clicado, 1 bloco para cada lado e 2 para cima
                AABB box = new AABB(pos.getX() - 1.0, pos.getY(), pos.getZ() - 1.0, pos.getX() + 1.0, pos.getY() + 2.0, pos.getZ() + 1.0);
                for (Creature robot : level.getEntitiesOfClass(Creature.class, box, c -> c.kind().goblin == Kind.Goblin.GROBOT)) robot.tame(player);
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Bomba: sai de 2 blocos acima da cabeça, num arco para cima na direção do olhar; recarga de 1,5 s. */
    static final class Bomb extends Item {
        private final BeastBall.Type type;

        Bomb(Item.Properties properties, BeastBall.Type type) {
            super(properties);
            this.type = type;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.NEUTRAL, 1.0F, 1.0F);
            if (level instanceof ServerLevel server) {
                BeastBall ball = new BeastBall(server, player, this.type);
                ball.setPos(player.getX(), player.getY() + 2.0, player.getZ());
                Vec3 look = player.getLookAngle();
                ball.shoot(look.x, 1.3, look.z, 1.0F, 0.0F);
                server.addFreshEntity(ball);
            }
            // gasta até no criativo, como no original
            stack.shrink(1);
            player.getCooldowns().addCooldown(stack, 30);
            return InteractionResult.SUCCESS;
        }
    }

    /** A bolsa: vira 1 a 4 bombas, 0 a 3 de fogo e 0 a 3 de gás. */
    static final class BombBag extends Item {
        BombBag(Item.Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!level.isClientSide()) {
                RandomSource random = player.getRandom();
                give(player, new ItemStack(BOMB, 1 + random.nextInt(4)));
                give(player, new ItemStack(FIRE_BOMB, random.nextInt(4)));
                give(player, new ItemStack(GAS_BOMB, random.nextInt(4)));
            }
            stack.shrink(1);
            return InteractionResult.SUCCESS;
        }

        private static void give(Player player, ItemStack stack) {
            if (stack.isEmpty()) return;
            // o que não couber cai no chão
            player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }

    /** A moeda: num monte, soma uma (até 6); no chão, começa um monte virado para quem pôs. */
    static final class Coin extends Item {
        Coin(Item.Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            BlockState clicked = level.getBlockState(pos);
            BlockState next = null;
            BlockPos at = pos;
            if (clicked.getBlock() instanceof CoinPileBlock pile) {
                if (pile.coins >= 6) return InteractionResult.PASS;
                next = COIN_PILES[pile.coins].withPropertiesOf(clicked);
            } else {
                at = pos.relative(context.getClickedFace());
                BlockState there = level.getBlockState(at);
                boolean water = there.getFluidState().getType() == Fluids.WATER && there.getFluidState().isSource();
                if (!there.isAir() && !(water && there.getBlock() == net.minecraft.world.level.block.Blocks.WATER)) return InteractionResult.PASS;
                next = COIN_PILES[0].defaultBlockState().setValue(CoinPileBlock.FACING, context.getHorizontalDirection().getOpposite())
                        .setValue(CoinPileBlock.WATERLOGGED, water);
                if (!next.canSurvive(level, at)) return InteractionResult.PASS;
            }
            if (!level.isClientSide()) {
                BlockPos target = at;
                level.setBlock(target, next, Block.UPDATE_ALL);
                SoundEvents.WOOD.placeSound().ifPresent(s -> level.playSound(null, target, s, SoundSource.NEUTRAL, 1.0F, 1.0F));
                // gasta até no criativo, como no original
                context.getItemInHand().shrink(1);
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** As orelhas: na cabeça, o disfarce de goblin (sem ícone nem partículas). */
    static final class Ears extends Item {
        Ears(Item.Properties properties) {
            super(properties);
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @org.jspecify.annotations.Nullable EquipmentSlot slot) {
            if (slot == EquipmentSlot.HEAD && owner instanceof LivingEntity living) {
                living.addEffect(new MobEffectInstance(DISGUISE, 2, 0, false, false, false));
            }
        }
    }

    /** O disfarce de goblin: só uma marca, que os goblins respeitam. */
    static final class Disguise extends MobEffect {
        Disguise() {
            super(MobEffectCategory.BENEFICIAL, 0x668312);
        }
    }

    // ---------------------------------------------------------------- morte do xamã

    /** O crânio do xamã cai meio bloco acima de onde ele some (no fim da morte, 1 s depois), como no original. */
    public static void dropShamanSkull(ServerLevel level, Entity shaman) {
        net.minecraft.world.entity.item.ItemEntity item = new net.minecraft.world.entity.item.ItemEntity(level, shaman.getX(), shaman.getY() + 0.5, shaman.getZ(),
                new ItemStack(SHAMAN_SKULL));
        item.setPickUpDelay(10);
        level.addFreshEntity(item);
    }

    /** Qual item desenha cada tiro de bomba (e a bola de terra do yeti do deserto). */
    public static @org.jspecify.annotations.Nullable Item ballItem(BeastBall.Type type) {
        return switch (type) {
            case BOMB -> BOMB;
            case FIRE_BOMB -> FIRE_BOMB;
            case GAS_BOMB -> GAS_BOMB;
            case DIRT -> LuminousItems.DIRT_BALL;
            case WIND, BABY_WIND -> RareBeastItems.WIND_ITEM;
            case CRIMSON_SPIT -> RareBeastItems.CRIMSON_SHOT;
            case WARPED_SPIT -> RareBeastItems.WARPED_SHOT;
            case HEALING -> TavernItems.HEALING_BALL;
            default -> null;
        };
    }
}
