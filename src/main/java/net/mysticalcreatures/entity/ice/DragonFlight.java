package net.mysticalcreatures.entity.ice;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** O rumo do dragão no ar: para onde vai quando passeia, volta para casa, escolta o dono ou ataca, e como o corpo dele chega lá. */
final class DragonFlight {
    /** Mais alto que isto ele não vai. */
    static final double CEILING = 256.0;
    /** Até onde o passeio se afasta do lar e a escolta do dono. */
    private static final int RANGE = 40;
    private final Dragon self;
    private final Wings wings;
    private final Feet feet;
    private @Nullable Vec3 target, preyWas, wasAt;
    private @Nullable LivingEntity hunted;

    DragonFlight(Dragon self) {
        this.self = self;
        this.wings = new Wings(self);
        this.feet = new Feet(self);
    }

    @Nullable Vec3 target() {
        return this.target;
    }

    void head(Vec3 target) {
        this.target = target;
    }

    /** Guarda de onde ele viu a caça pela primeira vez: é nessa linha que ele a sobrevoa. */
    void hunt(@Nullable LivingEntity prey) {
        if (this.hunted == prey) return;
        this.preyWas = (prey == null ? this.self : prey).position();
        this.wasAt = this.self.position();
        this.hunted = prey;
    }

    MoveControl<?> control(MoveControl<?> now, boolean aloft) {
        if (aloft && now != this.wings) {
            this.wings.pace = 0.0F;
            return this.wings;
        }
        return aloft ? this.wings : this.feet;
    }

    /** Uma vez por tick, com as asas (ou as nadadeiras) no comando. */
    void steer() {
        Dragon dragon = this.self;
        LivingEntity prey = dragon.getTarget();
        boolean swims = dragon.swimsWell() && dragon.isInWater();
        if (prey != null && prey.isAlive() && dragon.level() instanceof ServerLevel level) {
            if (swims) dragon.air = Dragon.Air.TACKLE;
            double above = 5.0 + dragon.stage() * 2;
            switch (dragon.air) {
                case TACKLE -> this.target = new Vec3(prey.getX(), prey.getY() + prey.getBbHeight(), prey.getZ());
                case HOVER_BLAST -> {
                    double far = dragon.distanceToSqr(prey.getX(), dragon.getY(), prey.getZ());
                    if (this.target == null || far < 16.0 || far > 900.0) this.target = prey.position().add(dragon.getRandom().nextInt(20) - 10, above, dragon.getRandom().nextInt(20) - 10);
                    dragon.bombard(level, prey);
                }
                case SCORCH_STREAM -> {
                    if (this.preyWas == null || this.wasAt == null) this.hunt(prey);
                    if (this.preyWas != null && this.wasAt != null) {
                        // passa por cima da caça e volta, soprando
                        Vec3 way = this.preyWas.subtract(this.wasAt).multiply(1.0, 0.0, 1.0);
                        this.target = prey.position().add(way.x, above, way.z);
                        dragon.scorch(level, prey);
                        if (dragon.distanceToSqr(this.target) < 100.0) this.target = prey.position().add(-way.x, above, -way.z);
                    }
                }
            }
        } else if (this.target == null || dragon.distanceToSqr(this.target) < 4.0 || !swims && (dragon.isFlying() || dragon.isHovering()) && !dragon.level().isEmptyBlock(BlockPos.containing(this.target)) || this.escorts() && this.farFromOwner()) {
            BlockPos next = swims ? this.escorts() ? this.wetEscort() : this.wetWander() : null;
            if (this.escorts() && !swims) next = this.escort();
            else if (dragon.isRoosting() && dragon.home() != null) next = BlockPos.containing(dragon.home()).above(dragon.distanceToSqr(dragon.home()) > 200.0 ? 30 : 0);
            else if (next == null) next = this.wander();
            if (next != null) this.target = Vec3.atCenterOf(next);
        }
        if (this.target == null) return;
        if (this.target.y > CEILING) this.target = new Vec3(this.target.x, CEILING, this.target.z);
        if (this.target.y >= dragon.getY()) dragon.setDeltaMovement(dragon.getDeltaMovement().add(0.0, 0.1, 0.0));
    }

    private boolean escorts() {
        return this.self.petMode() == IceMount.ESCORT && this.self.getOwner() != null;
    }

    private boolean farFromOwner() {
        LivingEntity owner = this.self.getOwner();
        return owner != null && this.self.distanceTo(owner) > 10.0F;
    }

    private boolean fits(BlockPos pos) {
        return this.self.distanceToSqr(Vec3.atCenterOf(pos)) > 6.0 && !this.self.isBlocked(Vec3.atCenterOf(pos));
    }

    /** Bem alto ele mantém a altura; perto do chão, sobe. */
    private int height(BlockPos ground) {
        RandomSource random = this.self.getRandom();
        int y = (int) this.self.getY();
        return y - ground.getY() > 16 ? (int) Math.min(CEILING, y + random.nextInt(16) - 8.0) : y + random.nextInt(16) + 1;
    }

    private BlockPos groundAt(BlockPos pos) {
        return this.self.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
    }

    private @Nullable BlockPos wander() {
        RandomSource random = this.self.getRandom();
        Vec3 home = this.self.home();
        if (home != null) {
            BlockPos ground = this.groundAt(this.self.blockPosition());
            for (int i = 0; i < 10; i++) {
                BlockPos pos = new BlockPos(Mth.floor(home.x) + random.nextInt(RANGE * 2) - RANGE, this.height(ground), Mth.floor(home.z) + random.nextInt(RANGE * 2) - RANGE);
                if (this.fits(pos)) return pos;
            }
        }
        double radius = 12.0 * 0.7 * this.self.size() / 3.0, angle = Math.toRadians(this.self.yBodyRot) + (random.nextBoolean() ? 1.0F : -1.0F) * random.nextFloat();
        BlockPos column = BlockPos.containing(this.self.getX() - Math.sin(angle) * radius, 0.0, this.self.getZ() + Math.cos(angle) * radius), pos = column.atY(this.height(this.groundAt(column)));
        return this.fits(pos) ? pos : null;
    }

    private @Nullable BlockPos escort() {
        LivingEntity owner = this.self.getOwner();
        if (owner == null) return null;
        RandomSource random = this.self.getRandom();
        BlockPos at = owner.blockPosition();
        boolean high = at.getY() - this.groundAt(at).getY() > 16;
        for (int i = 0; i < 10; i++) {
            BlockPos pos = at.offset(random.nextInt(RANGE) - RANGE / 2, high ? 0 : 8 + random.nextInt(16), random.nextInt(RANGE) - RANGE / 2);
            if (this.fits(pos)) return pos;
        }
        return null;
    }

    private @Nullable BlockPos wetWander() {
        RandomSource random = this.self.getRandom();
        double radius = 0.525 * this.self.size() / 3.0 * 7.0 + random.nextInt(this.self.stage() * 6), angle = Math.toRadians(this.self.yBodyRot) + (random.nextBoolean() ? 1.0F : -1.0F) * random.nextFloat();
        BlockPos column = BlockPos.containing(this.self.getX() - Math.sin(angle) * radius, 0.0, this.self.getZ() + Math.cos(angle) * radius), pos = column.atY(this.height(this.groundAt(column)));
        if (this.wet(pos.below(2))) pos = pos.below(random.nextInt(10) + 1);
        return this.self.distanceToSqr(Vec3.atCenterOf(pos)) > 6.0 && this.wet(pos) ? pos : null;
    }

    private boolean wet(BlockPos pos) {
        return this.self.level().getFluidState(pos).is(FluidTags.WATER);
    }

    private BlockPos wetEscort() {
        LivingEntity owner = this.self.getOwner();
        if (owner == null) return this.self.blockPosition();
        double wide = this.self.getBbWidth();
        if (Math.abs(this.self.getX() - owner.getX()) < wide && Math.abs(this.self.getZ() - owner.getZ()) < wide) return this.self.blockPosition();
        if (owner.getY() - this.self.getY() > 8.0 + this.self.getBbHeight() && !this.wet(owner.blockPosition().below())) this.self.takeOff();
        return owner.blockPosition();
    }

    /** Voa em curvas largas: ganha embalo na reta e o perde na curva. */
    private static final class Wings extends MoveControl<Dragon> {
        private float pace;

        Wings(Dragon dragon) {
            super(dragon);
        }

        private static float approach(float value, float goal, float step) {
            return value < goal ? Math.min(value + step, goal) : Math.max(value - step, goal);
        }

        @Override
        public void tick() {
            Dragon dragon = this.mob;
            Vec3 goal = dragon.flight.target;
            if (dragon.horizontalCollision) {
                dragon.setYRot(dragon.getYRot() + 180.0F);
                this.pace = 0.1F;
                dragon.flight.target = null;
                return;
            }
            if (goal == null) return;
            double dx = goal.x - dragon.getX(), dy = goal.y - dragon.getY(), dz = goal.z - dragon.getZ(), flat = Math.max(Math.sqrt(dx * dx + dz * dz), 0.01), share = 1.0 - Math.abs(dy * 0.7) / flat;
            dx *= share;
            dz *= share;
            flat = Math.sqrt(dx * dx + dz * dz);
            double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (far <= 1.0) return;
            float before = dragon.getYRot(), wanted = (float) Math.toDegrees(Mth.atan2(dz, dx)) - 90.0F, most = dragon.air == Dragon.Air.TACKLE && dragon.getTarget() != null ? 10.0F : 4.0F;
            dragon.setYRot(before + Math.clamp(Mth.wrapDegrees(wanted - before), -most, most));
            dragon.yBodyRot = dragon.getYRot();
            if (Math.abs(Mth.wrapDegrees(dragon.getYRot() - before)) < 3.0F) {
                this.pace = approach(this.pace, 1.8F, 0.005F * (1.8F / Math.max(this.pace, 0.01F)));
            } else {
                this.pace = approach(this.pace, 0.2F, 0.025F);
                if (far < 100.0 && dragon.getTarget() != null) this.pace *= (float) (far / 100.0);
            }
            float climb = (float) Math.toDegrees(Mth.atan2(dy, flat));
            dragon.setXRot(-climb);
            if (dragon.swimsWell() && dragon.isInWater()) this.pace *= 0.3F;
            this.pace *= (float) Math.min(1.0, far / 50.0 + 0.3);
            double yaw = Math.toRadians(dragon.getYRot() + 90.0F);
            dragon.setDeltaMovement(dragon.getDeltaMovement().add(push(this.pace * Math.cos(yaw) * Math.abs(dx / far)), push(this.pace * Math.sin(Math.toRadians(climb)) * Math.abs(dy / far)), push(this.pace * Math.sin(yaw) * Math.abs(dz / far))));
        }

        private static double push(double way) {
            return Math.clamp(way * 0.2, -0.2, 0.2);
        }
    }

    /** No chão, quanto maior, mais devagar ele se vira. */
    private static final class Feet extends MoveControl<Dragon> {
        Feet(Dragon dragon) {
            super(dragon);
        }

        @Override
        public void tick() {
            Dragon dragon = this.mob;
            if (this.operation == Operation.MOVE_TO) {
                this.operation = Operation.WAIT;
                double dx = this.wantedX - dragon.getX(), dy = this.wantedY - dragon.getY(), dz = this.wantedZ - dragon.getZ();
                if (dx * dx + dy * dy + dz * dz < MIN_SPEED_SQR) {
                    dragon.setZza(0.0F);
                    return;
                }
                float most = dragon.getBbWidth() > 2.0F ? 5.0F + 10.0F * (1.0F - Math.min(dragon.days(), Dragon.GROWN) / (float) Dragon.GROWN) : 70.0F;
                dragon.setYRot(this.rotlerp(dragon.getYRot(), (float) Math.toDegrees(Mth.atan2(dz, dx)) - 90.0F, most));
                dragon.setSpeed((float) (this.speedModifier * dragon.getAttributeValue(Attributes.MOVEMENT_SPEED)));
                if (dy > dragon.maxUpStep() && dx * dx + dz * dz < Math.max(1.0F, dragon.getBbWidth() / 2.0F)) {
                    dragon.getJumpControl().jump();
                    this.operation = Operation.JUMPING;
                }
            } else if (this.operation == Operation.JUMPING) {
                dragon.setSpeed((float) (this.speedModifier * dragon.getAttributeValue(Attributes.MOVEMENT_SPEED)));
                if (dragon.onGround()) this.operation = Operation.WAIT;
            } else if (this.operation == Operation.STRAFE) {
                super.tick();
            } else {
                dragon.setZza(0.0F);
            }
        }
    }
}
