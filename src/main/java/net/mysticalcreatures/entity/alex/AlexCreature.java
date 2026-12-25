package net.mysticalcreatures.entity.alex;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceCreature;
import net.mysticalcreatures.entity.ice.IceLook;
import org.jspecify.annotations.Nullable;

/**
 * As criaturas do Alex's Mobs (fatias 26 a 28). O corpo, as animações e os progressos são os mesmos das do Ice and Fire; o que esta base
 * traz é o voo sem peso de quem flutua, a conta do que elas guardam (sangue, almas) e as vozes.
 */
public abstract class AlexCreature extends IceCreature {
    private static final EntityDataAccessor<Integer> STORE = SynchedEntityData.defineId(AlexCreature.class, EntityDataSerializers.INT);

    protected AlexCreature(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** O que cada espécie exige do lugar além da regra dela, só para nascer sozinha. */
    public static boolean mayBeBorn(Kind kind, ServerLevelAccessor level, BlockPos pos) {
        return switch (kind.ice) {
            case FARSEER -> Farseer.mayBeBorn(level, pos);
            case SOUL_VULTURE -> SoulVulture.mayBeBorn(level, pos);
            default -> true;
        };
    }

    protected static TagKey<EntityType<?>> beasts(String id) {
        return TagKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id(id));
    }

    protected static TagKey<Block> blocks(String id) {
        return TagKey.create(Registries.BLOCK, MysticalCreatures.id(id));
    }

    /** O id da espécie deste outro, para as que se conhecem pelo nome. */
    protected static boolean isKind(Entity other, String id) {
        return other.getType() == Kind.byId(id).type();
    }

    @Override
    public boolean turnsToStone() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STORE, 0);
    }

    /** O que ela guarda: goles de sangue, almas. */
    public final int store() {
        return this.entityData.get(STORE);
    }

    public final void setStore(int store) {
        this.entityData.set(STORE, store);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.store() != 0) output.putInt("Store", this.store());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setStore(input.getIntOr("Store", 0));
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.alex.store = this.store();
    }

    // ---------------------------------------------------------------- o voo

    /** Agora ela não pesa: vai para onde o próprio impulso leva. */
    protected boolean floats() {
        return false;
    }

    /** Quanto do impulso sobra de um tick para o outro. */
    protected double drag() {
        return 0.9;
    }

    @Override
    public boolean isNoGravity() {
        return this.floats() || super.isNoGravity();
    }

    @Override
    public void travel(Vec3 input) {
        if (!this.floats() || this.getControllingPassenger() != null) {
            super.travel(input);
            return;
        }
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(this.drag()));
    }

    /** Vai para lá pelo ar: até tantos blocos por tick, pegando o rumo aos poucos, com o corpo virando no máximo tantos graus. */
    protected final void glide(Vec3 to, double speed, double grip, float turn) {
        Vec3 way = to.subtract(this.position());
        double far = way.length();
        if (far < 1.0E-4) return;
        Vec3 wanted = way.scale(Math.min(speed, far) / far), now = this.getDeltaMovement();
        this.setDeltaMovement(now.add(wanted.subtract(now).scale(grip)));
        if (turn > 0.0F) this.steer(way.x, way.z, turn);
    }

    /** Vira o corpo todo para este rumo, no máximo tantos graus. */
    protected final void steer(double x, double z, float turn) {
        if (x * x + z * z < 1.0E-5) return;
        float yaw = (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90.0F;
        this.setYRot(net.mysticalcreatures.entity.Nudge.degrees(this.getYRot(), yaw, turn));
        this.yBodyRot = this.yHeadRot = this.getYRot();
    }

    /** Aponta o corpo para onde o impulso leva, virando e embicando no máximo tantos graus. */
    protected final void point(Vec3 way, float turn, float dip) {
        double flat = way.horizontalDistance();
        if (flat > 0.02) this.steer(way.x, way.z, turn);
        else this.yBodyRot = this.yHeadRot = this.getYRot();
        float pitch = flat + Math.abs(way.y) < 0.02 ? 0.0F : (float) (-Mth.atan2(way.y, flat) * Mth.RAD_TO_DEG);
        this.setXRot(net.mysticalcreatures.entity.Nudge.degrees(this.getXRot(), pitch, dip));
    }

    /** Nada de sólido entre os olhos dela e este ponto. */
    protected final boolean isOpen(Vec3 to) {
        return this.level().clip(new ClipContext(this.getEyePosition(), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    protected final BlockHitResult sight(Vec3 to) {
        return this.level().clip(new ClipContext(this.getEyePosition(), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
    }

    /** O primeiro chão, ou o fogo líquido, debaixo deste ponto; no Nether não há céu para medir de cima. */
    protected final double ground(Vec3 from) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(from).mutable();
        int least = this.level().getMinY();
        while (pos.getY() > least && this.level().getBlockState(pos).getCollisionShape(this.level(), pos).isEmpty() && this.level().getFluidState(pos).isEmpty()) pos.move(0, -1, 0);
        return pos.getY() + 1.0;
    }

    /** Um ponto no ar em volta deste, a tantos blocos, que ela alcança em linha reta; nada = não achou. */
    protected final @Nullable Vec3 airAround(Vec3 center, double near, double far, double low, double high) {
        for (int i = 0; i < 8; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0, out = near + this.random.nextDouble() * (far - near);
            Vec3 at = new Vec3(center.x + Math.cos(angle) * out, center.y + low + this.random.nextDouble() * (high - low), center.z + Math.sin(angle) * out);
            if (at.y < this.level().getMaxY() && this.level().hasChunkAt(BlockPos.containing(at)) && this.level().isEmptyBlock(BlockPos.containing(at)) && this.isOpen(at)) return at;
        }
        return null;
    }

    protected static boolean isLava(LevelReader level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.LAVA);
    }

    /** A que altura está o chão a céu aberto nesta coluna. */
    protected final int top(double x, double z) {
        return this.level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
    }

    // ---------------------------------------------------------------- golpes

    /** O empurrão para longe dela e para cima. */
    protected final void fling(Entity target, double out, double up) {
        double x = target.getX() - this.getX(), z = target.getZ() - this.getZ(), far = Math.max(Math.sqrt(x * x + z * z), 0.05);
        target.setDeltaMovement(target.getDeltaMovement().scale(0.5).add(x / far * out, up, z / far * out));
        target.needsSync = true;
    }

    protected final boolean touches(Entity other, double slack) {
        return this.getBoundingBox().inflate(slack).intersects(other.getBoundingBox());
    }

    /** Machuca com tanto de dano, seja qual for a força dela. */
    protected final boolean wound(ServerLevel level, Entity target, float damage) {
        boolean hit = target.hurtServer(level, this.damageSources().mobAttack(this), damage);
        if (hit && target instanceof LivingEntity victim) this.setLastHurtMob(victim);
        return hit;
    }

    // ---------------------------------------------------------------- vozes

    protected static @Nullable SoundEvent alexSound(String event) {
        return MysticalCreatures.sound("alex." + event);
    }

    protected final void voice(String event, float volume, float pitch) {
        SoundEvent sound = alexSound(event);
        if (sound != null) this.playSound(sound, volume, pitch);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return alexSound(this.kind().id + "_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return alexSound(this.kind().id + "_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        SoundEvent own = alexSound(this.kind().id + "_die");
        return own == null ? alexSound(this.kind().id + "_hurt") : own;
    }

    /** O nome da espécie, para as mensagens de erro das provas. */
    @Override
    public String toString() {
        return BuiltInRegistries.ENTITY_TYPE.getKey(this.getType()).getPath() + " em " + this.position();
    }
}
