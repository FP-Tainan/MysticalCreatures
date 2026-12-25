package net.mysticalcreatures.entity.alex;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.item.AlexItems;
import org.jspecify.annotations.Nullable;

/**
 * O espectro: uma arraia transparente que atravessa as ilhas do End como se não existissem. Quase nada a fere. Um coração de alma na mão a
 * chama, e quem lhe põe a guia vai junto, pendurado, até agachar para soltar.
 */
public final class Spectre extends AlexCreature {
    /** Até onde vê o coração, a que distância dele para, e a partir de quantos blocos a guia puxa quem a segura. */
    private static final double SIGHT = 64.0, CLOSE = 2.5, TIGHT = 10.0, SNAPS = 200.0;
    private static final double CRUISE = 0.3;
    private Direction course = Direction.NORTH;
    private @Nullable Player lure;
    private int orbit, next = 200, around;
    private double height;
    private Vec3 island = Vec3.ZERO;

    public Spectre(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.course = Direction.Plane.HORIZONTAL.getRandomDirection(this.random);
        return data;
    }

    @Override
    protected void registerGoals() {}

    @Override
    protected boolean floats() {
        return true;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    /** Só a magia, o vazio e quem está no modo criativo a alcançam. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean reaches = source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC) || source.isCreativePlayer() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        return reaches && super.hurtServer(level, source, damage);
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        this.setTarget(null);
        if (this.tickCount % 10 == 0) this.lure = this.nearestLure(level);
        Entity holder = this.getLeashHolder();
        if (holder != null && this.distanceTo(holder) > 30.0F) {
            // a guia esticada demais também a segura
            this.glide(holder.position().add(0.0, 6.0, 0.0), CRUISE, 0.1, 0.0F);
        } else if (this.lure != null) {
            Vec3 at = this.lure.getEyePosition();
            if (this.position().distanceTo(at) > CLOSE + this.getBbWidth() * 0.5) this.glide(at, CRUISE * 1.4, 0.08, 0.0F);
            else this.setDeltaMovement(this.getDeltaMovement().scale(0.8));
        } else if (this.orbit > 0) {
            this.orbit--;
            double angle = (this.around + this.orbit) * 0.05;
            this.glide(this.island.add(Math.cos(angle) * 12.0, 0.0, Math.sin(angle) * 12.0), CRUISE, 0.06, 0.0F);
        } else {
            this.cruise();
        }
        this.point(this.getDeltaMovement(), 6.0F, 3.0F);
    }

    private @Nullable Player nearestLure(ServerLevel level) {
        Player near = null;
        for (Player player : level.players()) {
            if (player.isSpectator() || !player.getMainHandItem().is(AlexItems.SOUL_HEART) && !player.getOffhandItem().is(AlexItems.SOUL_HEART) || this.distanceToSqr(player) > SIGHT * SIGHT) continue;
            if (near == null || this.distanceToSqr(player) < this.distanceToSqr(near)) near = player;
        }
        return near;
    }

    /** Segue reto num dos quatro rumos, por cima das ilhas; de vez em quando gosta de uma e dá uma volta nela. */
    private void cruise() {
        if (--this.next <= 0) {
            this.next = 200 + this.random.nextInt(200);
            Vec3 here = this.position();
            double floor = this.top(here.x, here.z);
            if (floor > this.level().getMinY() + 1 && this.random.nextInt(3) == 0) {
                this.orbit = 126;
                this.around = this.random.nextInt(126);
                this.island = new Vec3(here.x, Math.min(floor + 10.0, here.y + 3.0), here.z);
                this.course = Direction.Plane.HORIZONTAL.getRandomDirection(this.random);
                return;
            }
        }
        if (this.tickCount % 20 == 0 || this.height == 0.0) {
            Vec3 front = this.position().add(Vec3.atLowerCornerOf(this.course.getUnitVec3i()).scale(15.0));
            if (this.level().hasChunkAt(net.minecraft.core.BlockPos.containing(front))) {
                double floor = this.top(front.x, front.z);
                this.height = floor <= this.level().getMinY() + 15 ? 70.0 : floor + 10.0 + this.random.nextInt(10);
            }
        }
        Vec3 to = new Vec3(this.getX(), Math.clamp(this.height, this.getY() - 6.0, this.getY() + 6.0), this.getZ()).add(Vec3.atLowerCornerOf(this.course.getUnitVec3i()).scale(15.0));
        this.glide(to, CRUISE, 0.06, 0.0F);
    }

    // ---------------------------------------------------------------- a guia

    @Override
    public boolean canBeLeashed() {
        return true;
    }

    /** A guia dela não arrebenta à toa, e é ela quem puxa. */
    @Override
    public double leashSnapDistance() {
        return SNAPS;
    }

    @Override
    public boolean checkElasticInteractions(Entity holder, Leashable.LeashData data) {
        return false;
    }

    @Override
    public void closeRangeLeashBehaviour(Entity holder) {}

    /** Puxa quem segura a guia; cada um se mexe do lado em que é dono do próprio movimento. */
    private void tow(Entity holder) {
        holder.resetFallDistance();
        if (holder.isShiftKeyDown() && this.level() instanceof ServerLevel) {
            this.dropLeash();
            return;
        }
        if (!holder.isLocalInstanceAuthoritative()) return;
        Vec3 way = this.position().subtract(holder.position()), now = holder.getDeltaMovement();
        double far = way.length();
        if (far > TIGHT) {
            Vec3 pull = way.scale(1.0 / far);
            now = now.add(Math.copySign(pull.x * pull.x * 0.4, pull.x), Math.copySign(pull.y * pull.y * 0.4, pull.y), Math.copySign(pull.z * pull.z * 0.4, pull.z)).multiply(0.8, 1.0, 0.8);
        }
        // pendurado, desce devagar
        holder.setDeltaMovement(now.x, now.y < 0.0 ? now.y * 0.7 : Math.min(now.y, 0.6), now.z);
    }

    @Override
    protected void tickBody() {
        if (this.getLeashHolder() instanceof LivingEntity holder && !((Entity) holder instanceof LeashFenceKnotEntity)) this.tow(holder);
        this.dip(90.0F, 50.0F);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.alex.gear = this.isLeashed();
        look.size = 1.3F;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Course", this.course.get2DDataValue());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.course = Direction.from2DDataValue(input.getIntOr("Course", 0));
    }

    @Override
    protected @Nullable String lootName() {
        return "";
    }
}
