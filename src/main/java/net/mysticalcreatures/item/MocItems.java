package net.mysticalcreatures.item;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.moc.MocEgg;
import net.mysticalcreatures.entity.moc.MocMount;
import net.mysticalcreatures.world.WyvernLair;

/**
 * Os itens do Mo'Creatures que as criaturas da fatia 15 dão ou pedem: a quitina e os ferrões (com a armadura e as espadas
 * deles), os corações e as essências, o chicote, a espada de prata, o cajado do Covil das Serpes e os ovos.
 */
public final class MocItems {
    /** Os quatro escorpiões, na ordem das variantes deles: comum, das cavernas, do Nether e do gelo. */
    public static final List<String> SCORPIONS = List.of("dirt", "cave", "nether", "frost");
    public static final List<Item> CHITINS = new ArrayList<>(), STINGS = new ArrayList<>(), SWORDS = new ArrayList<>();
    /** Elmo, peitoral, calças e botas de cada um dos quatro. */
    public static final List<List<Item>> ARMORS = new ArrayList<>();
    public static Item WHIP, BIG_CAT_CLAW, SILVER_SWORD, PORTAL_STAFF;
    public static Item HEART_OF_DARKNESS, HEART_OF_FIRE, HEART_OF_UNDEAD;
    public static Item ESSENCE_DARKNESS, ESSENCE_FIRE, ESSENCE_UNDEAD, ESSENCE_LIGHT;
    /** Os ovos, na ordem de {@link MocEgg#CREATURES}; a variante vai no componente. */
    public static final List<Item> EGGS = new ArrayList<>();
    public static DataComponentType<Integer> EGG_VARIANT;
    public static DataComponentType<WyvernLair.Return> RETURN;
    private static final ToolMaterial SILVER = new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 250, 6.0F, 4.0F, 15, ItemTags.IRON_TOOL_MATERIALS);

    private MocItems() {}

    static void register() {
        EGG_VARIANT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, MysticalCreatures.id("egg_variant"),
                DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
        RETURN = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, MysticalCreatures.id("lair_return"),
                DataComponentType.<WyvernLair.Return>builder().persistent(WyvernLair.Return.CODEC).build());
        for (String scorpion : SCORPIONS) CHITINS.add(ModItems.register(scorpion + "_chitin", Item::new, new Item.Properties()));
        for (int i = 0; i < SCORPIONS.size(); i++) {
            int venom = i;
            // o ferrão também fere, mas se acaba em poucos golpes
            STINGS.add(ModItems.register(SCORPIONS.get(i) + "_scorpion_sting", p -> new Venomous(p, venom),
                    new Item.Properties().sword(ToolMaterial.GOLD, 3.0F, -2.4F).component(DataComponents.WEAPON, new Weapon(10, 0.0F)).component(DataComponents.LORE, DwarfItems.lore("venom_" + SCORPIONS.get(i)))));
        }
        for (int i = 0; i < SCORPIONS.size(); i++) {
            int venom = i;
            SWORDS.add(ModItems.register(SCORPIONS.get(i) + "_scorpion_sword", p -> new Venomous(p, venom),
                    new Item.Properties().sword(ToolMaterial.IRON, 3.0F, -2.4F).component(DataComponents.LORE, DwarfItems.lore("venom_" + SCORPIONS.get(i)))));
        }
        for (int i = 0; i < SCORPIONS.size(); i++) ARMORS.add(armor(i));
        SILVER_SWORD = ModItems.register("silver_sword", Item::new, new Item.Properties().sword(SILVER, 3.0F, -2.4F).component(DataComponents.LORE, DwarfItems.lore("silver_sword")));
        BIG_CAT_CLAW = ModItems.register("big_cat_claw", Item::new, new Item.Properties());
        WHIP = ModItems.register("whip", Whip::new, new Item.Properties().durability(24).component(DataComponents.LORE, DwarfItems.lore("whip")));
        HEART_OF_DARKNESS = ModItems.register("heart_of_darkness", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
        HEART_OF_FIRE = ModItems.register("heart_of_fire", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
        HEART_OF_UNDEAD = ModItems.register("heart_of_undead", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
        ESSENCE_DARKNESS = essence("essence_of_darkness", Rarity.RARE);
        ESSENCE_FIRE = essence("essence_of_fire", Rarity.RARE);
        ESSENCE_UNDEAD = essence("essence_of_undead", Rarity.RARE);
        ESSENCE_LIGHT = essence("essence_of_light", Rarity.EPIC);
        PORTAL_STAFF = ModItems.register("wyvern_portal_staff", PortalStaff::new, new Item.Properties().durability(3).rarity(Rarity.EPIC).component(DataComponents.LORE, DwarfItems.lore("portal_staff")));
        for (int i = 0; i < MocEgg.CREATURES.length; i++) {
            int species = i;
            EGGS.add(ModItems.register(MocEgg.CREATURES[i] + "_egg", p -> new Egg(p, species), new Item.Properties().stacksTo(16).component(EGG_VARIANT, 0)));
        }
    }

    private static Item essence(String id, Rarity rarity) {
        return ModItems.register(id, Item::new, new Item.Properties().stacksTo(16).rarity(rarity).component(DataComponents.LORE, DwarfItems.lore(id)));
    }

    private static List<Item> armor(int scorpion) {
        String name = SCORPIONS.get(scorpion);
        ResourceKey<EquipmentAsset> asset = ResourceKey.create(EquipmentAssets.ROOT_ID, MysticalCreatures.id(name + "_scorpion"));
        ArmorType[] types = {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS};
        String[] pieces = {"helmet", "chestplate", "leggings", "boots"};
        int[] defense = {2, 6, 5, 2};
        List<Item> set = new ArrayList<>();
        for (int i = 0; i < types.length; i++) {
            set.add(ModItems.register(name + "_scorpion_" + pieces[i], p -> new ScorpionArmor(p, scorpion), ModItems.armor(types[i], 15, defense[i], 12, 0.0F, 0.0F, SoundEvents.ARMOR_EQUIP_CHAIN, asset)
                    .component(DataComponents.LORE, DwarfItems.lore("scorpion_set_" + name))));
        }
        return set;
    }

    public static ItemStack egg(int species, int variant) {
        ItemStack stack = new ItemStack(EGGS.get(species));
        stack.set(EGG_VARIANT, variant);
        return stack;
    }

    /** Gasta a essência e devolve o frasco. */
    public static void bottle(Player player, InteractionHand hand, ItemStack stack) {
        if (player.hasInfiniteMaterials()) return;
        stack.shrink(1);
        ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
        if (stack.isEmpty()) player.setItemInHand(hand, bottle);
        else if (!player.getInventory().add(bottle)) player.drop(bottle, false, net.minecraft.util.Prediction.SERVER_ONLY);
    }

    /** O que o ferrão faz: veneno (comum), náusea (cavernas), fogo (Nether) ou lentidão (gelo). */
    public static class Venomous extends Item {
        private final int venom;

        public Venomous(Properties properties, int venom) {
            super(properties);
            this.venom = venom;
        }

        @Override
        public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            super.hurtEnemy(stack, target, attacker);
            switch (this.venom) {
                case 0 -> target.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0), attacker);
                case 1 -> target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0), attacker);
                case 2 -> target.igniteForSeconds(10.0F);
                default -> target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 0), attacker);
            }
        }
    }

    /** O conjunto completo dá um efeito: regeneração, visão noturna, resistência ao fogo ou respiração na água. */
    public static class ScorpionArmor extends Item {
        private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        private final int scorpion;

        public ScorpionArmor(Properties properties, int scorpion) {
            super(properties);
            this.scorpion = scorpion;
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @org.jspecify.annotations.Nullable EquipmentSlot slot) {
            super.inventoryTick(stack, level, owner, slot);
            if (slot != EquipmentSlot.CHEST || owner.tickCount % 50 != 0 || !(owner instanceof LivingEntity wearer)) return;
            for (EquipmentSlot piece : SLOTS) {
                if (!(wearer.getItemBySlot(piece).getItem() instanceof ScorpionArmor armor) || armor.scorpion != this.scorpion) return;
            }
            wearer.addEffect(switch (this.scorpion) {
                case 0 -> new MobEffectInstance(MobEffects.REGENERATION, 70, 0);
                case 1 -> new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0);
                case 2 -> new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 300, 0);
                default -> new MobEffectInstance(MobEffects.WATER_BREATHING, 300, 0);
            });
        }
    }

    /** Estalado no chão, manda sentar (ou levantar) as montarias do dono em volta. */
    public static class Whip extends Item {
        public Whip(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            Player player = context.getPlayer();
            if (player == null || !level.isEmptyBlock(context.getClickedPos().above()) || context.getClickedFace() == net.minecraft.core.Direction.DOWN) return InteractionResult.PASS;
            if (level instanceof ServerLevel server) {
                server.playSound(null, player.getX(), player.getY(), player.getZ(), MysticalCreatures.sound("moc.whip"), SoundSource.PLAYERS, 0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
                server.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, context.getClickLocation().x, context.getClickLocation().y + 0.2, context.getClickLocation().z, 6, 0.2, 0.1, 0.2, 0.05);
                for (MocMount pet : MocMount.petsOf(player, 12.0)) pet.toggleSit();
                context.getItemInHand().hurtAndBreak(1, player, context.getHand().asEquipmentSlot());
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Leva ao Covil das Serpes e traz de volta, do portal de quartzo, para onde se estava. */
    public static class PortalStaff extends Item {
        public PortalStaff(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
            ItemStack stack = player.getItemInHand(hand);
            if (!WyvernLair.travel(server, stack)) return InteractionResult.FAIL;
            stack.hurtAndBreak(1, server, hand.asEquipmentSlot());
            return InteractionResult.SUCCESS;
        }
    }

    /** O ovo: posto no chão, choca. */
    public static class Egg extends Item {
        private final int species;

        public Egg(Properties properties, int species) {
            super(properties);
            this.species = species;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level instanceof ServerLevel server) {
                MocEgg.lay(server, player.position(), this.species, stack.getOrDefault(EGG_VARIANT, 0));
                server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CHICKEN_EGG, SoundSource.PLAYERS, 1.0F, 1.0F);
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            super.appendHoverText(stack, context, display, lines, flag);
            Kind kind = Kind.byId(MocEgg.CREATURES[this.species]);
            String texture = kind.variants.get(Math.floorMod(stack.getOrDefault(EGG_VARIANT, 0), kind.variants.size()));
            lines.accept(Component.translatable("variant.mysticalcreatures." + texture.substring(texture.indexOf('/') + 1)).withStyle(ChatFormatting.GRAY));
        }
    }
}
