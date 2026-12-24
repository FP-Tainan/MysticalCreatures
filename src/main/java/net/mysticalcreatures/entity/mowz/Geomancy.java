package net.mysticalcreatures.entity.mowz;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/** O chão erguido por geomancia (o espinho, o pilar, a pedra): sólido, feito do bloco de onde saiu, e se desfaz quando o tempo acaba. */
public abstract class Geomancy extends MagicEffect {
    private static final EntityDataAccessor<BlockState> BLOCK = SynchedEntityData.defineId(Geomancy.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<Integer> TIER = SynchedEntityData.defineId(Geomancy.class, EntityDataSerializers.INT);
    public static final TagKey<Block> USEABLE = TagKey.create(Registries.BLOCK, MysticalCreatures.id("geomancy_useable"));
    private static final byte CRUMBLE = 69;

    /** O porte da pedra: dele saem o som, o tremor e os cacos do fim. */
    public enum Tier { NONE, SMALL, MEDIUM, LARGE, HUGE }

    /** Ticks até se desfazer; negativo = não se desfaz sozinho. */
    protected int left = 1200;

    protected Geomancy(EntityType<? extends Geomancy> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BLOCK, Blocks.DIRT.defaultBlockState());
        builder.define(TIER, 0);
    }

    public final BlockState block() {
        return this.entityData.get(BLOCK);
    }

    public final void setBlock(@Nullable BlockState state) {
        if (state != null && useable(state)) this.entityData.set(BLOCK, raised(state));
    }

    public final Tier tier() {
        return Tier.values()[this.entityData.get(TIER)];
    }

    public final void setTier(Tier tier) {
        this.entityData.set(TIER, tier.ordinal());
    }

    public static boolean useable(BlockState state) {
        return state.is(USEABLE);
    }

    /** O chão debaixo deste ponto, ou terra se a geomancia não o move. */
    static BlockState ground(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return useable(state) ? state : Blocks.DIRT.defaultBlockState();
    }

    /** Como o bloco sai do chão: a grama sobe como terra, a areia compactada, o minério como a pedra em volta e a laje inteira. */
    static BlockState raised(BlockState state) {
        if (state.getBlock() instanceof SlabBlock) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            if (id.getPath().endsWith("_slab")) {
                String whole = id.getPath().substring(0, id.getPath().length() - 5);
                state = BuiltInRegistries.BLOCK.getOptional(id.withPath(whole.endsWith("brick") ? whole + "s" : whole)).map(Block::defaultBlockState).orElse(state);
            }
        }
        if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MYCELIUM) || state.is(Blocks.PODZOL) || state.is(Blocks.DIRT_PATH)) return Blocks.DIRT.defaultBlockState();
        if (state.is(BlockTags.NYLIUM)) return Blocks.NETHERRACK.defaultBlockState();
        if (state.is(Blocks.RED_SAND)) return Blocks.RED_SANDSTONE.defaultBlockState();
        if (state.is(Blocks.SAND) || state.is(Blocks.SUSPICIOUS_SAND)) return Blocks.SANDSTONE.defaultBlockState();
        if (state.is(Blocks.SOUL_SAND)) return Blocks.SOUL_SOIL.defaultBlockState();
        String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (!name.endsWith("_ore")) return state;
        return (name.startsWith("deepslate_") ? Blocks.DEEPSLATE : name.startsWith("nether_") ? Blocks.NETHERRACK : Blocks.STONE).defaultBlockState();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level && this.left >= 0 && --this.left < 0 && !this.isRemoved()) this.crumble(level);
    }

    /** Quantos cacos grandes voam no fim. */
    protected float shards() {
        return 1.0F;
    }

    /** Desfaz-se em cacos. */
    public void crumble(ServerLevel level) {
        level.broadcastEntityEvent(this, CRUMBLE);
        switch (this.tier()) {
            case NONE, SMALL -> {
                this.rumble("geomancy.hitsmall", 0.9F);
                this.rumble("geomancy.rockbreak", 1.0F);
            }
            case MEDIUM -> {
                this.rumble("geomancy.hitsmall", 0.7F);
                this.rumble("geomancy.breakmedium3", 1.5F);
            }
            case LARGE -> {
                this.rumble("geomancy.hitbig", 1.0F);
                this.rumble("geomancy.breakmedium", 0.9F);
                this.shatter(level, 15.0F, 5.0F, 2.0F);
            }
            case HUGE -> {
                this.rumble("geomancy.hitbig", 0.5F);
                this.rumble("geomancy.breaklarge", 0.5F);
                this.shatter(level, 20.0F, 7.0F, 2.5F);
            }
        }
        this.discard();
    }

    protected final void rumble(String event, float pitch) {
        this.sound(event, 1.5F, pitch + this.random.nextFloat() * 0.25F - 0.125F);
    }

    private void shatter(ServerLevel level, float radius, float count, float spread) {
        Shake.send(level, this.position(), radius, 0.05F, 0, 20);
        for (int i = 0; i < count * this.shards(); i++) {
            Vec3 at = this.burst(spread).add(0.0, this.getBbHeight() / 4.0F, 0.0);
            PopBlock.fling(level, this.position().add(at.x, at.y + 0.5, at.z), this.block(), new Vec3(at.x * 0.3, 0.2 + this.random.nextFloat() * 0.6, at.z * 0.3));
        }
    }

    /** Um ponto qualquer em volta, até esta distância. */
    protected final Vec3 burst(double far) {
        return new Vec3(this.random.nextFloat() * far, 0.0, 0.0).yRot((float) (this.random.nextFloat() * 2.0 * Math.PI)).xRot((float) (this.random.nextFloat() * 2.0 * Math.PI));
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event != CRUMBLE) {
            super.handleEntityEvent(event);
            return;
        }
        this.chips();
    }

    /** As lascas do fim. */
    protected void chips() {
        for (int i = 0; i < 40.0F * this.getBbWidth(); i++) {
            Vec3 at = this.burst(0.7 * this.getBbWidth());
            this.level().addParticle(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, this.block()), this.getX() + at.x, this.getY() + 0.5 + at.y + this.getBbHeight() / 2.0F, this.getZ() + at.z, at.x, at.y, at.z);
        }
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return true;
    }

    /** O que salta do chão em volta quando algo o rasga. */
    static void dig(Entity source, BlockState state, int count, double near, double spread, double up, double leap, Vec3 push, int life) {
        net.minecraft.util.RandomSource random = source.getRandom();
        for (int i = 0; i < count; i++) {
            Vec3 at = new Vec3(near + random.nextFloat() * spread, 0.0, 0.0).yRot(random.nextFloat() * (float) Math.PI * 2.0F);
            Vec3 way = at.normalize().scale(random.nextGaussian() * 0.12).yRot(random.nextFloat() * 0.2F - 0.1F).add(0.0, random.nextDouble() * leap + up, 0.0).add(push);
            source.level().addParticle(Rubble.fly(state, 0.4 + random.nextGaussian() * 0.3, life + random.nextInt(6)), source.getX() + at.x, source.getY() + 0.1, source.getZ() + at.z, way.x, way.y, way.z);
        }
    }
}
