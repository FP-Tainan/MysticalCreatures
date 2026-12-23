package net.mysticalcreatures.entity.moc;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** O bloco que os golens arrancam, puxam para si e arremessam. */
public class ThrownRock extends Entity {
    private static final EntityDataAccessor<BlockState> BLOCK = SynchedEntityData.defineId(ThrownRock.class, EntityDataSerializers.BLOCK_STATE);
    /** Solto (voa e fere), erguido pelo minigolem, a caminho do golem, sugado na agonia dele e voltando para onde estava. */
    public static final int LOOSE = 0, HELD = 1, PULLED = 2, SUCKED = 4, RETURNING = 5;
    /** Quantos ticks até o bloco solto virar item. */
    public static final int LIFE = 300;
    public static final float DAMAGE = 4.0F;
    private int behavior, life, pull = 100;
    private @Nullable LivingEntity master;
    private Vec3 origin = Vec3.ZERO;

    public ThrownRock(EntityType<? extends ThrownRock> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    private static ThrownRock create(LivingEntity master, BlockState state, double x, double y, double z, int behavior) {
        ThrownRock rock = new ThrownRock(MocEntities.ROCK, master.level());
        rock.master = master;
        rock.behavior = behavior;
        rock.setPos(x, y, z);
        rock.origin = new Vec3(x, y, z);
        rock.entityData.set(BLOCK, state);
        return rock;
    }

    /** O bloco que o minigolem segura acima da cabeça. */
    static ThrownRock held(LivingEntity master, BlockState state, double x, double y, double z) {
        return create(master, state, x, y, z, HELD);
    }

    /** O bloco que o golem chama para si. */
    static void pull(LivingEntity master, BlockState state, BlockPos from, int behavior) {
        master.level().addFreshEntity(create(master, state, from.getX() + 0.5, from.getY() + 1.0, from.getZ() + 0.5, behavior));
    }

    /** Arremessa: a velocidade é a distância dividida por {@code slowness}, com {@code height} a mais para cima. */
    static ThrownRock hurl(LivingEntity master, LivingEntity target, BlockState state, double slowness, double height) {
        ThrownRock rock = create(master, state, master.getX(), master.getY() + 0.5, master.getZ(), LOOSE);
        rock.setDeltaMovement((target.getX() - master.getX()) / slowness, (target.getY() - master.getY()) / slowness + height, (target.getZ() - master.getZ()) / slowness);
        master.level().addFreshEntity(rock);
        return rock;
    }

    /** Deixa cair onde está. */
    static void release(LivingEntity master, BlockState state) {
        master.level().addFreshEntity(create(master, state, master.getX(), master.getY() + 1.0, master.getZ(), LOOSE));
    }

    /** O que dá para arrancar: bloco inteiro, que se quebra na mão ou na picareta, sem conteúdo. */
    static boolean canLift(BlockGetter level, BlockPos pos, BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty() && !state.hasBlockEntity() && state.getDestroySpeed(level, pos) >= 0.0F && state.isCollisionShapeFullBlock(level, pos);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BLOCK, Blocks.STONE.defaultBlockState());
    }

    public BlockState blockState() {
        return this.entityData.get(BLOCK);
    }

    public int behavior() {
        return this.behavior;
    }

    public void setBehavior(int behavior) {
        this.behavior = behavior;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) return;
        if (this.master != null && !this.master.isAlive()) {
            this.master = null;
            if (this.behavior != LOOSE) this.behavior = RETURNING;
        }
        switch (this.behavior) {
            case HELD -> {
                // o minigolem é quem o leva
                if (this.master == null) this.behavior = LOOSE;
            }
            case PULLED -> this.tickPulled(level);
            case SUCKED -> this.tickSucked();
            case RETURNING -> this.tickReturning();
            default -> this.tickLoose(level);
        }
        this.needsSync = true;
    }

    private void tickPulled(ServerLevel level) {
        if (this.master == null) {
            this.behavior = LOOSE;
            return;
        }
        double x = this.master.getX() - this.getX(), y = this.master.getY() - this.getY(), z = this.master.getZ() - this.getZ();
        if (x * x + z * z < 1.5) {
            if (this.master instanceof BigGolem golem) golem.receiveRock(level, this.blockState());
            this.discard();
            return;
        }
        this.pull = Math.max(this.pull - 1, 10);
        this.setDeltaMovement(x / this.pull, y / 20.0 + 0.15, z / this.pull);
        this.fly();
    }

    private void tickSucked() {
        if (this.master == null) {
            this.behavior = RETURNING;
            return;
        }
        double x = this.master.getX() - this.getX(), y = this.master.getY() - this.getY(), z = this.master.getZ() - this.getZ();
        this.setDeltaMovement(x * x + z * z < 2.5 ? Vec3.ZERO : new Vec3(x / 10.0, y / 20.0 + 0.15, z / 10.0));
        this.fly();
    }

    private void tickReturning() {
        Vec3 way = this.origin.subtract(this.position());
        if (way.horizontalDistanceSqr() < 1.5) {
            this.behavior = LOOSE;
            return;
        }
        this.setDeltaMovement(way.x / 10.0, way.y / 20.0 + 0.15, way.z / 10.0);
        this.fly();
    }

    /** Vai atravessando tudo, como o do original enquanto está preso ao golem. */
    private void fly() {
        this.noPhysics = true;
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.noPhysics = false;
    }

    private void tickLoose(ServerLevel level) {
        if (!this.onGround()) {
            for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(1.0),
                    e -> e != this.master && !(e instanceof BigGolem) && !(e instanceof MiniGolem) && e.isAlive())) {
                DamageSource source = this.master != null ? this.damageSources().mobAttack(this.master) : this.damageSources().fallingBlock(this);
                entity.hurtServer(level, source, DAMAGE);
            }
        }
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.04, 0.0));
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(0.98));
        if (this.onGround()) this.setDeltaMovement(this.getDeltaMovement().multiply(0.699, -0.5, 0.699));
        if (++this.life < LIFE) return;
        if (level.getGameRules().get(GameRules.MOB_GRIEFING)) this.spawnAtLocation(level, new ItemStack(this.blockState().getBlock()));
        level.levelEvent(2001, this.blockPosition(), Block.getId(this.blockState()));
        this.discard();
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.store("BlockState", BlockState.CODEC, this.blockState());
        output.putInt("Life", this.life);
    }

    /** Sem o golem por perto (ele não fica salvo), o bloco volta como solto. */
    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(BLOCK, input.read("BlockState", BlockState.CODEC).orElse(Blocks.STONE.defaultBlockState()));
        this.life = input.getIntOr("Life", 0);
        this.behavior = LOOSE;
    }
}
