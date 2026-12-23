package net.mysticalcreatures.entity.moc;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** O minigolem: com alvo, arranca um bloco do chão, ergue sobre a cabeça e arremessa. */
public class MiniGolem extends MocCreature {
    private static final EntityDataAccessor<Boolean> ANGRY = SynchedEntityData.defineId(MiniGolem.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HAS_ROCK = SynchedEntityData.defineId(MiniGolem.class, EntityDataSerializers.BOOLEAN);
    /** Quanto tempo ele segura o bloco antes de jogar. */
    public static final int THROW_TICKS = 50;
    private int holding;
    private @Nullable ThrownRock rock;

    public MiniGolem(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ANGRY, false);
        builder.define(HAS_ROCK, false);
    }

    public boolean hasRock() {
        return this.entityData.get(HAS_ROCK);
    }

    @Override
    protected boolean burnsByDay() {
        return true;
    }

    /** Parado enquanto segura o bloco. */
    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.hasRock();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel level) || this.isNoAi() || !this.isAlive()) return;
        this.entityData.set(ANGRY, this.getTarget() != null);
        if (this.getTarget() != null && !this.hasRock() && this.random.nextInt(30) == 0) this.liftRock(level);
        if (!this.hasRock()) return;
        this.getNavigation().stop();
        if (this.rock == null || this.rock.isRemoved()) {
            this.entityData.set(HAS_ROCK, false);
            this.holding = 0;
            return;
        }
        if (this.holding++ < THROW_TICKS) {
            this.rock.setPos(this.getX(), this.getY() + 1.0, this.getZ());
            return;
        }
        if (this.getTarget() != null && this.distanceTo(this.getTarget()) < 48.0F) ThrownRock.hurl(this, this.getTarget(), this.rock.blockState(), 10.0, 0.25);
        else ThrownRock.release(this, this.rock.blockState());
        this.rock.discard();
        this.rock = null;
        this.holding = 0;
        this.entityData.set(HAS_ROCK, false);
    }

    /** Arranca um bloco qualquer do chão ali perto; sem mobGriefing o bloco fica no lugar. */
    private void liftRock(ServerLevel level) {
        BlockPos feet = this.blockPosition();
        BlockPos pos = feet.offset(this.random.nextInt(3) - 1, this.random.nextInt(3) - 1, this.random.nextInt(3) - 1);
        if (pos.equals(feet.below())) return;
        BlockState state = level.getBlockState(pos);
        if (!ThrownRock.canLift(level, pos, state) || !level.isEmptyBlock(pos.above())) return;
        if (level.getGameRules().get(GameRules.MOB_GRIEFING)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        this.rock = ThrownRock.held(this, state, this.getX(), this.getY() + 1.0, this.getZ());
        level.addFreshEntity(this.rock);
        this.holding = 0;
        this.entityData.set(HAS_ROCK, true);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.rock != null) this.rock.setBehavior(ThrownRock.LOOSE);
        super.remove(reason);
    }

    @Override
    public void look(MocLook look, float partialTick) {
        super.look(look, partialTick);
        look.angry = this.entityData.get(ANGRY);
        look.rock = this.hasRock();
    }
}
