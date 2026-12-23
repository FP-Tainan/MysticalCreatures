package net.mysticalcreatures.entity.prim;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.entity.Creature;

/** O mercador viajante: passa de vez em quando, compra comida e vende de tudo um pouco; um bloco de esmeralda o convence a ficar. */
public class TravelingMerchant extends PrimTrader {
    private static final Item COIN = Items.EMERALD;
    private static final List<Trade> FOOD = List.of(buys(COIN, Items.CARROT, 10, 14), buys(COIN, Items.BREAD, 4, 6), buys(COIN, Items.APPLE, 4, 6), buys(COIN, Items.COOKED_BEEF, 4, 6),
            buys(COIN, Items.COOKED_CHICKEN, 5, 7), buys(COIN, Items.COOKED_RABBIT, 3, 5), buys(COIN, Items.COOKED_PORKCHOP, 4, 6), buys(COIN, Items.COOKED_MUTTON, 3, 5));
    private static final List<Trade> COMMON = List.of(sells(COIN, Items.PUMPKIN_SEEDS, 8, 10), sells(COIN, Items.MELON_SEEDS, 8, 10), sells(COIN, Items.GOLD_INGOT, 8, 10), sells(COIN, Items.ARROW, 10, 15),
            sells(COIN, Items.SLIME_BALL, 4, 7), sells(COIN, Items.COCOA_BEANS, 6, 8), sells(COIN, Items.BEETROOT_SEEDS, 10, 16), sells(COIN, Items.PAPER, 26, 38), sells(COIN, Items.FLINT, 8, 10), sells(COIN, Items.SNOWBALL, 14, 16));
    private static final List<Trade> UNCOMMON = List.of(sells(COIN, Items.BONE, 8, 10), sells(COIN, Items.FIRE_CHARGE, 8, 10), sells(COIN, Items.IRON_INGOT, 7, 10), sells(COIN, Items.ARROW, 10, 15), sells(COIN, Items.STRING, 15, 20),
            sells(COIN, Items.CLAY_BALL, 6, 10), sells(COIN, Items.RABBIT_FOOT, 2, 3), sells(COIN, Items.REDSTONE, 3, 6), sells(COIN, Items.BLAZE_POWDER, 4, 6), sells(COIN, Items.BOOK, 4, 6));
    private static final List<Trade> RARE = List.of(sells(COIN, Items.ENDER_PEARL, 1, 1), costs(COIN, 1, 4, Items.EXPERIENCE_BOTTLE), costs(COIN, 2, 3, Items.DIAMOND), costs(COIN, 2, 4, Items.GHAST_TEAR),
            sells(COIN, Items.PRISMARINE_CRYSTALS, 4, 7), sells(COIN, Items.NAME_TAG, 5, 10), random -> sells(COIN, PotionContents.createItemStack(Items.TIPPED_ARROW, Potions.POISON), 10, 15).roll(random),
            costs(COIN, 4, 6, Items.SADDLE), sells(COIN, Items.CHORUS_FRUIT, 2, 3), costs(COIN, 1, 1, Items.GOLDEN_APPLE));

    public TravelingMerchant(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(8, new TemptGoal(this, 1.1, stack -> stack.is(Items.EMERALD), false));
    }

    @Override
    protected List<Trade> tradesFor(int level) {
        return switch (level) {
            case 1 -> {
                List<Trade> first = new ArrayList<>(this.pick(FOOD, 1));
                first.addAll(this.pick(COMMON, 2));
                yield first;
            }
            case 2 -> this.pick(UNCOMMON, 2);
            case 3 -> this.pick(RARE, 2);
            default -> List.of();
        };
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(Items.EMERALD_BLOCK) || this.isPersistenceRequired()) return super.mobInteract(player, hand);
        if (this.level() instanceof ServerLevel) {
            stack.consume(1, player);
            this.setPersistenceRequired();
            this.puff(ParticleTypes.HAPPY_VILLAGER, 8);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return !this.isPersistenceRequired();
    }
}
