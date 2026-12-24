package net.mysticalcreatures.entity.saint;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;

import net.mysticalcreatures.block.SaintEggs;
import net.mysticalcreatures.item.SaintItems;

/** O que a Ivy compra e vende, em esmeraldas; a lista é deste mod. */
final class IvyTrades {
    private IvyTrades() {}

    static void fill(MerchantOffers offers, RandomSource random) {
        // a comida com que se amansa dragão está sempre no balcão
        offers.add(sells(1, Items.SALMON, 6, 12));
        offers.add(sells(1, Items.BEEF, 5, 12));
        // os despojos raros também têm sempre comprador
        offers.add(buys(SaintItems.RAEVYX_WINGTALON, 1, 6, 8));
        offers.add(buys(SaintItems.RAEVYX_WING_HIDE, 2, 5, 8));
        offers.add(buys(SaintItems.IGNIVORUS_WING_HIDE, 1, 8, 8));
        offers.add(buys(SaintItems.IGNIVORUS_TOOTH, 1, 16, 4));
        offers.add(buys(SaintItems.IGNIVORUS_HEART, 1, 40, 2));
        List<MerchantOffer> pool = new ArrayList<>();
        pool.add(sells(1, Items.PUFFERFISH, 3, 8));
        pool.add(sells(1, Items.TROPICAL_FISH, 4, 8));
        pool.add(sells(3, Items.CHORUS_FRUIT, 4, 6));
        pool.add(sells(6, Items.SADDLE, 1, 3));
        pool.add(sells(2, Items.GOLDEN_CARROT, 4, 8));
        pool.add(sells(1, Items.ARROW, 16, 12));
        pool.add(sells(5, Items.NAME_TAG, 1, 3));
        pool.add(sells(4, SaintItems.BUCKET_OF_MOOP, 1, 4));
        pool.add(buys(SaintItems.MOSSBACK, 1, 2, 8));
        pick(offers, pool, random, 3);
        List<MerchantOffer> eggs = new ArrayList<>();
        SaintEggs.EGGS.forEach((breed, egg) -> eggs.add(buys(egg, 1, breed == Breed.IGNIVORUS ? 48 : 20 + breed.hatch / 3000, 3)));
        pick(offers, eggs, random, 2);
        Breed tame = random.nextBoolean() ? Breed.STEGONAUT : Breed.CINDERVANE;
        offers.add(sells(48, SaintEggs.EGGS.get(tame), 1, 1));
    }

    private static void pick(MerchantOffers offers, List<MerchantOffer> pool, RandomSource random, int count) {
        for (int i = 0; i < count && !pool.isEmpty(); i++) offers.add(pool.remove(random.nextInt(pool.size())));
    }

    private static MerchantOffer sells(int price, ItemLike item, int count, int stock) {
        return new MerchantOffer(new ItemCost(Items.EMERALD, price), new ItemStack(item, count), stock, 2, 0.05F);
    }

    private static MerchantOffer buys(ItemLike item, int count, int price, int stock) {
        return new MerchantOffer(new ItemCost(item, count), new ItemStack(Items.EMERALD, price), stock, 4, 0.05F);
    }
}
