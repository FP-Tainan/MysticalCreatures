package net.mysticalcreatures.entity.small;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Shearable;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.block.SmallBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.alex.AlexCreature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/**
 * O snuffle, bola de felpa das neves. A tesoura leva a felpa, que cresce em quinze a vinte minutos; a bola de slime muda o penteado; a
 * neve o deixa gelado, e o creme de magma ou o fogo o degelam.
 */
public final class Snuffle extends SmallCreature implements Shearable {
    /** O penteado, na ordem em que a bola de slime os troca. */
    public enum Hair { PLAIN, SHEEPDOG, PORO, HORSESHOE }

    private static final int FROSTY = NEXT, LICKING = NEXT << 1, SHIVER = 40;
    private int snowed;

    public Snuffle(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        BlockState floor = level.getBlockState(pos.below());
        return (floor.is(BlockTags.ANIMALS_SPAWNABLE_ON) || floor.is(BlockTags.SNOW)) && level.getRawBrightness(pos, 0) > 8;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.5));
        this.goalSelector.addGoal(2, new Mate(this, 1.0));
        this.goalSelector.addGoal(3, new TemptGoal(this, 1.1, stack -> stack.is(Items.BAKED_POTATO), false) {
            @Override
            public void start() {
                super.start();
                Snuffle.this.mark(LICKING, true);
            }

            @Override
            public void stop() {
                super.stop();
                Snuffle.this.mark(LICKING, false);
            }
        });
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    public Hair hair() {
        return Hair.values()[Math.floorMod(this.store(), Hair.values().length)];
    }

    public boolean isFrosty() {
        return this.marked(FROSTY);
    }

    public void setFrosty(boolean frosty) {
        this.mark(FROSTY, frosty);
    }

    private boolean inTheCold(ServerLevelAccessor level) {
        return level.getBiome(this.blockPosition()).value().coldEnoughToSnow(this.blockPosition(), level.getSeaLevel());
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setFrosty(this.inTheCold(level));
        if (reason != EntitySpawnReason.SPAWN_ITEM_USE && reason != EntitySpawnReason.BREEDING && this.random.nextInt(20) == 0) this.setAge(-CHILDHOOD);
        return data;
    }

    // ---------------------------------------------------------------- na mão

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.SLIME_BALL) && !this.isBaby()) {
            if (!this.level().isClientSide()) {
                this.setStore((this.store() + 1) % Hair.values().length);
                stack.consume(1, player);
                this.say("snuffle_style", 1.0F, 0.8F + this.random.nextFloat() * 0.4F);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.MAGMA_CREAM) && this.isFrosty()) {
            if (this.level() instanceof ServerLevel level) {
                this.setFrosty(false);
                stack.consume(1, player);
                this.playSound(SoundEvents.LAVA_EXTINGUISH, 0.7F, 1.6F);
                this.cloud(level, ParticleTypes.CLOUD, 5);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.BAKED_POTATO) && (this.isBaby() || this.canCourt() || this.getHealth() < this.getMaxHealth())) {
            if (this.level() instanceof ServerLevel level) {
                this.munch(player, stack, 4.0F);
                this.say("snuffle_slurp", 1.0F, 1.0F);
                if (this.isBaby()) this.setAge(Math.min(0, this.age() + CHILDHOOD / 10));
                else if (this.canCourt()) this.fallInLove(level);
            }
            return InteractionResult.SUCCESS;
        }
        InteractionResult result = this.clip(player, hand);
        return result != null ? result : super.mobInteract(player, hand);
    }

    @Override
    public boolean readyForShearing() {
        return this.isAlive() && !this.isBaby() && !this.isShorn();
    }

    @Override
    public void shear(ServerLevel level, SoundSource source, ItemStack tool) {
        level.playSound(null, this, SoundEvents.SHEEP_SHEAR, source, 1.0F, 1.0F);
        this.spawnAtLocation(level, new ItemStack(this.isFrosty() ? SmallBlocks.FROSTY_FLUFF : SmallBlocks.SNUFFLE_FLUFF), 1.0F);
        this.shear(18000 + this.random.nextInt(6000));
    }

    /** Dois gelados têm filhote gelado; um só, metade das vezes. */
    @Override
    protected void takeAfter(AlexCreature mother, AlexCreature father) {
        boolean one = ((Snuffle) mother).isFrosty(), other = ((Snuffle) father).isFrosty();
        this.setFrosty(one && other || (one || other) && this.random.nextBoolean());
    }

    // ---------------------------------------------------------------- a neve

    @Override
    protected boolean holds(MowzAnim anim) {
        return anim == MowzAnim.SNUFFLE_SHAKE;
    }

    /** Pega neve caindo, ou está enfiado em neve fofa. */
    private boolean isSnowedOn(ServerLevel level) {
        BlockPos pos = this.blockPosition();
        return level.getBlockState(pos).is(Blocks.POWDER_SNOW) || level.isRaining() && level.canSeeSky(pos) && this.inTheCold(level);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.isFrosty() && this.isOnFire()) {
            this.clearFire();
            this.setFrosty(false);
            this.playSound(SoundEvents.GENERIC_EXTINGUISH_FIRE, 0.7F, 1.6F);
        }
        if (this.tickCount % 20 != 0) return;
        this.snowed = !this.isFrosty() && this.isSnowedOn(level) ? this.snowed + 1 : 0;
        if (this.snowed < 4 || !this.idle() || !this.navigation.isDone() && this.snowed < 20) return;
        this.snowed = 0;
        this.navigation.stop();
        this.animate(MowzAnim.SNUFFLE_SHAKE);
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        if (anim != MowzAnim.SNUFFLE_SHAKE) return;
        if (tick % 6 == 0) {
            this.say("snuffle_shake", 1.0F, 0.8F + this.random.nextFloat() * 0.4F);
            level.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getEyeY(), this.getZ(), 8, 0.6, 0.2, 0.6, 0.03);
        }
        if (tick == SHIVER - 1) this.setFrosty(true);
    }

    @Override
    public boolean canFreeze() {
        return false;
    }

    // ---------------------------------------------------------------- desenho e gravação

    @Override
    protected void tickBody() {
        super.tickBody();
        if (this.level().isClientSide() && this.isFrosty() && this.moves() && this.random.nextInt(4) == 0) this.level().addParticle(ParticleTypes.SNOWFLAKE, this.getRandomX(0.4), this.getRandomY(), this.getRandomZ(0.4), 0.0, 0.0, 0.0);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.guard = this.isFrosty();
        look.hiding = this.isShorn();
        look.carrying = this.marked(LICKING);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.SHEEP_STEP, 0.15F, 1.0F);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Frosty", this.isFrosty());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setFrosty(input.getBooleanOr("Frosty", false));
    }
}
