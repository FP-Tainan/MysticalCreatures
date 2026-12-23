package net.mysticalcreatures.entity;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.mysticalcreatures.item.DwarfItems;

/**
 * As gemas que os aldeões anões pedem (Dwarfs Tyranny, fatia 14) e o que eles dão em troca: a cada dia, um em dez acorda
 * querendo uma; quem a entrega ganha o valor dela em reputação, o dobro em XP e um item da tabela do valor.
 */
final class DwarfGems {
    /** Um item da troca: peso no sorteio e quantidade. */
    record Reward(Item item, int weight, int min, int max) {}

    private static final String[] TABLES = {
            """
            coal 14 4 8;raw_iron 12 2 4;raw_copper 10 4 8;redstone 8 4 8;lapis_lazuli 6 3 6;amethyst_shard 6 2 4;flint 2 3 6;tuff 2 8 16;calcite 2 8 16;dripstone_block 2 6 12;\
            iron_pickaxe 6 1 1;iron_shovel 4 1 1;iron_axe 4 1 1;shears 3 1 1;bucket 3 1 1;torch 4 8 16;bread 3 2 4;string 3 3 6;bone 2 3 6;name_tag 1 1 1;saddle 1 1 1;glow_berries 2 2 4""",
            """
            raw_iron 12 3 6;iron_ingot 10 2 4;raw_gold 8 2 3;lapis_lazuli 8 4 8;redstone 8 6 12;amethyst_shard 6 3 6;obsidian 10 2 4;iron_pickaxe 6 1 1;iron_axe 4 1 1;\
            iron_sword 4 1 1;iron_shovel 3 1 1;shield 3 1 1;name_tag 4 1 1;saddle 3 1 1;golden_apple 2 1 1;iron_horse_armor 2 1 1;moss_block 2 4 8;glow_ink_sac 2 1 3;rail 3 8 16""",
            """
            iron_ingot 14 3 6;gold_ingot 10 2 4;obsidian 14 3 6;lapis_lazuli 8 6 10;amethyst_shard 8 4 8;pointed_dripstone 6 4 8;iron_pickaxe 6 1 1;iron_axe 4 1 1;iron_sword 4 1 1;\
            compass 3 1 1;clock 3 1 1;name_tag 6 1 1;saddle 4 1 1;golden_apple 3 1 1;iron_horse_armor 3 1 1;golden_horse_armor 2 1 1;music_disc_13 1 1 1;music_disc_cat 1 1 1"""};
    private static List<List<Reward>> rewards = List.of();

    private DwarfGems() {}

    static List<Reward> rewards(int value) {
        if (rewards.isEmpty()) {
            rewards = java.util.Arrays.stream(TABLES).map(table -> java.util.Arrays.stream(table.split(";")).map(line -> {
                String[] parts = line.strip().split(" ");
                Item item = BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace(parts[0])).orElseThrow(() -> new IllegalStateException("item da troca: " + parts[0]));
                return new Reward(item, Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
            }).toList()).toList();
        }
        return rewards.get(Math.clamp(value, 1, 3) - 1);
    }

    /** O que o anão dá por uma gema deste valor (de 1 a 3). */
    static ItemStack reward(int value, RandomSource random) {
        List<Reward> table = rewards(value);
        int roll = random.nextInt(table.stream().mapToInt(Reward::weight).sum());
        for (Reward reward : table) {
            roll -= reward.weight();
            if (roll < 0) return new ItemStack(reward.item(), random.nextIntBetweenInclusive(reward.min(), reward.max()));
        }
        return ItemStack.EMPTY;
    }

    /** A gema que o aldeão quer hoje. */
    static ItemStack request(RandomSource random) {
        List<Item> gems = DwarfItems.gems();
        return new ItemStack(gems.get(random.nextInt(gems.size())));
    }
}
