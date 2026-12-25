package net.mysticalcreatures.entity.mowz;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.fangs.FangEffects;
import org.jspecify.annotations.Nullable;

/**
 * A base das criaturas do Mowzie's Mobs 1.8.2. Tudo nelas conta pela animação em curso: o servidor escolhe uma, os dois lados
 * contam os ticks dela, e o golpe, o som e a partícula saem no tick certo ({@link #onAnim} e {@link #showAnim}). O saque cai no
 * fim da animação de morte.
 */
public abstract class MowzieCreature extends Creature {
    private static final EntityDataAccessor<Integer> ANIM = SynchedEntityData.defineId(MowzieCreature.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MARKS = SynchedEntityData.defineId(MowzieCreature.class, EntityDataSerializers.INT);
    /** As marcas que o cliente precisa ver; daqui para cima cada criatura tem as suas. */
    protected static final int ACTIVE = 1, SIDE = 2, FLAG = 4, MUSIC = 8, OWN = 16;
    private static final int SUNBLOCKED = 1 << 20;
    private MowzAnim anim = MowzAnim.NONE;
    private int animTick;
    private final @Nullable ServerBossEvent bar;
    private final Set<ServerPlayer> unseen = new HashSet<>();
    private @Nullable DamageSource lastBlow;
    private int playerMemory;
    private float shieldBreak;

    protected MowzieCreature(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        BossEvent.BossBarColor color = this.barColor();
        this.bar = color == null ? null : new ServerBossEvent(Mth.createInsecureUUID(this.random), this.getDisplayName(), color, BossEvent.BossBarOverlay.PROGRESS);
        if (this.bar != null) this.bar.setDarkenScreen(this.barDarkens());
    }

    /** A classe de cada espécie. */
    public static EntityType.EntityFactory<Creature> factory(Kind.Mowz species) {
        return switch (species) {
            case NAUT -> Wroughtnaut::new;
            case FROSTMAW -> Frostmaw::new;
            case UMVUTHANA, CRANE, RAPTOR -> Umvuthana::new;
            case UMVUTHI -> Umvuthi::new;
            case FOLIAATH -> Foliaath::new;
            case GROTTOL -> Grottol::new;
            case LANTERN -> Lantern::new;
            case NAGA -> Naga::new;
            case BLUFF -> Bluff::new;
            case ELOKOSA -> Elokosa::new;
            case SCULPTOR -> Sculptor::new;
            case NONE -> throw new IllegalArgumentException("sem espécie");
        };
    }

    /** O que cada espécie exige do lugar além da regra de luz, só para nascer sozinha no mundo. */
    public static boolean mayBeBorn(Kind kind, EntityType<Creature> type, ServerLevelAccessor level, BlockPos pos) {
        if (kind.ice != Kind.Ice.NONE) return net.mysticalcreatures.entity.ice.IceCreature.mayBeBorn(kind, type, level, pos);
        return switch (kind.mowz) {
            case RAPTOR -> pos.getY() >= 60 && Umvuthana.alone(level, pos);
            case FOLIAATH -> Foliaath.mayBeBorn(level, pos);
            case GROTTOL -> Grottol.mayBeBorn(level, pos);
            case NAGA -> Naga.mayBeBorn(level, pos);
            case ELOKOSA -> Elokosa.mayBeBorn(level, pos);
            // no mosteiro eles não brotam em cima do Escultor
            case BLUFF -> level.getEntitiesOfClass(Sculptor.class, new AABB(pos).inflate(8.0)).isEmpty();
            default -> true;
        };
    }

    // ---------------------------------------------------------------- animação

    /** Começa uma animação; repetir a mesma recomeça. */
    public final void animate(MowzAnim anim) {
        int count = (this.entityData.get(ANIM) >>> 10) + 1;
        this.entityData.set(ANIM, (count & 0x1FFFFF) << 10 | anim.ordinal());
    }

    public final MowzAnim anim() {
        return this.anim;
    }

    public final int animTick() {
        return this.animTick;
    }

    public final boolean idle() {
        return this.anim == MowzAnim.NONE;
    }

    /** Chamado no servidor a cada tick da animação, do primeiro ao último. */
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {}

    /** O mesmo, no cliente: partículas e sons que só ele precisa. */
    protected void showAnim(MowzAnim anim, int tick) {}

    /** A animação acabou sozinha; é a hora de emendar outra. */
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {}

    /** O tick da criatura no servidor, com a IA ligada. */
    protected void tickMind(ServerLevel level) {}

    /** O tick da criatura no cliente. */
    protected void tickShow() {}

    /** Quem está nesta animação não anda nem olha por conta própria. */
    protected boolean holds(MowzAnim anim) {
        return anim != MowzAnim.NONE;
    }

    protected @Nullable MowzAnim deathAnim() {
        return null;
    }

    /** A animação da dor, quando não há outra em curso. */
    protected @Nullable MowzAnim hurtAnim() {
        return null;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (ANIM.equals(accessor)) {
            this.anim = MowzAnim.byIndex(this.entityData.get(ANIM) & 1023);
            this.animTick = 0;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.isRemoved()) return;
        ServerLevel level = this.level() instanceof ServerLevel server ? server : null;
        if (level != null) {
            this.tickBar();
            this.mark(SUNBLOCKED, this.hasEffect(MowzEffects.SUNBLOCK));
        }
        if (FangEffects.helpless(this)) return;
        if (this.anim != MowzAnim.NONE && (level != null || this.animTick < this.anim.ticks)) {
            MowzAnim now = this.anim;
            this.animTick++;
            if (level == null) {
                this.showAnim(now, this.animTick);
            } else {
                this.onAnim(level, now, this.animTick);
                if (this.anim == now && this.animTick >= now.ticks && !this.isDeadOrDying()) {
                    this.animate(MowzAnim.NONE);
                    this.onAnimEnd(level, now);
                }
            }
        }
        if (level == null) this.tickShow();
        else if (!this.isNoAi() && !this.isDeadOrDying()) this.tickMind(level);
    }

    // ---------------------------------------------------------------- marcas

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ANIM, 0);
        builder.define(MARKS, 0);
    }

    protected final boolean marked(int mark) {
        return (this.entityData.get(MARKS) & mark) != 0;
    }

    protected final void mark(int mark, boolean on) {
        int now = this.entityData.get(MARKS);
        this.entityData.set(MARKS, on ? now | mark : now & ~mark);
    }

    /** Toca a música de chefe: acordado e caçando um jogador. */
    public final boolean playsMusic() {
        return this.marked(MUSIC) && this.isAlive() && !this.isSilent();
    }

    /** O nome da música em {@code music.*}; vazio = não tem. */
    public String music() {
        return "";
    }

    /** Este jogador está perto e em condição de ouvir a música. */
    public boolean isHeardBy(Player player) {
        return !player.isCreative() && !player.isSpectator() && this.distanceTo(player) < 64.0F;
    }

    // ---------------------------------------------------------------- morte e dor

    @Override
    public void die(DamageSource source) {
        super.die(source);
        MowzAnim death = this.deathAnim();
        if (death != null && this.isDeadOrDying() && this.anim != death) this.animate(death);
    }

    /** A tabela de saque deste corpo; nada = a da espécie, vazio = nenhuma. */
    protected @Nullable String lootName() {
        return null;
    }

    @Override
    protected void dropFromLootTable(ServerLevel level, DamageSource source, boolean playerKilled) {
        String name = this.lootName();
        if (name == null || !this.getLootTable().equals(this.getType().getDefaultLootTable())) super.dropFromLootTable(level, source, playerKilled);
        else if (!name.isEmpty()) this.dropFromLootTable(level, source, playerKilled, ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("entities/" + name)));
    }

    /** Mesmo demorando a cair, larga o saque na hora em que morre. */
    protected boolean dropsAtOnce() {
        return false;
    }

    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
        if (this.deathTicks() <= 0 || this.dropsAtOnce()) {
            super.dropAllDeathLoot(level, source);
            return;
        }
        this.lastBlow = source;
        this.playerMemory = this.lastHurtByPlayerMemoryTime;
    }

    @Override
    protected void tickDeath() {
        if (this.lastBlow != null && this.level() instanceof ServerLevel level) {
            // quem matou continua contando até o saque cair
            this.lastHurtByPlayerMemoryTime = this.playerMemory;
            if (this.deathTime + 1 >= this.deathTicks()) {
                DamageSource blow = this.lastBlow;
                this.lastBlow = null;
                super.dropAllDeathLoot(level, blow);
            }
        }
        super.tickDeath();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        MowzAnim pain = this.hurtAnim();
        if (hurt && pain != null && this.isAlive() && (this.idle() || this.anim == pain)) this.animate(pain);
        return hurt;
    }

    // ---------------------------------------------------------------- barra de chefe

    /** A cor da barra de chefe; nada = não tem. */
    protected BossEvent.@Nullable BossBarColor barColor() {
        return null;
    }

    /** O que a barra mostra: a vida, se ninguém disser outra coisa. */
    protected float barProgress() {
        return this.getHealth() / this.getMaxHealth();
    }

    protected boolean barShown() {
        return true;
    }

    /** O céu escurece para quem vê a barra. */
    protected boolean barDarkens() {
        return false;
    }

    protected Component barName() {
        return this.getDisplayName();
    }

    /** Mostra a barra a este jogador mesmo que ele ainda não o tenha visto. */
    protected final void showBar(ServerPlayer player) {
        if (this.bar == null) return;
        this.unseen.remove(player);
        this.bar.addPlayer(player);
    }

    private void tickBar() {
        if (this.bar == null) return;
        this.bar.setProgress(this.barProgress());
        this.bar.setVisible(this.barShown());
        this.bar.setName(this.barName());
        // só aparece para quem já viu o chefe de verdade
        this.unseen.removeIf(player -> {
            if (!this.getSensing().hasLineOfSight(player)) return false;
            this.bar.addPlayer(player);
            return true;
        });
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (this.bar != null) this.unseen.add(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        if (this.bar == null) return;
        this.unseen.remove(player);
        this.bar.removePlayer(player);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        if (this.bar != null) this.bar.setName(this.barName());
    }

    // ---------------------------------------------------------------- golpes

    /** Segundos em que o escudo de quem aparou fica no chão. */
    @Override
    public float getSecondsToDisableBlocking() {
        return this.shieldBreak > 0.0F ? this.shieldBreak : super.getSecondsToDisableBlocking();
    }

    /** O golpe com tantas vezes a força da criatura; {@code push} multiplica o empurrão. */
    protected final boolean strike(ServerLevel level, LivingEntity target, float power, float push, float shieldSeconds) {
        this.shieldBreak = shieldSeconds;
        boolean hit = target.hurtServer(level, this.damageSources().mobAttack(this), (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * power);
        this.shieldBreak = 0.0F;
        if (hit) {
            Vec3 way = target.getDeltaMovement();
            target.setDeltaMovement(way.x * push, way.y, way.z * push);
            target.needsSync = true;
            this.setLastHurtMob(target);
        }
        return hit;
    }

    /** Os vivos ao alcance, medido até a borda deles e com no máximo tantos blocos de desnível. */
    protected final List<LivingEntity> around(double range, double height) {
        return this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(range, height, range), other -> other != this && other.isAlive() && !other.isSpectator()
                && Math.abs(this.getY() - other.getY()) <= height && this.distanceTo(other) <= range + other.getBbWidth() / 2.0F);
    }

    /** O golpe em arco na frente do corpo, como o do original; devolve se pegou alguém. */
    protected final boolean sweep(ServerLevel level, double range, double height, float arc, float power, float push, float shieldSeconds) {
        boolean any = false;
        for (LivingEntity target : this.around(range, height)) {
            if (target instanceof Player player && player.isCreative() || this.isAlliedTo(target)) continue;
            double dx = target.getX() - this.getX(), dz = target.getZ() - this.getZ();
            if (Math.sqrt(dx * dx + dz * dz) - target.getBbWidth() / 2.0F > range || Math.abs(this.angleTo(target)) > arc / 2.0F) continue;
            any |= this.strike(level, target, power, push, shieldSeconds);
        }
        return any;
    }

    /** Quantos graus o outro está fora da frente do corpo. */
    protected final float angleTo(Entity other) {
        return Mth.wrapDegrees((float) Math.toDegrees(Mth.atan2(other.getZ() - this.getZ(), other.getX() - this.getX())) - 90.0F - this.yBodyRot);
    }

    /** A distância até o alvo, descontada a metade da largura dele; sem alvo, infinita. */
    protected final float reach() {
        LivingEntity target = this.getTarget();
        return target == null ? Float.POSITIVE_INFINITY : this.distanceTo(target) - target.getBbWidth() / 2.0F;
    }

    /** Vira para o alvo, no máximo tantos graus por tick. */
    protected final void face(@Nullable Entity target, float turn) {
        if (target == null) return;
        this.lookAt(target, turn, turn);
        this.getLookControl().setLookAt(target, turn, turn);
        this.yHeadRot = this.yBodyRot = this.getYRot();
    }

    /** Fica virado para onde está. */
    protected final void keepFacing() {
        this.setYRot(this.yRotO);
        this.yHeadRot = this.yBodyRot = this.getYRot();
    }

    protected static boolean huntable(@Nullable LivingEntity target) {
        return target != null && target.isAlive() && !(target instanceof Player player && (player.isCreative() || player.isSpectator()));
    }

    /** O ponto a tantos blocos na frente do corpo, tantos para a direita e tantos acima dos pés. */
    protected final Vec3 ahead(double front, double right, double up) {
        double yaw = Math.toRadians(this.yBodyRot);
        return new Vec3(this.getX() - Math.sin(yaw) * front - Math.cos(yaw) * right, this.getY() + up, this.getZ() + Math.cos(yaw) * front - Math.sin(yaw) * right);
    }

    // ---------------------------------------------------------------- ajudas

    protected static @Nullable SoundEvent mowzSound(String event) {
        return MysticalCreatures.sound("mowz." + event);
    }

    protected final void sound(String event, float volume, float pitch) {
        SoundEvent sound = mowzSound(event);
        if (sound != null) this.playSound(sound, volume, pitch);
    }

    /** Uma partícula com rumo próprio, mandada pelo servidor. */
    protected static void puff(ServerLevel level, ParticleOptions particle, Vec3 at, Vec3 way) {
        level.sendParticles(particle, at.x, at.y, at.z, 0, way.x, way.y, way.z, 1.0);
    }

    protected final void shake(ServerLevel level, float radius, float power, int ticks, int fade) {
        Shake.send(level, this.position(), radius, power, ticks, fade);
    }

    /** O que o desenho precisa saber além do comum; cada criatura completa. */
    public void look(MowzLook look, float partialTick) {
        look.reset();
        look.anim = this.anim;
        look.tick = this.animTick;
        look.partial = FangEffects.helpless(this) || this.anim != MowzAnim.NONE && this.animTick >= this.anim.ticks ? 0.0F : partialTick;
        look.active = this.marked(ACTIVE);
        look.side = this.marked(SIDE);
        look.flag = this.marked(FLAG);
        look.sunblock = this.marked(SUNBLOCKED);
    }

    /** Segura o andar e o olhar enquanto a animação toma o corpo. */
    public static final class HoldStill extends Goal {
        private final MowzieCreature self;

        public HoldStill(MowzieCreature self) {
            this.self = self;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.self.holds(this.self.anim);
        }

        @Override
        public void start() {
            this.self.getNavigation().stop();
        }
    }
}
