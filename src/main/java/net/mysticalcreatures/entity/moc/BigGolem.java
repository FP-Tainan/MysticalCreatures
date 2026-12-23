package net.mysticalcreatures.entity.moc;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * O golem grande: nasce só com o coração (um bloco de ouro, ferro, diamante ou esmeralda) e, quando um jogador chega perto,
 * arranca blocos da redondeza e monta o próprio corpo com eles. Cada golpe pode arrancar um bloco; sem os do peito, o coração
 * fica exposto e ele se fere. Perto da morte para, suga o que está em volta e explode nos blocos que usava.
 */
public class BigGolem extends MocCreature {
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(BigGolem.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> CUBES = SynchedEntityData.defineId(BigGolem.class, EntityDataSerializers.STRING);
    /** Os estados do original. */
    public static final int ASLEEP = 0, ASSEMBLING = 1, WHOLE = 2, WOUNDED = 3, DYING = 4;
    public static final int SLOTS = 23, HEART = 4, EMPTY = 30;
    private static final int[] HEARTS = {7, 11, 15, 21};
    /** O bloco que cada código do original devolve; a fornalha, que lá caía como fogo, cai como fornalha. */
    private static final Block[] BLOCKS = {Blocks.STONE, Blocks.DIRT, Blocks.COBBLESTONE, Blocks.OAK_PLANKS, Blocks.SAND, Blocks.GRAVEL, Blocks.OAK_LOG, Blocks.GOLD_BLOCK,
            Blocks.GLASS, Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.WHITE), Blocks.OAK_LEAVES, Blocks.IRON_BLOCK, Blocks.BRICKS, Blocks.GRASS_BLOCK, Blocks.OBSIDIAN, Blocks.DIAMOND_BLOCK, Blocks.CRAFTING_TABLE,
            Blocks.FURNACE, Blocks.ICE, Blocks.CACTUS, Blocks.CLAY, Blocks.EMERALD_BLOCK, Blocks.PUMPKIN, Blocks.NETHERRACK, Blocks.DIAMOND_ORE, Blocks.GLOWSTONE,
            Blocks.STONE_BRICKS, Blocks.NETHER_BRICKS};
    private static final Block[] CHEAP = {Blocks.DIRT, Blocks.COBBLESTONE, Blocks.OAK_PLANKS, Blocks.ICE};
    private int[] cubes = new int[0];
    private int dying;

    public BigGolem(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        int[] cubes = new int[SLOTS];
        java.util.Arrays.fill(cubes, EMPTY);
        cubes[HEART] = HEARTS[this.random.nextInt(HEARTS.length)];
        this.setCubes(cubes);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, ASLEEP);
        builder.define(CUBES, "");
    }

    public int state() {
        return this.entityData.get(STATE);
    }

    public void setState(int state) {
        this.entityData.set(STATE, state);
    }

    // ---------------------------------------------------------------- os 23 blocos do corpo

    private void setCubes(int[] cubes) {
        StringBuilder text = new StringBuilder();
        for (int cube : cubes) text.append((char) ('A' + cube));
        this.entityData.set(CUBES, text.toString());
        this.cubes = cubes;
    }

    /** O código do bloco de cada lugar; {@link #EMPTY} = vazio. */
    public int[] cubes() {
        if (this.level().isClientSide()) {
            String text = this.entityData.get(CUBES);
            int[] cubes = new int[text.length()];
            for (int i = 0; i < cubes.length; i++) cubes[i] = text.charAt(i) - 'A';
            return cubes;
        }
        return this.cubes;
    }

    public void setCube(int slot, int cube) {
        int[] cubes = this.cubes.clone();
        cubes[slot] = cube;
        this.setCubes(cubes);
    }

    private boolean empty(int slot) {
        return this.cubes()[slot] == EMPTY;
    }

    private List<Integer> slots(int from, int to, boolean empty) {
        List<Integer> slots = new ArrayList<>();
        for (int i = from; i < to; i++) {
            if (this.empty(i) == empty) slots.add(i);
        }
        return slots;
    }

    public boolean isMissingCubes() {
        return !this.slots(0, SLOTS, true).isEmpty();
    }

    /** O código do original para um bloco do mundo; -1 = ele não aceita. */
    static int cubeOf(BlockState state) {
        if (state.is(BlockTags.PLANKS)) return 3;
        if (state.is(BlockTags.LOGS)) return 6;
        if (state.is(BlockTags.LEAVES)) return 10;
        if (state.is(BlockTags.WOOL) || state.is(Blocks.LAPIS_BLOCK)) return 9;
        if (state.is(BlockTags.GOLD_ORES)) return 7;
        if (state.is(BlockTags.IRON_ORES)) return 11;
        if (state.is(net.minecraft.tags.BlockItemTags.EMERALD_ORES.block())) return 21;
        if (state.is(net.minecraft.tags.BlockItemTags.COAL_ORES.block()) || state.is(net.minecraft.tags.BlockItemTags.LAPIS_ORES.block()) || state.is(net.minecraft.tags.BlockItemTags.DIAMOND_ORES.block()) || state.is(net.minecraft.tags.BlockItemTags.REDSTONE_ORES.block())) return 24;
        if (state.is(BlockTags.SAND)) return 4;
        if (state.is(Blocks.MOSSY_COBBLESTONE)) return 2;
        if (state.is(Blocks.SNOW_BLOCK) || state.is(BlockTags.ICE)) return 18;
        if (state.is(Blocks.CARVED_PUMPKIN) || state.is(Blocks.JACK_O_LANTERN) || state.is(Blocks.MELON)) return 22;
        if (state.is(BlockTags.STONE_BRICKS)) return 26;
        // as pedras e terras que o jogo ganhou depois contam como a pedra e a terra de antes
        if (state.is(BlockTags.BASE_STONE_OVERWORLD)) return 0;
        if (state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM)) return 13;
        if (state.is(BlockTags.DIRT) && !state.is(Blocks.GRASS_BLOCK)) return 1;
        for (int i = 0; i < BLOCKS.length; i++) {
            if (state.is(BLOCKS[i])) return i;
        }
        return -1;
    }

    /** O lugar que o próximo bloco ocupa: o peito primeiro; nos braços e nas pernas, sempre a junta, empurrando os outros para fora. */
    private int nextSlot() {
        List<Integer> free = this.slots(0, 4, true);
        if (free.isEmpty()) free = this.slots(0, SLOTS, true);
        if (free.isEmpty()) return -1;
        int slot = free.get(this.random.nextInt(free.size()));
        if (slot < 9 || slot > 20) return slot;
        int joint = 9 + (slot - 9) / 3 * 3;
        for (int i = slot; i > joint; i--) {
            this.setCube(i, this.cubes[i - 1]);
        }
        return joint;
    }

    /** O bloco mais de fora do mesmo membro. */
    private int outermost(int slot) {
        if (slot < 9 || slot > 20) return slot;
        int joint = 9 + (slot - 9) / 3 * 3;
        for (int i = joint + 2; i > slot; i--) {
            if (!this.empty(i)) return i;
        }
        return slot;
    }

    private boolean griefs(ServerLevel level) {
        return level.getGameRules().get(GameRules.MOB_GRIEFING);
    }

    private void dropCube(ServerLevel level, int cube) {
        if (this.griefs(level) && cube >= 0 && cube < BLOCKS.length) this.drop(level, new ItemStack(BLOCKS[cube]));
    }

    /** Um bloco chegou: entra no corpo e cura; se ele não serve, cai no chão. */
    void receiveRock(ServerLevel level, BlockState state) {
        int cube = cubeOf(state);
        int slot = cube >= 0 && this.state() != DYING ? this.nextSlot() : -1;
        if (slot >= 0) {
            this.playSound(mocSound("golem_attach"), 3.0F, 1.0F);
            this.heal(level.getDifficulty().getId());
            this.setCube(slot, cube);
        } else {
            this.playSound(mocSound("golem_ting"), 2.0F, 1.0F);
            if (this.griefs(level)) this.drop(level, new ItemStack(state.getBlock()));
        }
    }

    /** Arranca um bloco exposto a mais de 10 blocos dele e o chama; sem mobGriefing vem um bloco barato, e o mundo fica como está. */
    private void acquireRock(ServerLevel level, int behavior) {
        for (int tries = 0; tries < 40; tries++) {
            BlockPos pos = this.blockPosition().offset(this.random.nextInt(24) - 12, this.random.nextInt(12) - 6, this.random.nextInt(24) - 12);
            if (pos.distToCenterSqr(this.position()) <= 100.0) continue;
            BlockState state = level.getBlockState(pos);
            if (!ThrownRock.canLift(level, pos, state)) continue;
            boolean exposed = false;
            for (Direction side : Direction.values()) exposed |= level.isEmptyBlock(pos.relative(side));
            if (!exposed) continue;
            if (this.griefs(level)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            else state = CHEAP[this.random.nextInt(CHEAP.length)].defaultBlockState();
            ThrownRock.pull(this, state, pos, behavior);
            return;
        }
    }

    // ---------------------------------------------------------------- vida

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel level) || this.isNoAi() || !this.isAlive()) return;
        if (this.state() == ASLEEP && level.getNearestPlayer(this, 8.0) != null) this.setState(ASSEMBLING);
        if (this.state() == ASSEMBLING && !this.isMissingCubes()) this.setState(WHOLE);
        if (this.state() > WHOLE && this.state() != DYING && this.getTarget() == null) this.setState(ASSEMBLING);
        if (this.state() > ASSEMBLING && this.getTarget() != null && this.random.nextInt(20) == 0) {
            this.setState(this.getHealth() >= 30.0F ? WHOLE : this.getHealth() >= 10.0F ? WOUNDED : DYING);
        }
        if (this.state() != ASLEEP && this.state() != DYING && this.isMissingCubes()) {
            int wait = this.state() == ASSEMBLING ? 10 : 21 - this.state() * level.getDifficulty().getId();
            if (this.random.nextInt(Math.max(wait, 1)) == 0) this.acquireRock(level, ThrownRock.PULLED);
        }
        if (this.state() == DYING) {
            this.tickDying(level);
            return;
        }
        LivingEntity target = this.getTarget();
        if (this.ticks(Gesture.THROW) == 0 && target != null && this.canShoot() && this.distanceTo(target) > 6.0F) this.gesture(Gesture.THROW);
    }

    private void tickDying(ServerLevel level) {
        this.getNavigation().stop();
        this.dying++;
        if (this.dying < 80 && this.random.nextInt(3) == 0) this.acquireRock(level, ThrownRock.SUCKED);
        if (this.dying == 120) this.playSound(mocSound("golem_dying"), 3.0F, 1.0F);
        if (this.dying >= 120) level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 1.5, this.getZ(), 10, 1.0, 1.5, 1.0, 0.1);
        if (this.dying <= 140) return;
        this.playSound(mocSound("golem_explode"), 3.0F, 1.0F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + 1.5, this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
        for (int slot : this.slots(0, SLOTS, false)) this.dropCube(level, this.cubes[slot]);
        this.discard();
    }

    private boolean canShoot() {
        return this.state() != DYING && this.state() != ASSEMBLING && this.state() != ASLEEP && !this.slots(9, 15, false).isEmpty();
    }

    @Override
    protected void onGesture(Gesture gesture, int tick) {
        if (gesture != Gesture.THROW || tick != 70 || !(this.level() instanceof ServerLevel level)) return;
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive() || !this.canShoot() || !this.hasLineOfSight(target)) return;
        List<Integer> arms = this.slots(9, 15, false);
        int slot = this.outermost(arms.get(this.random.nextInt(arms.size())));
        this.playSound(mocSound("golem_shoot"), 3.0F, 1.0F);
        ThrownRock.hurl(this, target, BLOCKS[Math.min(this.cubes[slot], BLOCKS.length - 1)].defaultBlockState(), 10.0, 0.4);
        this.setCube(slot, EMPTY);
        this.stop(Gesture.THROW);
    }

    /** O peito abre enquanto um bloco chega. */
    public boolean openChest() {
        return this.isMissingCubes() && !this.level().getEntitiesOfClass(ThrownRock.class, this.getBoundingBox().expandTowards(2.0, 2.0, 2.0)).isEmpty();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, damage);
        if (this.state() == DYING || !this.isAlive()) return false;
        LivingEntity attacker = source.getEntity() instanceof LivingEntity living && living != this && this.canAttack(living) ? living : null;
        boolean exposed = this.openChest() || this.slots(0, 4, true).size() == 4;
        if (this.state() == ASSEMBLING) {
            if (attacker != null) this.setTarget(attacker);
            return attacker != null;
        }
        if (exposed) {
            if (!super.hurtServer(level, source, Math.min(damage, 5.0F))) return false;
            if (attacker != null) this.setTarget(attacker);
            return true;
        }
        // o golpe com o peito fechado bate no corpo: arranca um bloco ou só tilinta
        if (this.damageCooldownTime <= 10) {
            this.damageCooldownTime = 20;
            if (this.random.nextInt(Math.max(level.getDifficulty().getId(), 1)) == 0) this.knockCube(level);
            else this.playSound(mocSound("golem_ting"), 2.0F, 1.0F);
        }
        if (attacker != null) this.setTarget(attacker);
        return attacker != null;
    }

    private void knockCube(ServerLevel level) {
        List<Integer> used = this.slots(0, SLOTS, false);
        int slot = used.isEmpty() ? HEART : used.get(this.random.nextInt(used.size()));
        if (slot == HEART) return;
        slot = this.outermost(slot);
        this.dropCube(level, this.cubes[slot]);
        this.setCube(slot, EMPTY);
        this.playSound(mocSound("golem_hurt"), 3.0F, 1.0F);
    }

    /** Anda na conta das pernas que tem: sem nenhuma, fica no lugar. */
    @Override
    public void setSpeed(float speed) {
        super.setSpeed(speed * this.slots(15, 21, false).size() / 6.0F);
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.state() == DYING;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(mocSound("golem_walk"), 1.0F, 1.0F);
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return mocSound("golem_grunt");
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("GolemState", this.state());
        output.putIntArray("GolemBlocks", this.cubes);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setState(input.getIntOr("GolemState", ASLEEP));
        input.getIntArray("GolemBlocks").filter(cubes -> cubes.length == SLOTS).ifPresent(this::setCubes);
    }

    // ---------------------------------------------------------------- desenho

    /** Quanto o corpo desce por falta de pernas (e de cintura). */
    private float sink() {
        if (!this.empty(17) || !this.empty(20)) return 0.0F;
        if (!this.empty(16) || !this.empty(19)) return 0.4F;
        if (!this.empty(15) || !this.empty(18)) return 0.7F;
        return this.empty(1) && this.empty(3) ? 1.45F : 0.8F;
    }

    @Override
    public void look(MocLook look, float partialTick) {
        super.look(look, partialTick);
        int[] cubes = this.cubes();
        if (cubes.length != SLOTS) return;
        look.cubes = cubes;
        look.size = 1.8F;
        look.lift = this.sink();
        look.roll = (this.slots(15, 18, false).size() - this.slots(18, 21, false).size()) * 10.0F;
        look.openChest = this.openChest();
        look.throwing = this.ticks(Gesture.THROW) > 25;
        look.summoning = this.isMissingCubes();
        look.angry = this.state() > ASSEMBLING;
        look.effect = this.state() == ASLEEP ? "" : "moc/golem_effect_" + this.state();
    }
}
