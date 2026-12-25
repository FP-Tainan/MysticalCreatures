package net.mysticalcreatures.entity.brood;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.gamerules.GameRules;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** A aranha das cavernas traz nas costas a pedra do lugar: ametista, esmeralda ou, quanto mais fundo, diamante. A picada às vezes enrola a presa na teia. */
public final class CavernSpider extends WebSpider {
    /** Na ordem das variantes. */
    public enum Gem {
        AMETHYST(3, 1.4), EMERALD(1, 0.9), DIAMOND(2, 1.8);

        private final int weight;
        private final double deeper;

        Gem(int weight, double deeper) {
            this.weight = weight;
            this.deeper = deeper;
        }

        /** O peso desta a tal altura: cresce de y 48 até o fundo do mundo. */
        double weightAt(int y) {
            return this.weight * (1.0 + this.deeper * Math.clamp(1.0 - (y + 64.0) / 112.0, 0.0, 1.0));
        }

        public static Gem pick(RandomSource random, int y) {
            double sum = 0.0;
            for (Gem gem : values()) sum += gem.weightAt(y);
            double roll = random.nextDouble() * sum;
            for (Gem gem : values()) if ((roll -= gem.weightAt(y)) < 0.0) return gem;
            return AMETHYST;
        }
    }

    public CavernSpider(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    public Gem gem() {
        return Gem.values()[Math.floorMod(this.getVariant(), Gem.values().length)];
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        this.setVariant(Gem.pick(this.random, this.getBlockY()).ordinal());
        return result;
    }

    @Override
    protected void bite(ServerLevel level, LivingEntity victim) {
        if (this.random.nextInt(4) == 0) victim.addEffect(new MobEffectInstance(BroodEffects.WEBBED, 160), this);
    }

    /** A pedra só cai para quem a mata com as próprias mãos; a mais rara, menos vezes. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        if (!killedByPlayer || !level.getGameRules().get(GameRules.MOB_DROPS)) return;
        Item stone = switch (this.gem()) {
            case AMETHYST -> Items.AMETHYST_SHARD;
            case EMERALD -> Items.EMERALD;
            case DIAMOND -> Items.DIAMOND;
        };
        float chance = switch (this.gem()) {
            case AMETHYST -> 0.4F;
            case EMERALD -> 0.2F;
            case DIAMOND -> 0.05F;
        };
        if (this.random.nextFloat() < chance) this.spawnAtLocation(level, new ItemStack(stone, this.gem() == Gem.AMETHYST ? 1 + this.random.nextInt(2) : 1));
    }
}
