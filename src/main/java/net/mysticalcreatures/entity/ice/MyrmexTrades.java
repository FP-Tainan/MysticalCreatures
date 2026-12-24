package net.mysticalcreatures.entity.ice;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;
import net.mysticalcreatures.item.BeastItems;

import net.mysticalcreatures.item.MyrmexItems;

/** O que cada casta troca. A moeda é a resina da raça dela; as listas são deste mod. */
final class MyrmexTrades {
    private MyrmexTrades() {}

    static void fill(Myrmex seller, MerchantOffers offers, RandomSource random) {
        Item resin = MyrmexItems.RESIN.get(seller.breed());
        boolean jungle = seller.isJungle();
        List<MerchantOffer> pool = new ArrayList<>();
        int pick = 5;
        switch (seller) {
            case MyrmexQueen queen -> {
                int[] price = {10, 20, 40, 30, 60}, stock = {10, 8, 3, 5, 1};
                for (MyrmexEgg.Caste caste : MyrmexEgg.Caste.values()) pool.add(offer(resin, price[caste.ordinal()], MyrmexItems.egg(jungle, caste), stock[caste.ordinal()]));
                pool.add(offer(resin, 16, new ItemStack(MyrmexItems.SWARMS.get(seller.breed())), 2));
                pick = pool.size();
            }
            case MyrmexSwarmer swarmer -> {
                return;
            }
            case MyrmexRoyal royal -> {
                pool.add(sells(resin, 3, Items.HONEYCOMB, 8, 5));
                pool.add(sells(resin, 6, Items.EXPERIENCE_BOTTLE, 2, 6));
                pool.add(sells(resin, 9, Items.AMETHYST_SHARD, 8, 4));
                pool.add(sells(resin, 12, Items.DIAMOND, 1, 3));
                pool.add(sells(resin, 5, jungle ? Items.EMERALD : Items.QUARTZ, jungle ? 2 : 12, 4));
                pool.add(buys(Items.GOLD_INGOT, 3, resin, 1, 6));
                pool.add(buys(Items.ENDER_PEARL, 2, resin, 3, 4));
                pool.add(buys(BeastItems.PIXIE_DUST, 4, resin, 1, 5));
                pool.add(enchanted(seller, random, resin, 8, jungle ? Items.BOW : Items.CROSSBOW));
            }
            case MyrmexSentinel sentinel -> {
                pool.add(buys(Items.SPIDER_EYE, 10, resin, 1, 6));
                pool.add(buys(Items.PUFFERFISH, 2, resin, 2, 4));
                pool.add(buys(Items.ROTTEN_FLESH, 24, resin, 1, 6));
                pool.add(sells(resin, 2, Items.REDSTONE, 6, 5));
                pool.add(sells(resin, 3, Items.ARROW, 16, 6));
                pool.add(sells(resin, 8, MyrmexItems.STINGER, 1, 2));
                pool.add(enchanted(seller, random, resin, 6, Items.IRON_SWORD));
            }
            case MyrmexSoldier soldier -> {
                pool.add(buys(Items.BONE, 7, resin, 1, 8));
                pool.add(buys(Items.GUNPOWDER, 5, resin, 1, 6));
                pool.add(buys(Items.FEATHER, 16, resin, 1, 5));
                pool.add(buys(Items.IRON_INGOT, 4, resin, 1, 6));
                pool.add(sells(resin, 2, jungle ? Items.RABBIT_FOOT : Items.CACTUS, jungle ? 1 : 8, 5));
                pool.add(sells(resin, 4, MyrmexItems.CHITIN.get(seller.breed()), 2, 6));
                pool.add(enchanted(seller, random, resin, 5, Items.IRON_CHESTPLATE));
            }
            default -> {
                pool.add(buys(jungle ? Items.MUD : Items.SAND, 64, resin, 1, 5));
                pool.add(buys(Items.BONE_MEAL, 20, resin, 1, 5));
                pool.add(buys(Items.SUGAR, 15, resin, 1, 5));
                pool.add(buys(Items.WHEAT_SEEDS, 32, resin, 1, 5));
                pool.add(sells(resin, 1, jungle ? Items.MELON_SLICE : Items.DEAD_BUSH, jungle ? 16 : 8, 6));
                pool.add(sells(resin, 2, Items.GOLD_NUGGET, 12, 5));
                pool.add(sells(resin, 1, jungle ? Items.COCOA_BEANS : Items.TERRACOTTA, jungle ? 8 : 16, 6));
                pool.add(sells(resin, 2, Items.HONEY_BOTTLE, 1, 4));
            }
        }
        while (!pool.isEmpty() && pick-- > 0) offers.add(seller instanceof MyrmexQueen ? pool.removeFirst() : pool.remove(random.nextInt(pool.size())));
    }

    private static MerchantOffer offer(ItemLike pay, int count, ItemStack get, int uses) {
        return new MerchantOffer(new ItemCost(pay, count), Optional.empty(), get, uses, 1, 0.05F);
    }

    private static MerchantOffer buys(ItemLike wanted, int count, Item resin, int pays, int uses) {
        return offer(wanted, count, new ItemStack(resin, pays), uses);
    }

    private static MerchantOffer sells(Item resin, int price, ItemLike sold, int count, int uses) {
        return offer(resin, price, new ItemStack(sold, count), uses);
    }

    /** Uma peça encantada: quanto melhor o encanto, mais resina. */
    private static MerchantOffer enchanted(Myrmex seller, RandomSource random, Item resin, int price, Item sold) {
        int power = 5 + random.nextInt(15);
        var enchantments = seller.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(EnchantmentTags.ON_TRADED_EQUIPMENT);
        ItemStack stack = EnchantmentHelper.enchantItem(random, new ItemStack(sold), power, seller.registryAccess(), enchantments);
        return offer(resin, Math.min(price + power, 64), stack, 2);
    }
}
