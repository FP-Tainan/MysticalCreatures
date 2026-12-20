package net.mysticalcreatures.entity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ServerLevelAccessor;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * O kodama: troca ametista por uma muda sorteada e chocalha no crepúsculo. Quem nasce tem a variante tirada da posição e
 * da semente do mundo, como no original.
 */
final class Kodamas {
    private Kodamas() {}

    /** Ticks da troca: a muda sai 49 ticks depois de pegar a ametista. */
    private static final int BARTER_DONE = 50;

    static void goals(Creature mob, GoalSelector goals) {
        // o estado é lido na hora: as metas nascem dentro do construtor do Mob, antes dele
        Creature kodama = mob;
        goals.addGoal(0, new FloatGoal(mob));
        goals.addGoal(1, new PanicGoal(mob, 1.5) {
            // o susto no meio da troca derruba a ametista e cancela a troca
            @Override
            public void start() {
                super.start();
                if (kodama.petState().barter > 0 && kodama.level() instanceof ServerLevel level) {
                    kodama.petState().barter = 0;
                    kodama.spawnAtLocation(level, Items.AMETHYST_SHARD);
                    kodama.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                    if (kodama.action() == Creature.Action.BARTER) kodama.setAction(Creature.Action.NONE);
                }
            }
        });
        goals.addGoal(5, new WaterAvoidingRandomStrollGoal(mob, 1.0) {
            @Override
            public boolean canUse() {
                return kodama.petState().barter <= 0 && kodama.petState().rattle <= 0 && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return kodama.petState().barter <= 0 && kodama.petState().rattle <= 0 && super.canContinueToUse();
            }
        });
        goals.addGoal(6, new LookAtPlayerGoal(mob, Player.class, 8.0F, 1.0F));
        goals.addGoal(7, new RandomLookAroundGoal(mob));
    }

    /** Variante 2 a 5 tirada da posição e da semente do mundo (o mesmo bloco no mesmo mundo dá a mesma). */
    static void pickVariant(Creature mob, ServerLevelAccessor level) {
        long seed = mob.blockPosition().asLong() ^ level.getLevel().getSeed();
        mob.setVariant(RandomSource.create(seed).nextInt(4) + 1);
    }

    private static boolean panicking(Creature mob) {
        return mob.getLastHurtByMob() != null || mob.isFreezing() || mob.isOnFire();
    }

    private static void sound(Creature mob, ServerLevel level, String type, SoundSource source, float volume, float pitch) {
        SoundEvent event = MysticalCreatures.sound(mob.kind(), type);
        if (event != null) level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), event, source, volume, pitch);
    }

    /** Com uma ametista na mão, começa a troca. */
    private static void startBarter(Creature mob, ServerLevel level) {
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.AMETHYST_SHARD));
        mob.petState().barter = 1;
        sound(mob, level, "ambient", SoundSource.NEUTRAL, 0.7F, 1.2F);
        mob.setAction(Creature.Action.BARTER);
    }

    /** A muda: qualquer uma da tag de mudas, menos as azaleias. */
    private static void finishBarter(Creature mob, ServerLevel level) {
        mob.petState().barter = 0;
        mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        if (mob.action() == Creature.Action.BARTER) mob.setAction(Creature.Action.NONE);
        List<Item> pool = new ArrayList<>();
        level.registryAccess().lookupOrThrow(Registries.ITEM).get(ItemTags.SAPLINGS).ifPresent(set -> {
            for (Holder<Item> holder : set) {
                if (!holder.value().equals(Items.AZALEA) && !holder.value().equals(Items.FLOWERING_AZALEA)) pool.add(holder.value());
            }
        });
        if (pool.isEmpty()) {
            mob.spawnAtLocation(level, new ItemStack(Items.OAK_SAPLING), 0.35F);
            return;
        }
        mob.spawnAtLocation(level, new ItemStack(pool.get(mob.getRandom().nextInt(pool.size()))), 0.35F);
        sound(mob, level, "rattle", SoundSource.NEUTRAL, 0.8F, 1.0F);
    }

    /**
     * Chocalha no crepúsculo (10% por tick entre 13000 e 13200, 0,1% no resto do dia) por 37 ticks, parado; o susto ou
     * sair do chão cortam. A troca anda um tick por vez até dar a muda.
     */
    static void tick(Creature mob, ServerLevel level) {
        Pets.State state = mob.petState();
        boolean panic = panicking(mob);
        if (!panic && state.rattle <= 0) {
            long time = level.getOverworldClockTime() % 24000L;
            float chance = time >= 13000L && time <= 13200L ? 0.1F : 0.001F;
            if (mob.getRandom().nextFloat() <= chance) {
                state.rattle = 38;
                sound(mob, level, "rattle", SoundSource.AMBIENT, 1.0F, 1.0F);
                mob.setAction(mob.getRandom().nextBoolean() ? Creature.Action.RATTLE : Creature.Action.RATTLE2);
            }
        }
        if (panic || state.rattle <= 0 || !mob.onGround()) state.rattle = 0;
        if (state.rattle > 0) state.rattle--;
        if (state.rattle <= 0 && (mob.action() == Creature.Action.RATTLE || mob.action() == Creature.Action.RATTLE2)) {
            mob.setAction(state.barter > 0 ? Creature.Action.BARTER : Creature.Action.NONE);
        }
        if (state.barter > 0 && ++state.barter >= BARTER_DONE) finishBarter(mob, level);
    }

    /** Ametista na mão de qualquer um começa a troca (se não está trocando). */
    static @Nullable InteractionResult interact(Creature mob, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(Items.AMETHYST_SHARD)) return null;
        if (mob.petState().barter > 0) return InteractionResult.SUCCESS;
        if (mob.level() instanceof ServerLevel level) {
            stack.consume(1, player);
            startBarter(mob, level);
        }
        return InteractionResult.SUCCESS;
    }

    /** Pega ametista do chão só livre: sem troca, sem chocalho, sem susto, no chão e de mão vazia. */
    static boolean wantsToPickUp(Creature mob, ItemStack stack) {
        Pets.State state = mob.petState();
        return stack.is(Items.AMETHYST_SHARD) && state.barter <= 0 && state.rattle <= 0 && !panicking(mob) && mob.onGround()
                && mob.getMainHandItem().isEmpty();
    }

    /** Da pilha tira uma; a última vem pelo jeito do jogo. As duas começam a troca. */
    static void pickUp(Creature mob, ServerLevel level, ItemEntity entity) {
        ItemStack stack = entity.getItem();
        if (stack.getCount() > 1) {
            stack.shrink(1);
            entity.setItem(stack);
        } else {
            mob.pickUpLikeMob(level, entity);
        }
        if (mob.petState().barter <= 0) startBarter(mob, level);
    }
}
