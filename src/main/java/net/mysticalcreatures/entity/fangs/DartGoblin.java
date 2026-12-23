package net.mysticalcreatures.entity.fangs;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.FangItems;
import org.jspecify.annotations.Nullable;

/** O goblin da zarabatana: para a 14 blocos, sopra um dardo envenenado e foge de quem o fere. */
public class DartGoblin extends Skirmisher {
    public static final int SHOT = 20, SHOT_RELEASE = 13, COOLDOWN = 25;
    static final double RANGE = 14.0;
    private int cooldown, flee;
    private @Nullable Vec3 danger;
    private @Nullable LivingEntity aim;

    public DartGoblin(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt) {
            Entity attacker = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
            this.danger = attacker != null ? attacker.position() : this.position().add(this.getDeltaMovement().scale(-5.0));
            this.flee = 40;
            this.aim = null;
            this.stopAct();
        }
        return hurt;
    }

    public void shoot(LivingEntity target) {
        this.aim = target;
        this.act(Action.ATTACK, SHOT);
    }

    @Override
    protected void onAct(ServerLevel level, Action action, int tick) {
        if (tick != SHOT_RELEASE || this.aim == null || !this.aim.isAlive()) return;
        PoisonousDart dart = new PoisonousDart(this, new ItemStack(FangItems.POISONOUS_DART), null);
        double dx = this.aim.getX() - this.getX(), dy = this.aim.getY(0.3333) - this.getEyeY(), dz = this.aim.getZ() - this.getZ();
        dart.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.2, dz, 1.6F, 8.0F);
        level.addFreshEntity(dart);
        this.sound("blowgun_shoot", 0.8F, 1.4F + this.random.nextFloat() * 0.2F);
        this.aim = null;
    }

    @Override
    protected void onActEnd(ServerLevel level, Action action) {
        this.cooldown = COOLDOWN;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        if (this.cooldown > 0) this.cooldown--;
        if (this.acting()) return;
        if (this.flee > 0 && this.danger != null) {
            this.flee--;
            if (this.position().distanceTo(this.danger) >= 10.0) {
                this.flee = 0;
                this.danger = null;
                this.getNavigation().stop();
            } else {
                Vec3 to = this.position().add(this.position().subtract(this.danger).normalize().scale(8.0));
                this.getNavigation().moveTo(to.x, to.y, to.z, 1.5);
            }
            return;
        }
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) return;
        if (this.distanceTo(target) > RANGE || !this.hasLineOfSight(target)) {
            // no original, 0,38× da velocidade: quase parado; aqui, o passo normal
            this.getNavigation().moveTo(target, 1.0);
            return;
        }
        this.getNavigation().stop();
        this.face(target.position());
        if (this.cooldown == 0) this.shoot(target);
    }
}
