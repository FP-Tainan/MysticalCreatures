package net.mysticalcreatures.entity;

import com.mojang.serialization.Codec;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * As patrulhas de anões (Dwarfs Tyranny, fatia 14): de três a seis dias de jogo entre uma e outra, um rei com quatro
 * guardas chega andando perto de um jogador na superfície, acampa por dez minutos (é a hora de pegar missão sem achar uma
 * vila) e vai embora. Os guardas seguem o rei e defendem quem ele defende.
 */
public final class DwarfPatrols {
    /** Ticks até a próxima tentativa, guardados no mundo. */
    private static AttachmentType<Integer> NEXT;
    private static final int GUARDS = 4;

    private DwarfPatrols() {}

    static void register() {
        NEXT = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).buildAndRegister(MysticalCreatures.id("next_dwarf_patrol"));
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if (level.dimension() != Level.OVERWORLD || level.getGameTime() % 20L != 0L) return;
            int left = level.getAttachedOrElse(NEXT, 72000 + level.getRandom().nextInt(72001)) - 20;
            level.setAttached(NEXT, left > 0 ? left : attempt(level));
        });
    }

    /** Tenta trazer a patrulha; devolve quanto esperar até a próxima tentativa. */
    private static int attempt(ServerLevel level) {
        RandomSource random = level.getRandom();
        List<ServerPlayer> players = level.players().stream().filter(player -> player.isAlive() && !player.isSpectator() && level.canSeeSky(player.blockPosition().above())
                && Math.abs(player.getBlockY() - level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, player.getBlockX(), player.getBlockZ())) <= 7).toList();
        if (players.isEmpty() || !level.getGameRules().get(GameRules.SPAWN_MOBS)) return 1200;
        if (random.nextFloat() >= 0.35F) return 24000;
        return spawn(level, players.get(random.nextInt(players.size()))) == null ? 6000 : 72000 + random.nextInt(72001);
    }

    /** Traz um rei e quatro guardas de 48 a 72 blocos do jogador, de preferência pelas costas; null = sem lugar. */
    public static @Nullable Dwarf spawn(ServerLevel level, Player player) {
        BlockPos arrival = null;
        for (int i = 0; i < 32 && arrival == null; i++) arrival = around(level, player, 48, 72, i < 20 ? 150.0F : 360.0F);
        BlockPos rally = null;
        for (int i = 0; i < 32 && rally == null; i++) rally = around(level, player, 18, 30, 360.0F);
        if (arrival == null || rally == null || level.hasNearbyAlivePlayer(arrival.getX(), arrival.getY(), arrival.getZ(), 32.0)) return null;
        return spawnAt(level, arrival, rally);
    }

    /** A patrulha neste lugar, a caminho do ponto de encontro. */
    public static @Nullable Dwarf spawnAt(ServerLevel level, BlockPos arrival, BlockPos rally) {
        if (!(Kind.byId("dwarf_king").type().spawn(level, arrival, EntitySpawnReason.EVENT) instanceof Dwarf king)) return null;
        king.patrol.phase = State.ARRIVING;
        king.patrol.left = 3600;
        king.patrol.goal = rally;
        king.patrol.end = level.getGameTime() + 36000L;
        for (int i = 0; i < GUARDS; i++) {
            BlockPos pos = arrival;
            for (int attempt = 0; attempt < 12; attempt++) {
                int x = arrival.getX() + level.getRandom().nextIntBetweenInclusive(-4, 4), z = arrival.getZ() + level.getRandom().nextIntBetweenInclusive(-4, 4);
                BlockPos at = ground(level, x, arrival.getY(), z);
                if (at == null) continue;
                pos = at;
                break;
            }
            if (Kind.byId("dwarf_guard").type().spawn(level, pos, EntitySpawnReason.EVENT) instanceof Dwarf guard) guard.patrol.leader = king.getUUID();
        }
        return king;
    }

    private static @Nullable BlockPos around(ServerLevel level, Player player, int min, int max, float arc) {
        RandomSource random = level.getRandom();
        double angle = Math.toRadians(player.getYRot() - 90.0F + (random.nextFloat() - 0.5F) * arc), distance = min + random.nextInt(max - min + 1);
        int x = (int) Math.floor(player.getX() + Math.cos(angle) * distance), z = (int) Math.floor(player.getZ() + Math.sin(angle) * distance);
        if (!level.hasChunk(x >> 4, z >> 4)) return null;
        BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        return DwarfPlaces.isFree(level, pos) && level.getWorldBorder().isWithinBounds(pos) ? pos : null;
    }

    private static @Nullable BlockPos ground(ServerLevel level, int x, int y, int z) {
        for (int dy : new int[] {0, 1, -1, 2, -2, 3, -3}) {
            BlockPos pos = new BlockPos(x, y + dy, z);
            if (DwarfPlaces.isFree(level, pos)) return pos;
        }
        return null;
    }

    /** O papel de cada um na patrulha: o rei guarda a fase e o caminho; o guarda, quem ele segue. */
    static final class State {
        static final int ARRIVING = 1, HALT = 2, LEAVING = 3;
        int phase, left, orphan;
        @Nullable BlockPos goal;
        @Nullable UUID leader;
        long end;

        boolean isActive() {
            return this.phase != 0 || this.leader != null;
        }

        @Nullable Dwarf leader(ServerLevel level) {
            return this.leader != null && level.getEntity(this.leader) instanceof Dwarf king && king.isAlive() ? king : null;
        }

        private static List<Dwarf> guards(Dwarf king, ServerLevel level) {
            return level.getEntitiesOfClass(Dwarf.class, king.getBoundingBox().inflate(64.0), dwarf -> dwarf.isAlive() && king.getUUID().equals(dwarf.patrol.leader));
        }

        void tick(Dwarf dwarf, ServerLevel level) {
            if (this.leader != null) this.tickGuard(dwarf, level);
            else if (this.phase != 0) this.tickKing(dwarf, level);
        }

        private void tickGuard(Dwarf guard, ServerLevel level) {
            Dwarf king = this.leader(level);
            this.orphan = king == null ? this.orphan + 1 : 0;
            // sem rei, o guarda some assim que ninguém estiver olhando
            if (this.orphan > 100 && !level.hasNearbyAlivePlayer(guard.getX(), guard.getY(), guard.getZ(), 48.0)) guard.discard();
            if (king != null && guard.getTarget() != null && guard.distanceToSqr(king) > 18.0 * 18.0) guard.setTarget(null);
        }

        private void tickKing(Dwarf king, ServerLevel level) {
            this.left--;
            if (this.phase != LEAVING && king.tickCount > 100 && king.tickCount % 100 == 0 && guards(king, level).isEmpty()) this.leave(king);
            switch (this.phase) {
                case ARRIVING -> {
                    if (this.goal != null && this.left > 0 && king.distanceToSqr(Vec3.atBottomCenterOf(this.goal)) > 9.0) break;
                    this.phase = HALT;
                    this.left = 12000 + king.getRandom().nextInt(2401);
                    king.setHomeTo(king.blockPosition(), 10);
                }
                case HALT -> {
                    if (this.left <= 0) this.leave(king);
                }
                default -> {
                    boolean gone = this.left < 3400 && !level.hasNearbyAlivePlayer(king.getX(), king.getY(), king.getZ(), 48.0);
                    if (gone || this.left <= 0 && !level.hasNearbyAlivePlayer(king.getX(), king.getY(), king.getZ(), 32.0)) this.vanish(king, level);
                }
            }
            if (level.getGameTime() > this.end && !level.hasNearbyAlivePlayer(king.getX(), king.getY(), king.getZ(), 32.0)) this.vanish(king, level);
        }

        private void leave(Dwarf king) {
            this.phase = LEAVING;
            this.left = 3600;
            king.clearHome();
        }

        private void vanish(Dwarf king, ServerLevel level) {
            guards(king, level).forEach(Dwarf::discard);
            king.discard();
        }

        /** Quem fere o rei da patrulha tem os guardas dele pela frente. */
        void defend(Dwarf king, ServerLevel level, LivingEntity attacker) {
            if (this.phase == 0) return;
            for (Dwarf guard : guards(king, level)) {
                if (guard.getTarget() == null && guard.distanceToSqr(king) <= 32.0 * 32.0 && guard.canAttack(attacker)) guard.setTarget(attacker);
            }
        }

        void save(ValueOutput output) {
            if (this.leader != null) output.store("PatrolLeader", UUIDUtil.CODEC, this.leader);
            if (this.phase == 0) return;
            output.putInt("PatrolPhase", this.phase);
            output.putInt("PatrolLeft", this.left);
            output.putLong("PatrolEnd", this.end);
            if (this.goal != null) output.store("PatrolGoal", BlockPos.CODEC, this.goal);
        }

        void load(ValueInput input) {
            this.leader = input.read("PatrolLeader", UUIDUtil.CODEC).orElse(null);
            this.phase = input.getIntOr("PatrolPhase", 0);
            this.left = input.getIntOr("PatrolLeft", 0);
            this.end = input.getLongOr("PatrolEnd", 0L);
            this.goal = input.read("PatrolGoal", BlockPos.CODEC).orElse(null);
        }
    }

    /** O rei andando: até o ponto de encontro e, no fim, para longe de todo jogador. */
    static final class March extends Goal {
        private final Dwarf king;

        March(Dwarf king) {
            this.king = king;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return (this.king.patrol.phase == State.ARRIVING && this.king.patrol.goal != null || this.king.patrol.phase == State.LEAVING) && this.king.getTarget() == null && this.king.customer == null;
        }

        @Override
        public void tick() {
            if (!this.king.getNavigation().isDone() && this.king.tickCount % 60 > 1) return;
            if (this.king.patrol.phase == State.ARRIVING) {
                BlockPos goal = this.king.patrol.goal;
                if (goal == null || this.king.getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 1.0)) return;
                Vec3 step = DefaultRandomPos.getPosTowards(this.king, 16, 7, Vec3.atBottomCenterOf(goal), Math.PI / 2.0);
                if (step != null) this.king.getNavigation().moveTo(step.x, step.y, step.z, 1.0);
                return;
            }
            Player player = this.king.level().getNearestPlayer(this.king, 96.0);
            Vec3 away = player == null ? DefaultRandomPos.getPos(this.king, 16, 7) : DefaultRandomPos.getPosAway(this.king, 16, 7, player.position());
            if (away != null) this.king.getNavigation().moveTo(away.x, away.y, away.z, 1.05);
        }

        @Override
        public void stop() {
            this.king.getNavigation().stop();
        }
    }

    /** O guarda da patrulha atrás do rei. */
    static final class FollowLeader extends Goal {
        private final Dwarf guard;
        private @Nullable Dwarf king;

        FollowLeader(Dwarf guard) {
            this.guard = guard;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (this.guard.patrol.leader == null || this.guard.getTarget() != null || !(this.guard.level() instanceof ServerLevel level)) return false;
            this.king = this.guard.patrol.leader(level);
            return this.king != null && this.guard.distanceToSqr(this.king) > (this.king.patrol.phase == State.HALT ? 64.0 : 25.0);
        }

        @Override
        public boolean canContinueToUse() {
            return this.king != null && this.king.isAlive() && this.guard.getTarget() == null && this.guard.distanceToSqr(this.king) > 9.0;
        }

        @Override
        public void tick() {
            this.guard.getLookControl().setLookAt(this.king, 30.0F, 30.0F);
            if (this.guard.tickCount % 10 > 1 && !this.guard.getNavigation().isDone()) return;
            this.guard.getNavigation().moveTo(this.king, this.guard.distanceToSqr(this.king) > 14.0 * 14.0 ? 1.45 : 1.2);
        }

        @Override
        public void stop() {
            this.king = null;
            this.guard.getNavigation().stop();
        }
    }
}
