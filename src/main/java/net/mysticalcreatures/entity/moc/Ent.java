package net.mysticalcreatures.entity.moc;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.gamerules.GameRules;
import net.mysticalcreatures.entity.Creature;

/** O ent: pacífico, só se fere com machado ou fogo, replanta por onde passa e atrai os bichos pequenos. */
public class Ent extends MocCreature {
    private static final Block[] FLOWERS = {Blocks.POPPY, Blocks.BLUE_ORCHID, Blocks.ALLIUM, Blocks.AZURE_BLUET, Blocks.RED_TULIP, Blocks.ORANGE_TULIP, Blocks.WHITE_TULIP,
            Blocks.PINK_TULIP, Blocks.OXEYE_DAISY};
    private static final Block[] TALL = {Blocks.SUNFLOWER, Blocks.LILAC, Blocks.TALL_GRASS, Blocks.LARGE_FERN, Blocks.ROSE_BUSH, Blocks.PEONY};

    public Ent(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(5, new MeleeAttackGoal(this, 1.0, true));
        this.goalSelector.addGoal(6, new RandomStrollGoal(this, 1.0, 80));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, damage);
        if (!(source.getEntity() instanceof Player player) || !player.getMainHandItem().is(ItemTags.AXES) || !super.hurtServer(level, source, damage)) return false;
        if (this.canAttack(player)) this.setTarget(player);
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target) {
        this.playMoc("goat_smack");
        bigSmack(this, target, 1.0F);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel level) || this.isNoAi() || !this.isAlive()) return;
        if (this.getTarget() == null && this.random.nextInt(500) == 0 && level.getGameRules().get(GameRules.MOB_GRIEFING)) this.plant(level);
        if (this.random.nextInt(100) == 0) this.attract(level);
    }

    /** Terra pisada vira grama; na grama com espaço, ele semeia o 3 por 3 com uma planta só. */
    public void plant(ServerLevel level) {
        BlockPos feet = this.blockPosition(), ground = feet.below();
        BlockState below = level.getBlockState(ground);
        if (below.is(Blocks.DIRT)) {
            level.setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState());
            return;
        }
        if (!below.is(Blocks.GRASS_BLOCK) || !level.isEmptyBlock(feet)) return;
        BlockState plant = this.pickPlant();
        int chance = plant.is(BlockTags.SAPLINGS) ? 10 : 3;
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-1, 0, -1), feet.offset(1, 0, 1))) {
            if (this.random.nextInt(chance) != 0 || !level.isEmptyBlock(pos) || !plant.canSurvive(level, pos)) continue;
            if (plant.getBlock() instanceof DoublePlantBlock) {
                if (level.isEmptyBlock(pos.above())) DoublePlantBlock.placeAt(level, plant.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), pos.immutable(), Block.UPDATE_ALL);
            } else {
                level.setBlockAndUpdate(pos, plant);
            }
        }
    }

    private BlockState pickPlant() {
        int roll = this.random.nextInt(20);
        Block block = roll < 8 ? this.random.nextBoolean() ? Blocks.SHORT_GRASS : Blocks.FERN
                : roll < 11 ? TALL[this.random.nextInt(TALL.length)]
                : roll < 14 ? Blocks.DANDELION
                : roll < 17 ? FLOWERS[this.random.nextInt(FLOWERS.length)]
                : roll < 18 ? Blocks.BROWN_MUSHROOM
                : roll < 19 ? Blocks.RED_MUSHROOM
                : this.getVariant() == 0 ? Blocks.OAK_SAPLING : Blocks.BIRCH_SAPLING;
        return block.defaultBlockState();
    }

    /** Até três bichos pequenos vêm para perto. */
    private void attract(ServerLevel level) {
        int count = 0, limit = this.random.nextInt(3) + 1;
        for (Animal animal : level.getEntitiesOfClass(Animal.class, this.getBoundingBox().inflate(8.0, 3.0, 8.0), a -> a.getBbWidth() < 0.6F && a.getBbHeight() < 0.6F)) {
            if (count++ >= limit) return;
            animal.getNavigation().moveTo(this, 1.0);
        }
    }
}
