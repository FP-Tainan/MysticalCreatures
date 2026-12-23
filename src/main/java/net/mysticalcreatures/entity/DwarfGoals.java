package net.mysticalcreatures.entity;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature.Action;
import org.jspecify.annotations.Nullable;

/** As metas dos anões vivos (Dwarfs Tyranny, fatia 14). */
final class DwarfGoals {
    private DwarfGoals() {}

    private static ServerLevel level(Creature mob) {
        return (ServerLevel) mob.level();
    }

    /** O jogador mais perto, à vista, que passa na condição (criativo e espectador nunca). */
    static @Nullable Player nearestPlayer(Dwarf dwarf, double range, double height, Predicate<Player> filter) {
        return level(dwarf).getEntitiesOfClass(Player.class, dwarf.getBoundingBox().inflate(range, height, range),
                        player -> player.isAlive() && !player.isSpectator() && !player.isCreative() && filter.test(player) && dwarf.hasLineOfSight(player))
                .stream().min(Comparator.comparingDouble(dwarf::distanceToSqr)).orElse(null);
    }

    /** Parado, olhando para o freguês ou para quem lhe deu a gema. */
    static final class Busy extends Goal {
        private final Dwarf dwarf;

        Busy(Dwarf dwarf) {
            this.dwarf = dwarf;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return this.dwarf.customer != null || this.dwarf.isExchanging();
        }

        @Override
        public void start() {
            this.dwarf.getNavigation().stop();
        }

        @Override
        public void tick() {
            this.dwarf.getNavigation().stop();
            Player player = this.dwarf.customer != null ? this.dwarf.customer : this.dwarf.exchangePartner();
            if (player != null) this.dwarf.getLookControl().setLookAt(player, 30.0F, 30.0F);
        }
    }

    /** Passeio de quem tem oficina: nove em dez vezes para algum canto dela. */
    static final class WorkStroll extends WaterAvoidingRandomStrollGoal {
        private final Creature worker;
        private final Supplier<DwarfPlaces.@Nullable Place> workplace;

        WorkStroll(Creature worker, Supplier<DwarfPlaces.@Nullable Place> workplace) {
            super(worker, 1.0);
            this.worker = worker;
            this.workplace = workplace;
        }

        @Override
        public boolean canUse() {
            return this.worker.getTarget() == null && super.canUse();
        }

        @Override
        protected @Nullable Vec3 getPosition() {
            DwarfPlaces.Place place = this.workplace.get();
            RandomSource random = this.worker.getRandom();
            if (place == null || random.nextInt(10) == 0) return super.getPosition();
            Vec3 spot = DwarfPlaces.spotInside(level(this.worker), place.box(), random, 12, false);
            if (spot != null) return spot;
            return LandRandomPos.getPosTowards(this.worker, 10, 7, Vec3.atCenterOf(place.box().getCenter()));
        }
    }

    // ---------------------------------------------------------------- descanso, conversa e pausas

    /**
     * Sentar para descansar: de tempos em tempos ou sempre que está ferido, vai à casa dele (ou senta onde está) e
     * recupera um ponto a cada 2 segundos. O rei, tendo trono, passa minutos nele, virado para o centro da vila.
     */
    static final class Rest extends Goal {
        private static final int TURN_TICKS = 20;
        private final Dwarf dwarf;
        private @Nullable Vec3 spot;
        private float facing;
        private boolean throne, healing;
        /** 0 indo, 1 sentando, 2 sentado, 3 levantando, 4 pronto. */
        private int phase;
        private int timer;

        Rest(Dwarf dwarf) {
            this.dwarf = dwarf;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            boolean hurt = this.dwarf.getHealth() < this.dwarf.getMaxHealth();
            boolean king = this.dwarf.job() == Kind.Dwarf.KING && this.dwarf.throneIn <= 0;
            if (this.dwarf.restRetry > 0 || !hurt && this.dwarf.restIn > 0 && !king || !this.dwarf.isCalm() || this.dwarf.patrol.isActive()) return false;
            this.throne = false;
            this.spot = null;
            if (king) {
                this.dwarf.throneIn = 200;
                this.findThrone();
            }
            if (!this.throne && !hurt && this.dwarf.restIn > 0) return false;
            if (!this.isSafe()) {
                this.dwarf.restRetry = 100;
                return false;
            }
            if (!this.throne) this.findSpot(hurt);
            this.healing = hurt;
            return true;
        }

        private void findThrone() {
            DwarfPlaces.Place hall = DwarfPlaces.nearest(level(this.dwarf), this.dwarf.blockPosition(), "village_chief_house_1"::equals);
            if (hall == null) return;
            BlockPos seat = hall.at(12, 2, 6);
            if (!level(this.dwarf).getBlockState(seat.above()).getCollisionShape(level(this.dwarf), seat.above()).isEmpty()) return;
            double height = level(this.dwarf).getBlockState(seat).getCollisionShape(level(this.dwarf), seat).max(net.minecraft.core.Direction.Axis.Y);
            this.throne = true;
            this.spot = new Vec3(seat.getX() + 0.5, seat.getY() + (height > 0.0 ? Math.min(height, 1.0) : 0.0), seat.getZ() + 0.5);
            DwarfPlaces.Place center = DwarfPlaces.nearest(level(this.dwarf), this.dwarf.blockPosition(), "village_center_1"::equals);
            Vec3 to = Vec3.atCenterOf(center != null ? center.box().getCenter() : hall.at(0, 2, 6)).subtract(this.spot);
            this.facing = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        }

        private void findSpot(boolean hurt) {
            ServerLevel level = level(this.dwarf);
            DwarfPlaces.Place home = DwarfPlaces.nearest(level, this.dwarf.blockPosition(), DwarfPlaces.restPlace(this.dwarf.job()));
            if (home != null) this.spot = DwarfPlaces.spotInside(level, home.box(), this.dwarf.getRandom(), 24, true);
            else if (hurt) this.spot = DwarfPlaces.roofedNear(level, this.dwarf.blockPosition(), this.dwarf.getRandom());
            // o lugar já tem dono: senta onde está
            if (this.spot != null && !level.getEntitiesOfClass(Dwarf.class, new net.minecraft.world.phys.AABB(this.spot, this.spot).inflate(2.0), other -> other != this.dwarf && other.isResting()).isEmpty()) this.spot = null;
        }

        /** Sem monstro a 8 blocos nem jogador malvisto por perto. */
        private boolean isSafe() {
            ServerLevel level = level(this.dwarf);
            return level.getEntitiesOfClass(LivingEntity.class, this.dwarf.getBoundingBox().inflate(8.0, 4.0, 8.0),
                    entity -> entity.isAlive() && (Dwarf.isFoe(entity) || entity instanceof Player player && !player.isSpectator() && DwarfReputation.of(player) <= -3.0)
                            && this.dwarf.hasLineOfSight(entity)).isEmpty();
        }

        @Override
        public boolean canContinueToUse() {
            return this.phase < 4 && this.dwarf.isCalm() && (this.dwarf.tickCount % 20 != 0 || this.isSafe());
        }

        @Override
        public void start() {
            this.phase = 0;
            this.timer = 0;
            if (this.spot == null) this.sit();
            else this.dwarf.getNavigation().moveTo(this.spot.x, this.spot.y, this.spot.z, 1.0);
        }

        private void sit() {
            this.dwarf.getNavigation().stop();
            if (this.throne && this.spot != null) this.dwarf.snapTo(this.spot.x, this.spot.y, this.spot.z, this.dwarf.getYRot(), 0.0F);
            this.phase = 1;
            this.timer = TURN_TICKS;
            this.dwarf.perform(Action.SIT_DOWN, TURN_TICKS + 2);
        }

        @Override
        public void tick() {
            if (this.throne && this.phase > 0) {
                float turn = net.minecraft.util.Mth.approachDegrees(this.dwarf.getYRot(), this.facing, 12.0F);
                this.dwarf.setYRot(turn);
                this.dwarf.setYHeadRot(turn);
                this.dwarf.setYBodyRot(turn);
            }
            switch (this.phase) {
                case 0 -> {
                    boolean there = this.spot == null || this.dwarf.distanceToSqr(this.spot) < (this.throne ? 2.25 : 0.8);
                    if (there || ++this.timer > 600) this.sit();
                    else if (this.dwarf.getNavigation().isDone()) {
                        // sem caminho até lá, senta onde está
                        if (this.timer > 40 && !this.throne) this.sit();
                        else if (this.timer > 40) this.phase = 4;
                        else this.dwarf.getNavigation().moveTo(this.spot.x, this.spot.y, this.spot.z, 1.0);
                    }
                }
                case 1 -> {
                    if (--this.timer > 0) return;
                    this.phase = 2;
                    this.dwarf.setInSittingPose(true);
                    this.dwarf.endAction(Action.SIT_DOWN);
                    RandomSource random = this.dwarf.getRandom();
                    this.timer = this.throne ? 3600 + random.nextInt(2400) : 600 + random.nextInt(1800);
                }
                case 2 -> {
                    this.timer--;
                    if (this.dwarf.tickCount % 40 == 0) this.dwarf.heal(1.0F);
                    boolean rested = this.healing ? this.dwarf.getHealth() >= this.dwarf.getMaxHealth() : this.timer <= 0;
                    if (!rested) return;
                    this.phase = 3;
                    this.timer = TURN_TICKS;
                    this.dwarf.setInSittingPose(false);
                    this.dwarf.perform(Action.SIT_UP, TURN_TICKS);
                }
                default -> {
                    if (--this.timer <= 0) this.phase = 4;
                }
            }
        }

        @Override
        public void stop() {
            this.dwarf.setInSittingPose(false);
            this.dwarf.endAction(Action.SIT_DOWN, Action.SIT_UP);
            this.dwarf.getNavigation().stop();
            this.dwarf.restRetry = 100;
            if (!this.throne) this.dwarf.restIn = 6000 + this.dwarf.getRandom().nextInt(6000);
        }
    }

    /** Dois anões param e conversam por seis segundos; quem convida anda até o outro. */
    static final class Talk extends Goal {
        private static final int TALK_TICKS = 120;
        private final Dwarf dwarf;
        private int age, near, unseen;
        private boolean talking;

        Talk(Dwarf dwarf) {
            this.dwarf = dwarf;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        private boolean isFree(Dwarf dwarf) {
            return dwarf.isTalkative() && dwarf.isCalm() && !dwarf.isResting() && dwarf.getHealth() >= dwarf.getMaxHealth() && !dwarf.patrol.isActive();
        }

        @Override
        public boolean canUse() {
            if (this.dwarf.partner != null) return this.dwarf.invited && this.dwarf.partner.isAlive();
            if (this.dwarf.talkIn > 0 || !this.isFree(this.dwarf)) return false;
            Dwarf other = level(this.dwarf).getEntitiesOfClass(Dwarf.class, this.dwarf.getBoundingBox().inflate(5.0, 1.25, 5.0),
                            dwarf -> dwarf != this.dwarf && dwarf.partner == null && this.isFree(dwarf) && this.dwarf.hasLineOfSight(dwarf))
                    .stream().min(Comparator.comparingDouble(this.dwarf::distanceToSqr)).orElse(null);
            if (other == null) {
                this.dwarf.talkIn = 20 + this.dwarf.getRandom().nextInt(41);
                return false;
            }
            this.dwarf.partner = other;
            this.dwarf.invited = false;
            other.partner = this.dwarf;
            other.invited = true;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            Dwarf other = this.dwarf.partner;
            if (other == null || !other.isAlive() || other.partner != this.dwarf || !this.isFree(this.dwarf) || !this.isFree(other) || this.unseen > 20) return false;
            double distance = this.dwarf.distanceToSqr(other);
            if (this.talking) return this.age < TALK_TICKS && distance <= 16.0;
            return this.age < 160 && distance <= 100.0;
        }

        @Override
        public void start() {
            this.age = this.near = this.unseen = 0;
            this.talking = false;
            this.dwarf.getNavigation().stop();
        }

        @Override
        public void tick() {
            Dwarf other = this.dwarf.partner;
            if (other == null) return;
            this.age++;
            this.dwarf.getLookControl().setLookAt(other, 30.0F, 30.0F);
            this.unseen = this.dwarf.hasLineOfSight(other) ? 0 : this.unseen + 1;
            if (this.talking) {
                Vec3 to = other.position().subtract(this.dwarf.position());
                this.dwarf.setYBodyRot(net.minecraft.util.Mth.approachDegrees(this.dwarf.yBodyRot, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), 30.0F));
                return;
            }
            boolean close = this.dwarf.distanceToSqr(other) <= 7.5625 && this.dwarf.onGround() && other.onGround();
            this.near = close ? this.near + 1 : 0;
            if (close) this.dwarf.getNavigation().stop();
            else if (!this.dwarf.invited && this.age % 10 == 1) this.dwarf.getNavigation().moveTo(other, 0.8);
            if (this.near < 12) return;
            this.talking = true;
            this.age = 0;
            this.dwarf.perform(this.dwarf.invited ? Action.TALK_B : Action.TALK_A, TALK_TICKS);
        }

        @Override
        public void stop() {
            Dwarf other = this.dwarf.partner;
            this.dwarf.partner = null;
            this.dwarf.invited = false;
            if (other != null && other.partner == this.dwarf) other.partner = null;
            this.dwarf.endAction(Action.TALK_A, Action.TALK_B);
            this.dwarf.getNavigation().stop();
            this.dwarf.talkIn = 400 + this.dwarf.getRandom().nextInt(401);
        }
    }

    /** À toa, coça a barba, boceja, olha a ferramenta: uma das pausas do ofício, por três segundos. */
    static final class Break extends Goal {
        private static final Action[] BREAKS = {Action.BREAK1, Action.BREAK2, Action.BREAK3, Action.BREAK4, Action.BREAK5};
        private final Dwarf dwarf;
        private int last = -1, repeats;

        Break(Dwarf dwarf) {
            this.dwarf = dwarf;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private int count() {
            return switch (this.dwarf.job()) {
                case VILLAGER, BLACKSMITH, GUARD -> this.dwarf.getMainHandItem().isEmpty() ? 4 : 5;
                case JEWELER -> 2;
                default -> 1;
            };
        }

        @Override
        public boolean canUse() {
            return this.dwarf.breakIn <= 0 && this.dwarf.isCalm() && !this.dwarf.isResting() && this.dwarf.partner == null && this.dwarf.onGround() && this.dwarf.getNavigation().isDone()
                    && this.dwarf.getHealth() >= this.dwarf.getMaxHealth() && this.dwarf.action() == Action.NONE;
        }

        @Override
        public boolean canContinueToUse() {
            return this.dwarf.isCalm() && this.dwarf.action() == BREAKS[this.last];
        }

        @Override
        public void start() {
            int count = this.count(), pick = this.dwarf.getRandom().nextInt(count);
            // nunca a mesma três vezes seguidas
            if (pick == this.last && ++this.repeats >= 2 && count > 1) pick = (pick + 1) % count;
            if (pick != this.last) this.repeats = 0;
            this.last = pick;
            this.dwarf.perform(BREAKS[pick], 60);
        }

        @Override
        public void tick() {
            this.dwarf.setYHeadRot(this.dwarf.yBodyRot);
        }

        @Override
        public void stop() {
            this.dwarf.endAction(BREAKS);
            this.dwarf.breakIn = 400 + this.dwarf.getRandom().nextInt(501);
        }
    }

    /** O tambor chamou: vai até 3 blocos dele. */
    static final class Called extends Goal {
        private final Dwarf dwarf;

        Called(Dwarf dwarf) {
            this.dwarf = dwarf;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.dwarf.called() != null && this.dwarf.getTarget() == null;
        }

        @Override
        public void tick() {
            BlockPos drum = this.dwarf.called();
            if (drum == null) return;
            if (drum.distToCenterSqr(this.dwarf.position()) <= 9.0) this.dwarf.answered();
            else if (this.dwarf.tickCount % 10 == 0 || this.dwarf.getNavigation().isDone()) this.dwarf.getNavigation().moveTo(drum.getX() + 0.5, drum.getY(), drum.getZ() + 0.5, 1.0);
        }

        @Override
        public void stop() {
            this.dwarf.getNavigation().stop();
        }
    }

    // ---------------------------------------------------------------- o que acham do jogador

    /** Cruzou com um jogador de quem gosta ou não: aceno, presente (a 5 de reputação) ou cuspe. */
    static final class Greet extends Goal {
        private final Dwarf dwarf;
        private @Nullable Player player;
        private Action gesture = Action.NONE;
        private ItemStack gift = ItemStack.EMPTY;
        private int age, shown;

        Greet(Dwarf dwarf) {
            this.dwarf = dwarf;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            if (this.dwarf.greetIn > 0) return false;
            RandomSource random = this.dwarf.getRandom();
            this.dwarf.greetIn = 100 + random.nextInt(101);
            if (!this.dwarf.isCalm() || this.dwarf.isResting()) return false;
            this.player = nearestPlayer(this.dwarf, 7.0, 3.0, player -> DwarfReputation.of(player) >= 2.0 || DwarfReputation.of(player) <= -3.0);
            if (this.player == null) return false;
            this.dwarf.greetIn = 400 + random.nextInt(401);
            this.gesture = this.choose(DwarfReputation.of(this.player), random);
            return this.gesture != Action.NONE;
        }

        private Action choose(double reputation, RandomSource random) {
            Kind.Dwarf job = this.dwarf.job();
            if (reputation <= -3.0) {
                if (job == Kind.Dwarf.GUARD && reputation <= -4.0) return Action.NONE;
                return this.dwarf.distanceToSqr(this.player) <= 25.0 && random.nextInt(5) == 0 ? Action.SPIT : Action.NONE;
            }
            boolean generous = job == Kind.Dwarf.VILLAGER || job == Kind.Dwarf.BLACKSMITH || job == Kind.Dwarf.JEWELER;
            if (reputation >= 5.0 && generous && this.dwarf.canGiveGift(this.player) && random.nextInt(20) == 0) {
                this.gift = DwarfGems.reward(1 + random.nextInt(3), random);
                return Action.GIFT;
            }
            return job != Kind.Dwarf.INNKEEPER && job != Kind.Dwarf.KING && random.nextInt(4) == 0 ? Action.WAVE : Action.NONE;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.player == null || !this.player.isAlive() || !this.dwarf.isCalm() || this.dwarf.distanceToSqr(this.player) > 100.0) return false;
            double reputation = DwarfReputation.of(this.player);
            if (this.gesture == Action.SPIT ? reputation > -3.0 : reputation < 2.0) return false;
            return this.gesture == Action.GIFT ? this.age < 180 && this.shown < 40 : this.age < 40;
        }

        @Override
        public void start() {
            this.age = this.shown = 0;
            this.dwarf.getNavigation().stop();
            if (this.gesture != Action.GIFT) this.dwarf.perform(this.gesture, 40);
        }

        @Override
        public void tick() {
            this.age++;
            this.dwarf.getLookControl().setLookAt(this.player, 30.0F, 30.0F);
            if (this.gesture == Action.SPIT && this.age == 14) spit(this.dwarf, this.player);
            if (this.gesture != Action.GIFT) return;
            if (this.shown == 0 && this.dwarf.distanceToSqr(this.player) > 6.25) {
                if (this.age % 10 == 1) this.dwarf.getNavigation().moveTo(this.player, 0.8);
                return;
            }
            if (this.shown++ == 0) {
                this.dwarf.getNavigation().stop();
                this.dwarf.setGift(this.gift);
                this.dwarf.perform(Action.GIFT, 40);
            } else if (this.shown == 35) {
                this.dwarf.toss(this.gift, this.player);
                this.dwarf.setGift(ItemStack.EMPTY);
                this.dwarf.gaveGift(this.player);
            }
        }

        @Override
        public void stop() {
            this.dwarf.endAction(this.gesture);
            if (this.gesture == Action.GIFT) this.dwarf.setGift(ItemStack.EMPTY);
            this.gesture = Action.NONE;
            this.gift = ItemStack.EMPTY;
            this.player = null;
        }
    }

    /** O cuspe cai aos pés do jogador e não acerta ninguém (no original, uma entidade que atravessava tudo). */
    static void spit(Dwarf dwarf, Player player) {
        ServerLevel level = level(dwarf);
        Vec3 from = dwarf.getEyePosition().add(0.0, -0.15, 0.0), to = player.position().subtract(from);
        double flat = Math.max(0.1, Math.sqrt(to.x * to.x + to.z * to.z));
        Vec3 way = new Vec3(to.x / flat, 0.0, to.z / flat);
        double length = Math.max(0.6, flat - 0.45);
        for (int i = 0; i < 12; i++) {
            double t = i / 11.0;
            level.sendParticles(ParticleTypes.SPIT, from.x + way.x * (0.4 + (length - 0.4) * t), from.y + (to.y * t * t) + 0.25 * Math.sin(Math.PI * t), from.z + way.z * (0.4 + (length - 0.4) * t),
                    1, 0.02, 0.02, 0.02, 0.0);
        }
        dwarf.playSound(SoundEvents.LLAMA_SPIT, 0.8F, 1.0F);
    }

    /** Afasta-se de quem tem reputação -3 ou menos (o guarda só até -4: abaixo disso ele vigia). */
    static final class AvoidOutcast extends Goal {
        private final Dwarf dwarf;
        private final double distance, speed;
        private @Nullable Player player;
        private @Nullable Path path;
        private int wait;

        AvoidOutcast(Dwarf dwarf, double distance, double speed) {
            this.dwarf = dwarf;
            this.distance = distance;
            this.speed = speed;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.wait > 0) {
                this.wait--;
                return false;
            }
            if (this.dwarf.getTarget() != null || this.dwarf.isExchanging()) return false;
            double range = Math.max(2.5, this.distance - 2.0);
            this.player = nearestPlayer(this.dwarf, range, range, player -> DwarfReputation.of(player) <= -3.0
                    && (this.dwarf.job() != Kind.Dwarf.GUARD || DwarfReputation.of(player) > -4.0));
            if (this.player == null) return false;
            for (int i = 0; i < 4; i++) {
                Vec3 to = DefaultRandomPos.getPosAway(this.dwarf, 6, 3, this.player.position());
                if (to == null || this.player.distanceToSqr(to) < this.player.distanceToSqr(this.dwarf)) continue;
                this.path = this.dwarf.getNavigation().createPath(to.x, to.y, to.z, 0);
                if (this.path != null) return true;
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            double enough = Math.max(4.0, this.distance);
            return !this.dwarf.getNavigation().isDone() && this.dwarf.getTarget() == null && this.player != null && this.dwarf.distanceToSqr(this.player) < enough * enough;
        }

        @Override
        public void start() {
            this.dwarf.getNavigation().moveTo(this.path, this.speed);
        }

        @Override
        public void stop() {
            this.wait = this.adjustedTickDelay(20 + this.dwarf.getRandom().nextInt(21));
            this.player = null;
            this.dwarf.getNavigation().stop();
        }
    }

    /** O guarda acompanha a seis blocos o jogador entre -4 e -5, olhando de vez em quando. */
    static final class Watch extends Goal {
        private final Dwarf dwarf;
        private @Nullable Player player;
        private int wait, failures;

        Watch(Dwarf dwarf) {
            this.dwarf = dwarf;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private static boolean isDistrusted(Player player) {
            double reputation = DwarfReputation.of(player);
            return reputation > DwarfReputation.MIN && reputation <= -4.0;
        }

        @Override
        public boolean canUse() {
            if (this.wait > 0) {
                this.wait--;
                return false;
            }
            if (this.dwarf.getTarget() != null || this.dwarf.returning > 0 || this.dwarf.patrol.isActive()) return false;
            this.player = nearestPlayer(this.dwarf, 16.0, 8.0, Watch::isDistrusted);
            return this.player != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.player != null && this.player.isAlive() && isDistrusted(this.player) && this.dwarf.getTarget() == null && this.failures < 3
                    && this.dwarf.distanceToSqr(this.player) <= 22.0 * 22.0;
        }

        @Override
        public void start() {
            this.failures = 0;
        }

        @Override
        public void tick() {
            if (this.dwarf.tickCount % 60 < 12) this.dwarf.getLookControl().setLookAt(this.player, 30.0F, 30.0F);
            if ((this.dwarf.tickCount + this.dwarf.getId()) % 10 > 1) return;
            double angle = this.dwarf.getId() * 2.39996;
            Vec3 post = this.player.position().add(Math.cos(angle) * 6.0, 0.0, Math.sin(angle) * 6.0);
            if (this.dwarf.distanceToSqr(post) < 2.25) this.dwarf.getNavigation().stop();
            else if (!this.dwarf.getNavigation().moveTo(post.x, post.y, post.z, 0.85)) this.failures++;
        }

        @Override
        public void stop() {
            this.wait = this.failures >= 3 ? 50 : 0;
            this.player = null;
            this.dwarf.getNavigation().stop();
        }
    }

    /** O aldeão segue quem segura a gema que ele quer. */
    static final class FollowGem extends Goal {
        private final Dwarf dwarf;
        private @Nullable Player player;

        FollowGem(Dwarf dwarf) {
            this.dwarf = dwarf;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean holdsGem(Player player) {
            ItemStack request = this.dwarf.request();
            return !request.isEmpty() && DwarfReputation.of(player) > -3.0 && (player.getMainHandItem().is(request.getItem()) || player.getOffhandItem().is(request.getItem()));
        }

        @Override
        public boolean canUse() {
            if (this.dwarf.request().isEmpty() || !this.dwarf.isCalm()) return false;
            this.player = level(this.dwarf).getEntitiesOfClass(Player.class, this.dwarf.getBoundingBox().inflate(10.0), player -> !player.isSpectator() && this.holdsGem(player)
                    && this.dwarf.hasLineOfSight(player)).stream().min(Comparator.comparingDouble(this.dwarf::distanceToSqr)).orElse(null);
            return this.player != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.player != null && this.player.isAlive() && this.holdsGem(this.player) && this.dwarf.isCalm() && this.dwarf.distanceToSqr(this.player) <= 100.0;
        }

        @Override
        public void tick() {
            this.dwarf.getLookControl().setLookAt(this.player, 30.0F, 30.0F);
            if (this.dwarf.distanceToSqr(this.player) < 6.25) this.dwarf.getNavigation().stop();
            else this.dwarf.getNavigation().moveTo(this.player, 1.0);
        }

        @Override
        public void stop() {
            this.player = null;
            this.dwarf.getNavigation().stop();
        }
    }

    // ---------------------------------------------------------------- alarme e luta

    /** O alarme da vila: o mensageiro corre ao tambor e o bate; soado, os civis e o rei se escondem e o guarda sem alvo vai ao tambor. */
    static final class Alarm extends Goal {
        private final Dwarf dwarf;

        Alarm(Dwarf dwarf) {
            this.dwarf = dwarf;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            return DwarfColony.isAlarmed(this.dwarf) && this.dwarf.getTarget() == null;
        }

        @Override
        public void start() {
            this.dwarf.setInSittingPose(false);
            if (this.dwarf.isCivilian()) this.dwarf.setAggressive(true);
        }

        @Override
        public void tick() {
            DwarfColony.Alarm alarm = DwarfColony.alarm(this.dwarf);
            if (alarm == null) return;
            ServerLevel level = level(this.dwarf);
            double toDrum = alarm.drum.distToCenterSqr(this.dwarf.position());
            if (!alarm.raised) {
                if (alarm.age < 6) return;
                if (toDrum > 9.0) this.go(Vec3.atBottomCenterOf(alarm.drum), 1.5, 10);
                else {
                    this.dwarf.getNavigation().stop();
                    this.dwarf.getLookControl().setLookAt(Vec3.atCenterOf(alarm.drum));
                    if (alarm.age % 20 == 0) DwarfColony.strike(level, alarm);
                }
                return;
            }
            if (this.dwarf.job() == Kind.Dwarf.GUARD) {
                if (toDrum > 16.0) this.go(Vec3.atBottomCenterOf(alarm.drum), 1.4, 20);
                return;
            }
            Player threat = DwarfColony.threat(level, alarm);
            if (threat != null && this.dwarf.distanceToSqr(threat) < 64.0) {
                if (this.dwarf.tickCount % 10 == 0 || this.dwarf.getNavigation().isDone()) {
                    Vec3 away = DefaultRandomPos.getPosAway(this.dwarf, 16, 7, threat.position());
                    if (away != null) this.dwarf.getNavigation().moveTo(away.x, away.y, away.z, 1.4);
                }
                return;
            }
            DwarfPlaces.Place work = this.dwarf.workplace();
            Vec3 shelter = Vec3.atBottomCenterOf(work != null ? work.box().getCenter() : alarm.drum);
            if (this.dwarf.distanceToSqr(shelter) > 16.0) this.go(shelter, 1.4, 40);
        }

        private void go(Vec3 to, double speed, int every) {
            if (this.dwarf.tickCount % every == 0 || this.dwarf.getNavigation().isDone()) this.dwarf.getNavigation().moveTo(to.x, to.y, to.z, speed);
        }

        @Override
        public void stop() {
            if (this.dwarf.isCivilian()) this.dwarf.setAggressive(false);
            this.dwarf.getNavigation().stop();
        }
    }

    /** O guarda que foi longe demais volta ao tambor sem olhar para ninguém. */
    static final class GoHome extends Goal {
        private final Dwarf dwarf;

        GoHome(Dwarf dwarf) {
            this.dwarf = dwarf;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.dwarf.returning > 0 && this.dwarf.drum() != null;
        }

        @Override
        public void tick() {
            BlockPos drum = this.dwarf.drum();
            if (drum == null) return;
            if (drum.distToCenterSqr(this.dwarf.position()) <= 16.0) this.dwarf.returning = 0;
            else if (this.dwarf.getNavigation().isDone() || this.dwarf.tickCount % 20 == 0) this.dwarf.getNavigation().moveTo(drum.getX() + 0.5, drum.getY(), drum.getZ() + 0.5, 1.4);
        }

        @Override
        public void stop() {
            this.dwarf.getNavigation().stop();
        }
    }

    /**
     * A luta do guarda: corre a 1,4×, golpeia a cada segundo e, contra jogador, cerca com os outros guardas, recua para
     * trás deles quando está no fim e joga pedras em quem subiu onde ele não chega.
     */
    static final class GuardCombat extends Goal {
        private final Dwarf dwarf;
        private int cooldown, repath, rocks, retreat, retreatLock, far;
        private boolean unreachable;

        GuardCombat(Dwarf dwarf) {
            this.dwarf = dwarf;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.dwarf.getTarget();
            return target != null && target.isAlive() && this.dwarf.returning <= 0;
        }

        @Override
        public void start() {
            this.cooldown = this.dwarf.getRandom().nextInt(7);
            this.repath = 0;
            this.rocks = 20 + this.dwarf.getId() % 30;
            this.retreat = this.retreatLock = this.far = 0;
            this.unreachable = false;
        }

        @Override
        public void tick() {
            LivingEntity target = this.dwarf.getTarget();
            if (target == null) return;
            this.dwarf.getLookControl().setLookAt(target, 30.0F, 30.0F);
            this.cooldown--;
            this.rocks--;
            this.retreatLock--;
            this.far = DwarfColony.isBeyondLeash(this.dwarf, target) ? this.far + 1 : 0;
            if (this.far > 40) {
                this.dwarf.returning = 400;
                this.dwarf.setTarget(null);
                return;
            }
            boolean player = target instanceof Player;
            List<Dwarf> allies = player ? this.allies(target) : List.of(this.dwarf);
            if (player && this.retreat <= 0 && this.retreatLock <= 0 && this.isSpent(this.dwarf) && allies.stream().anyMatch(ally -> !this.isSpent(ally))) {
                this.retreat = 80 + this.dwarf.getRandom().nextInt(41);
                this.retreatLock = this.retreat + 180;
            }
            if (this.retreat > 0) {
                this.retreat--;
                if (this.retreat % 10 == 0) this.fallBack(target, allies);
                return;
            }
            boolean seen = this.dwarf.getSensing().hasLineOfSight(target);
            if (this.repath-- <= 0) {
                this.repath = 4 + this.dwarf.getRandom().nextInt(7);
                Vec3 to = this.slot(target, allies);
                Path path = this.dwarf.getNavigation().createPath(to.x, to.y, to.z, 0);
                if (path == null || !path.canReach()) path = this.dwarf.getNavigation().createPath(target, 0);
                this.unreachable = path == null || !path.canReach();
                if (path == null || !this.dwarf.getNavigation().moveTo(path, 1.4)) this.repath += 10;
            }
            if (this.cooldown <= 0 && seen && this.dwarf.isWithinMeleeAttackRange(target)) {
                this.cooldown = 20 + this.dwarf.getRandom().nextInt(5);
                this.dwarf.doHurtTarget(level(this.dwarf), target);
            } else if (player && this.unreachable && seen && this.rocks <= 0 && target.getY() > this.dwarf.getY() + 1.0 && this.dwarf.distanceToSqr(target) <= 256.0 && !this.holdsBow(target)) {
                this.rocks = 50 + this.dwarf.getRandom().nextInt(31);
                throwRock(this.dwarf, target);
            }
        }

        private List<Dwarf> allies(LivingEntity target) {
            return level(this.dwarf).getEntitiesOfClass(Dwarf.class, this.dwarf.getBoundingBox().inflate(24.0), ally -> ally.isAlive() && ally.job() == Kind.Dwarf.GUARD && ally.getTarget() == target)
                    .stream().sorted(Comparator.comparingInt(Dwarf::getId)).toList();
        }

        private boolean isSpent(Dwarf guard) {
            return guard.getHealth() <= guard.getMaxHealth() * 0.25F;
        }

        private boolean holdsBow(LivingEntity target) {
            return target.isHolding(stack -> stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem);
        }

        /** Cada guarda tem o seu lado do alvo, a 1,5 bloco; sozinho, vai direto. */
        private Vec3 slot(LivingEntity target, List<Dwarf> allies) {
            if (allies.size() < 2) return target.position();
            Vec3 first = allies.getFirst().position().subtract(target.position());
            double angle = Math.atan2(first.z, first.x) + Math.PI * 2.0 * allies.indexOf(this.dwarf) / allies.size();
            return target.position().add(Math.cos(angle) * 1.5, 0.0, Math.sin(angle) * 1.5);
        }

        private void fallBack(LivingEntity target, List<Dwarf> allies) {
            Vec3 center = Vec3.ZERO;
            int count = 0;
            for (Dwarf ally : allies) {
                if (ally == this.dwarf) continue;
                center = center.add(ally.position());
                count++;
            }
            if (count == 0) return;
            center = center.scale(1.0 / count);
            Vec3 behind = center.add(center.subtract(target.position()).multiply(1.0, 0.0, 1.0).normalize().scale(3.0));
            this.dwarf.getNavigation().moveTo(behind.x, behind.y, behind.z, 1.4);
        }

        @Override
        public void stop() {
            this.dwarf.getNavigation().stop();
        }
    }

    /** A pedra do guarda: um de dano e um empurrão, com o arremesso do braço. */
    static void throwRock(Dwarf dwarf, LivingEntity target) {
        ServerLevel level = level(dwarf);
        BeastBall rock = new BeastBall(level, dwarf, BeastBall.Type.ROCK);
        double dx = target.getX() - dwarf.getX(), dz = target.getZ() - dwarf.getZ(), dy = target.getEyeY() - 0.3 - rock.getY();
        double flat = Math.sqrt(dx * dx + dz * dz), speed = 1.0, time = Math.max(1.0, flat / speed);
        // a subida que compensa a queda até lá (0,05 por tick ao quadrado)
        rock.shoot(dx, dy + 0.025 * time * time, dz, (float) Math.max(speed, dy / 8.0 + 0.8), 3.0F);
        level.addFreshEntity(rock);
        dwarf.perform(Action.THROW, 10);
        dwarf.playSound(SoundEvents.SNOWBALL_THROW, 0.8F, 0.6F);
    }

    /** A pancada do rei: no 14º tick, o chão estoura em volta, 12 de dano e um empurrão em quem estiver a 3,5 blocos. */
    static final class Smash extends Goal {
        static final int TICKS = 20, IMPACT = 14;
        static final double REACH_SQR = 12.25;
        private final Dwarf king;
        private int age;

        Smash(Dwarf king) {
            this.king = king;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.king.getTarget();
            return target != null && target.isAlive() && this.king.smashCooldown <= 0 && this.king.distanceToSqr(target) <= REACH_SQR && this.king.hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse() {
            return this.age < TICKS;
        }

        @Override
        public void start() {
            this.age = 0;
            this.king.smashCooldown = 100 + this.king.getRandom().nextInt(81);
            this.king.getNavigation().stop();
            this.king.perform(Action.SMASH, TICKS);
        }

        @Override
        public void tick() {
            this.age++;
            LivingEntity target = this.king.getTarget();
            if (target != null) this.king.getLookControl().setLookAt(target, 60.0F, 60.0F);
            this.king.setDeltaMovement(this.king.getDeltaMovement().multiply(0.0, 1.0, 0.0));
            if (this.age == IMPACT) {
                burst(this.king, false);
                strike(this.king, entity -> entity == target || Dwarf.isFoe(entity) && !(entity instanceof SkeletonDwarf));
            }
        }

        /** Os anéis de poeira (ou de alma, no rei esqueleto fortalecido) e o estouro. */
        static void burst(Creature king, boolean soul) {
            ServerLevel level = level(king);
            level.playSound(null, king.getX(), king.getY(), king.getZ(), SoundEvents.GENERIC_EXPLODE.value(), king.getSoundSource(), 0.8F, 0.65F);
            ring(king, soul ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.CLOUD, 48, 3.5, 0.12);
            ring(king, soul ? ParticleTypes.SCULK_SOUL : ParticleTypes.CRIT, 32, 2.275, 0.2);
            level.sendParticles(ParticleTypes.POOF, king.getX(), king.getY() + 0.15, king.getZ(), 18, 0.6, 0.12, 0.6, 0.08);
        }

        static void ring(Creature king, net.minecraft.core.particles.SimpleParticleType particle, int count, double radius, double height) {
            for (int i = 0; i < count; i++) {
                double angle = Math.PI * 2.0 * i / count;
                level(king).sendParticles(particle, king.getX() + Math.cos(angle) * radius, king.getY() + height, king.getZ() + Math.sin(angle) * radius, 1, 0.0, 0.0, 0.0, 0.02);
            }
        }

        static void strike(Creature king, Predicate<LivingEntity> victims) {
            for (LivingEntity victim : level(king).getEntitiesOfClass(LivingEntity.class, king.getBoundingBox().inflate(3.5),
                    entity -> entity != king && entity.isAlive() && king.distanceToSqr(entity) <= REACH_SQR && victims.test(entity))) {
                if (victim.hurtServer(level(king), king.damageSources().mobAttack(king), 12.0F)) {
                    victim.knockback(1.8, king.getX() - victim.getX(), king.getZ() - victim.getZ(), king.damageSources().mobAttack(king), 12.0F);
                }
            }
        }

        @Override
        public void stop() {
            this.king.endAction(Action.SMASH);
        }
    }
}
