package net.mysticalcreatures.entity.alex;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.item.AlexItems;
import org.jspecify.annotations.Nullable;

/**
 * O mungo: um cogumelo com pernas que cria cogumelos nas costas. O raio do olho faz crescer os iguais aos dele; morto com cinco nas costas,
 * incha, estoura, e o lugar em volta vira terra de cogumelos. Uma batata venenosa o faz desfazer o que ele e os outros mudaram.
 */
public final class Mungus extends AlexCreature {
    /** O cogumelo que ele carrega, com o chão e o bioma que a explosão deixa. */
    public enum Shroom {
        RED(Blocks.RED_MUSHROOM, Blocks.MYCELIUM, Biomes.MUSHROOM_FIELDS, "mungus_turns_mycelium"),
        BROWN(Blocks.BROWN_MUSHROOM, Blocks.MYCELIUM, Biomes.MUSHROOM_FIELDS, "mungus_turns_mycelium"),
        CRIMSON(Blocks.CRIMSON_FUNGUS, Blocks.CRIMSON_NYLIUM, Biomes.CRIMSON_FOREST, "mungus_turns_nylium"),
        WARPED(Blocks.WARPED_FUNGUS, Blocks.WARPED_NYLIUM, Biomes.WARPED_FOREST, "mungus_turns_nylium");

        public final Block block;
        final Block soil;
        final ResourceKey<Biome> biome;
        final String turns;

        Shroom(Block block, Block soil, ResourceKey<Biome> biome, String turns) {
            this.block = block;
            this.soil = soil;
            this.biome = biome;
            this.turns = turns;
        }

        static @Nullable Shroom of(ItemStack stack) {
            for (Shroom shroom : values()) if (stack.is(shroom.block.asItem())) return shroom;
            return null;
        }
    }

    private static final EntityDataAccessor<Integer> SHROOM = SynchedEntityData.defineId(Mungus.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<BlockPos>> BEAM = SynchedEntityData.defineId(Mungus.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    /** O mosquito bebeu dele: este não estoura mais. */
    private static final int SPENT = MARK;
    /** Quantos cogumelos cabem nas costas, quanto dura o raio e quanto descansa depois dele. */
    public static final int MOST = 5, BEAMS = 200, RESTS = 1200;
    private static final int BLAST = 19;
    private int beam, rest, search = 70, spores = 24000 + this.random.nextInt(24000);
    private boolean burst;
    private @Nullable BlockPos sought;

    public Mungus(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SHROOM, 0);
        builder.define(BEAM, Optional.empty());
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.mark(FLAG, this.random.nextBoolean());
        this.carry(this.random.nextBoolean() ? Shroom.RED : Shroom.BROWN, this.random.nextInt(2));
        return data;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.25));
        this.goalSelector.addGoal(2, new Mate(this, 1.0));
        this.goalSelector.addGoal(3, new TemptGoal(this, 1.0, this::isTempting, false));
        this.goalSelector.addGoal(4, new Fetch(this, this::wants, 2.5, item -> {
            Shroom shroom = Shroom.of(item.getItem());
            if (shroom == null) return;
            item.getItem().shrink(1);
            if (item.getItem().isEmpty()) item.discard();
            this.plant(shroom);
        }));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return Mungus.this.sought == null && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 15.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    // ---------------------------------------------------------------- os cogumelos

    public Shroom shroom() {
        return Shroom.values()[Math.clamp(this.entityData.get(SHROOM), 0, 3)];
    }

    /** Põe tantos deste nas costas. */
    public void carry(Shroom shroom, int count) {
        this.entityData.set(SHROOM, shroom.ordinal());
        this.setStore(count);
    }

    /** Leva os cinco cogumelos distorcidos que enfeitiçam o mosquito. */
    public boolean isRipe() {
        return this.shroom() == Shroom.WARPED && this.store() >= MOST && !this.isSpent();
    }

    public boolean isSpent() {
        return this.marked(SPENT);
    }

    /** O mosquito tomou o que nele estourava. */
    void drained() {
        this.mark(SPENT, true);
    }

    private boolean wants(ItemStack stack) {
        Shroom shroom = Shroom.of(stack);
        return shroom != null && this.store() < MOST && (this.store() == 0 || shroom == this.shroom());
    }

    private boolean isTempting(ItemStack stack) {
        return stack.is(AlexItems.MUNGAL_SPORES) || this.wants(stack);
    }

    private void plant(Shroom shroom) {
        this.mark(ACTIVE, false);
        this.carry(shroom, shroom == this.shroom() ? this.store() + 1 : 1);
        this.playSound(SoundEvents.MOOSHROOM_EAT, 1.0F, 1.0F);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Shroom shroom = Shroom.of(stack);
        if (shroom != null && this.wants(stack)) {
            if (!this.level().isClientSide()) {
                this.munch(player, stack, 2.0F);
                this.plant(shroom);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.POISONOUS_POTATO) && !this.isBaby() && !this.marked(ACTIVE)) {
            if (!this.level().isClientSide()) {
                this.munch(player, stack, 0.0F);
                this.mark(ACTIVE, true);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(AlexItems.MUNGAL_SPORES) && (this.isBaby() || this.canCourt())) {
            if (this.level() instanceof ServerLevel level) {
                this.munch(player, stack, 0.0F);
                if (this.isBaby()) this.setAge(Math.min(0, this.age() + CHILDHOOD / 10));
                else this.fallInLove(level);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.SHEARS) && this.store() > 0) {
            if (this.level() instanceof ServerLevel level) {
                this.spawnAtLocation(level, new ItemStack(this.shroom().block), this.getBbHeight());
                this.setStore(this.store() - 1);
                this.unbeam();
                this.playSound(SoundEvents.MOOSHROOM_SHEAR, 1.0F, 1.0F);
                stack.hurtAndBreak(1, player, hand);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    protected void takeAfter(AlexCreature mother, AlexCreature father) {
        this.mark(FLAG, this.random.nextBoolean());
        this.carry(((Mungus) (this.random.nextBoolean() ? mother : father)).shroom(), 0);
    }

    // ---------------------------------------------------------------- o raio

    public @Nullable BlockPos beam() {
        return this.entityData.get(BEAM).orElse(null);
    }

    private void unbeam() {
        this.entityData.set(BEAM, Optional.empty());
        this.sought = null;
        this.beam = 0;
        this.rest = RESTS;
    }

    /** Pronto para procurar outro cogumelo agora mesmo. */
    public void refresh() {
        this.rest = this.search = 0;
    }

    private boolean isMine(BlockPos pos) {
        return this.level().getBlockState(pos).is(this.shroom().block);
    }

    private boolean sees(BlockPos pos) {
        Vec3 at = Vec3.atCenterOf(pos);
        return this.isOpen(at) || this.sight(at).getBlockPos().equals(pos);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.rest > 0) this.rest--;
        if (!this.isBaby() && --this.spores <= 0) {
            this.spores = 24000 + this.random.nextInt(24000);
            this.spawnAtLocation(level, new ItemStack(AlexItems.MUNGAL_SPORES));
            this.playSound(SoundEvents.CHICKEN_EGG, 1.0F, 0.7F);
        }
        if (this.marked(ACTIVE) && this.lean(Lean.SWELL) >= 10.0F) {
            // incha até onde dá, solta o ar, e o bioma volta a ser o que era
            this.mark(ACTIVE, false);
            this.level().levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, this.blockPosition(), 15);
            this.playSound(SoundEvents.PUFFER_FISH_BLOW_OUT, 1.5F, 0.6F);
            this.turnBiome(level, null);
        }
        if (this.beam() != null) this.shine(level, this.beam());
        else if (this.sought != null) this.approach();
        else if (this.rest == 0 && this.store() > 0 && !this.isInLove() && --this.search <= 0) {
            this.search = 70 + this.random.nextInt(150);
            this.sought = Liquid.closest(this, 14, 5, this::isMine);
            this.beam = 0;
        }
    }

    private void approach() {
        if (!this.isMine(this.sought) || ++this.beam > 300) {
            this.sought = null;
            return;
        }
        if (this.sees(this.sought) && Vec3.atCenterOf(this.sought).distanceToSqr(this.position()) < 196.0) {
            this.navigation.stop();
            this.beam = 0;
            this.entityData.set(BEAM, Optional.of(this.sought));
        } else if (this.tickCount % 20 == 0) {
            this.navigation.moveTo(this.sought.getX() + 0.5, this.sought.getY(), this.sought.getZ() + 0.5, 1.0);
        }
    }

    private void shine(ServerLevel level, BlockPos target) {
        if (!this.isMine(target) || !this.sees(target)) {
            this.unbeam();
            return;
        }
        this.navigation.stop();
        Vec3 at = Vec3.atCenterOf(target), way = at.subtract(this.position());
        this.steer(way.x, way.z, 15.0F);
        this.getLookControl().setLookAt(at.x, target.getY() + 0.15, at.z, 90.0F, 90.0F);
        if (this.beam % 20 == 0) this.voice("mungus_laser_loop", 1.0F, 1.0F);
        if (this.beam % 4 == 0) {
            Vec3 on = this.position().add(0.0, 1.0, 0.0).lerp(at, this.random.nextDouble());
            level.sendParticles(ParticleTypes.MYCELIUM, on.x, on.y, on.z, 1, 0.1, 0.1, 0.1, 0.0);
        }
        if (++this.beam <= BEAMS) return;
        this.voice("mungus_laser_end", 1.0F, 1.0F);
        if (this.grow(level, target)) this.voice("mungus_laser_grow", 1.0F, 1.0F);
        this.setStore(this.store() - 1);
        this.unbeam();
    }

    /** O cogumelo do raio vira um gigante, se couber; se não, mais dois a quatro nascem em volta. */
    private boolean grow(ServerLevel level, BlockPos target) {
        BlockState state = level.getBlockState(target);
        if (state.getBlock() instanceof BonemealableBlock plant && plant.isValidBonemealTarget(level, target, state, BonemealSource.MOB)) {
            level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, target, 15);
            plant.performBonemeal(level, this.random, target, state, BonemealSource.MOB);
            if (!level.getBlockState(target).is(state.getBlock())) return true;
        }
        int more = 2 + this.random.nextInt(3);
        for (int i = 0; i < 40 && more > 0; i++) {
            BlockPos pos = target.offset(this.random.nextInt(11) - 5, this.random.nextInt(4) - 2, this.random.nextInt(11) - 5);
            if (!level.isEmptyBlock(pos) || !level.getBlockState(pos.below()).isSolidRender() || !state.canSurvive(level, pos)) continue;
            level.setBlockAndUpdate(pos, state);
            more--;
        }
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt) this.unbeam();
        // os bunfungus em volta tomam as dores dele
        if (hurt && source.getEntity() instanceof LivingEntity foe) {
            for (Bunfungus friend : level.getEntitiesOfClass(Bunfungus.class, this.getBoundingBox().inflate(16.0, 10.0, 16.0), LivingEntity::isAlive)) friend.defend(foe);
        }
        return hurt;
    }

    // ---------------------------------------------------------------- a explosão

    /** Morto com as costas cheias, ele estoura. */
    public boolean willBurst() {
        return this.store() >= MOST && !this.isBaby() && !this.isSpent();
    }

    @Override
    protected void tickDeath() {
        super.tickDeath();
        if (this.deathTime != BLAST || this.burst || !this.willBurst() || !(this.level() instanceof ServerLevel level)) return;
        this.burst = true;
        level.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.5, this.getZ(), 5, 1.5, 0.5, 1.5, 0.0);
        this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 2.0F, 1.0F);
        if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) return;
        Shroom shroom = this.shroom();
        this.turnBiome(level, level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(shroom.biome));
        BlockPos center = this.blockPosition();
        BlockState soil = shroom.soil.defaultBlockState(), sprout = shroom.block.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-3, -3, -3), center.offset(3, 3, 3))) {
            double far = pos.distSqr(center);
            if (far > 12.25 || this.random.nextFloat() <= far / 12.25 || !level.getBlockState(pos).is(blocks(shroom.turns)) || level.getBlockState(pos.above()).isSolidRender()) continue;
            level.setBlockAndUpdate(pos, soil);
            BlockPos up = pos.above();
            if (this.random.nextInt(4) == 0 && level.isEmptyBlock(up) && sprout.canSurvive(level, up)) level.setBlockAndUpdate(up, sprout);
        }
    }

    /** Muda o bioma dos dezesseis blocos em volta para este; nada = de volta ao que o mundo gerou ali. */
    private void turnBiome(ServerLevel level, @Nullable Holder<Biome> biome) {
        if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) return;
        LevelChunk chunk = level.getChunkAt(this.blockPosition());
        int low = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(this.getBlockY())), high = low + 16;
        BiomeResolver was = biome != null ? (x, y, z) -> biome : new BiomeManager(level.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(level.getChunkSource().randomState()), BiomeManager.obfuscateSeed(level.getSeed()));
        chunk.fillBiomes((x, y, z) -> y >= low && y < high ? was.getBiome(x, y, z) : chunk.getBiome(x, y, z));
        chunk.markUnsaved();
        level.getChunkSource().chunkMap.resendBiomesForChunks(List.of(chunk));
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        boolean dying = this.isDeadOrDying() && this.willBurst();
        this.leans.toward(Lean.SWELL, dying || this.marked(ACTIVE), dying ? 1.0F : 0.5F, dying ? 20.0F : 10.0F);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.variant = this.shroom().ordinal();
        look.alex.other = this.marked(FLAG);
        BlockPos target = this.beam();
        if (target == null) return;
        look.alex.from = new Vec3(0.0, this.isBaby() ? 0.555 : 1.13, 0.0);
        look.alex.to = Vec3.atCenterOf(target).subtract(this.getPosition(partialTick));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Shroom", this.shroom().ordinal());
        output.putBoolean("Other", this.marked(FLAG));
        output.putBoolean("Spent", this.isSpent());
        output.putInt("Rest", this.rest);
        output.putInt("Spores", this.spores);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(SHROOM, input.getIntOr("Shroom", 0));
        this.mark(FLAG, input.getBooleanOr("Other", false));
        this.mark(SPENT, input.getBooleanOr("Spent", false));
        this.rest = input.getIntOr("Rest", 0);
        this.spores = input.getIntOr("Spores", 24000);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return false;
    }
}
