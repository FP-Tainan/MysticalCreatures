package net.mysticalcreatures.entity.ice;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.block.MyrmexBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.world.MyrmexNest;
import org.jspecify.annotations.Nullable;

/** A rainha: põe os ovos de que a colônia precisa e não sai do salão; sem colônia, cava uma onde houver céu aberto. */
public class MyrmexQueen extends Myrmex {
    /** De quanto em quanto tempo ela põe um ovo, e em que tick do gesto a terra se abre. */
    static final int LAYING = 2500, BREAKING = 42;
    /** A planta que ela trouxe da geração do mundo; a colônia nasce no primeiro tick dela. */
    private @Nullable Nest plan;
    /** Quem pôs no chão o ovo de onde ela saiu. */
    private @Nullable UUID keeper;
    private int laying, settling;

    public MyrmexQueen(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected int rank() {
        return 3;
    }

    @Override
    protected float stingShare() {
        return 2.0F;
    }

    @Override
    protected void registerDuties() {
        this.goalSelector.addGoal(3, new Errand(1.0, () -> true, nest -> this.position().distanceToSqr(nest.at(0)) > 100.0 ? 0 : -1, () -> { }));
        this.goalSelector.addGoal(8, new net.minecraft.world.entity.ai.goal.RandomStrollGoal(this, 0.8, 200) {
            @Override
            protected @Nullable Vec3 getPosition() {
                Nest nest = MyrmexQueen.this.nest();
                return nest == null ? super.getPosition() : nest.at(0).add(MyrmexQueen.this.random.nextInt(7) - 3, 0.0, MyrmexQueen.this.random.nextInt(7) - 3);
            }
        });
    }

    public final void setPlan(Nest plan) {
        this.plan = plan;
    }

    public final void setKeeper(@Nullable UUID keeper) {
        this.keeper = keeper;
    }

    @Override
    protected BossEvent.@Nullable BossBarColor barColor() {
        return null;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.plan != null) this.found(level, this.plan);
        if (!this.isGrown()) return;
        Hive hive = this.hive();
        if (hive == null) {
            this.settle(level);
            return;
        }
        // duas rainhas na mesma colônia: só uma reina
        if (!hive.reigns(this.getUUID())) return;
        hive.tick();
        if (!hive.wantsMore() || this.getTarget() != null || this.position().distanceToSqr(hive.nest().at(0)) > 256.0) return;
        if (++this.laying >= LAYING && this.idle()) {
            this.laying = 0;
            this.animate(MowzAnim.MYRMEX_EGG);
        }
    }

    private void found(ServerLevel level, Nest nest) {
        Hive hive = Hives.of(level).found(nest);
        this.plan = null;
        this.join(hive.id());
        if (this.keeper != null) hive.adopt(this.keeper);
        this.keeper = null;
    }

    /** Sem casa: longe das outras e debaixo do céu, ela cava; perto de uma, passa a morar nela. */
    private void settle(ServerLevel level) {
        if (this.hiveId() != null) this.join(null);
        if (this.getTarget() != null || !this.onGround() || !this.idle() || ++this.settling % 100 != 0) return;
        Hive near = Hives.of(level).nearest(this.blockPosition(), MyrmexRoyal.FAR);
        if (near != null && near.nest().jungle() == this.isJungle()) this.join(near.id());
        else if (near == null && level.canSeeSky(this.blockPosition()) && MyrmexNest.fits(level, this.blockPosition())) this.animate(MowzAnim.MYRMEX_DIGNEST);
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        super.onAnim(level, anim, tick);
        if (anim == MowzAnim.MYRMEX_EGG && tick == 10) this.lay(level);
        if (anim != MowzAnim.MYRMEX_DIGNEST) return;
        if (tick < BREAKING) {
            BlockPos below = this.getBlockPosBelowThatAffectsMyMovement();
            if (tick % 4 == 0) level.getBlockState(below).getSounds(level).breakSound().ifPresent(sound -> this.playSound(sound.value(), 1.0F, 0.8F));
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(below)), this.getX(), this.getY(), this.getZ(), 12, 1.2, 0.2, 1.2, 0.1);
        } else if (tick == BREAKING && this.hive() == null) this.dig(level);
    }

    /** Cava, desce ao salão e chama as três primeiras operárias; onde criatura não mexe em bloco, a colônia fica na superfície. */
    private void dig(ServerLevel level) {
        Nest nest = level.getGameRules().get(GameRules.MOB_GRIEFING) ? MyrmexNest.dig(level, this.blockPosition(), this.isJungle(), this.random.nextLong()) : MyrmexNest.camp(this.blockPosition(), this.isJungle());
        this.found(level, nest);
        Vec3 hall = nest.at(0);
        this.teleportTo(hall.x, hall.y, hall.z);
        this.shake(level, 20.0F, 0.08F, 10, 10);
        for (int i = 0; i < 3; i++) {
            if (!(Kind.byId("myrmex_worker").type().create(level, EntitySpawnReason.MOB_SUMMONED) instanceof Myrmex worker)) return;
            worker.setVariant(this.getVariant());
            worker.join(nest.id());
            worker.snapTo(hall.x + this.random.nextInt(5) - 2, hall.y, hall.z + this.random.nextInt(5) - 2, this.random.nextFloat() * 360.0F, 0.0F);
            level.addFreshEntity(worker);
        }
    }

    /** O que ela põe é na sorte, e as princesas são as mais raras. */
    private void lay(ServerLevel level) {
        Hive hive = this.hive();
        if (hive == null) return;
        float luck = this.random.nextFloat();
        MyrmexEgg.Caste caste = luck > 0.9F ? MyrmexEgg.Caste.ROYAL : luck > 0.75F ? MyrmexEgg.Caste.SENTINEL : luck > 0.5F ? MyrmexEgg.Caste.SOLDIER : MyrmexEgg.Caste.WORKER;
        MyrmexEgg.lay(level, this.ahead(-1.6, 0.0, 0.2), caste, this.isJungle(), hive.id(), null);
        this.playSound(SoundEvents.TURTLE_LAY_EGG, 1.0F, 0.6F);
    }

    /** A colônia que segue quem criou a rainha. */
    public final boolean isKeptBy(Player player) {
        Hive hive = this.hive();
        return hive != null && hive.trusts(player, Hive.KEEPER);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Plan", Nest.CODEC, this.plan);
        output.storeNullable("Keeper", UUIDUtil.CODEC, this.keeper);
        output.putInt("Laying", this.laying);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.plan = input.read("Plan", Nest.CODEC).orElse(null);
        this.keeper = input.read("Keeper", UUIDUtil.CODEC).orElse(null);
        this.laying = input.getIntOr("Laying", 0);
    }
}
