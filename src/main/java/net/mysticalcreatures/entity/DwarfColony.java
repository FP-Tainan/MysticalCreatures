package net.mysticalcreatures.entity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.ColonyDrumBlock;
import net.mysticalcreatures.block.ModBlocks;
import org.jspecify.annotations.Nullable;

/**
 * A colônia em volta do tambor (Dwarfs Tyranny, fatia 14): quem mora a até 64 blocos dele não se afasta mais que isso, e um
 * jogador odiado faz soar o alarme. Quem o vê primeiro corre até o tambor e o bate três vezes; aí os guardas caçam o
 * inimigo e os outros se escondem, até ele morrer, ser perdoado ou ficar longe por cinco segundos.
 */
public final class DwarfColony {
    public static final int RADIUS = 64;
    private static final int CHASE = 96, DEADLINE = 400;

    /** O alarme de um tambor: antes da terceira batida só o mensageiro sabe. */
    static final class Alarm {
        final BlockPos drum;
        final UUID threat;
        final UUID messenger;
        boolean raised;
        int age, strikes, lost;

        Alarm(BlockPos drum, UUID threat, UUID messenger) {
            this.drum = drum;
            this.threat = threat;
            this.messenger = messenger;
        }
    }

    private static ResourceKey<PoiType> DRUM;
    private static final Map<ServerLevel, Map<BlockPos, Alarm>> ALARMS = new WeakHashMap<>();
    /** Até quando (no tempo do mundo) cada tambor fica sem novo alarme. */
    private static final Map<ServerLevel, Map<BlockPos, Long>> QUIET = new WeakHashMap<>();

    private DwarfColony() {}

    static void register() {
        DRUM = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, MysticalCreatures.id("colony_drum"));
        PoiTypes.register(DRUM, java.util.Set.copyOf(ModBlocks.COLONY_DRUM.getStateDefinition().getPossibleStates()), 0, 1);
        ServerTickEvents.END_LEVEL_TICK.register(DwarfColony::tick);
    }

    /** O tambor mais perto, a até 64 blocos. */
    public static @Nullable BlockPos nearestDrum(ServerLevel level, BlockPos pos) {
        return level.getPoiManager().findClosest((Holder<PoiType> type) -> type.is(DRUM), pos, RADIUS, PoiManager.Occupancy.ANY).orElse(null);
    }

    /** O jogador bateu no tambor: todos os anões da colônia vão até ele, por até 30 segundos. */
    public static void gather(ServerLevel level, BlockPos drum) {
        for (Dwarf dwarf : level.getEntitiesOfClass(Dwarf.class, new AABB(drum).inflate(RADIUS), LivingEntity::isAlive)) dwarf.callTo(drum);
    }

    // ---------------------------------------------------------------- o alarme

    static @Nullable Alarm alarm(Dwarf dwarf) {
        BlockPos drum = dwarf.drum();
        if (drum == null || !(dwarf.level() instanceof ServerLevel level)) return null;
        Map<BlockPos, Alarm> alarms = ALARMS.get(level);
        return alarms == null ? null : alarms.get(drum);
    }

    /** O alarme vale para este anão: já soou, ou é ele quem vai soá-lo. */
    static boolean isAlarmed(Dwarf dwarf) {
        Alarm alarm = alarm(dwarf);
        return alarm != null && (alarm.raised || alarm.messenger.equals(dwarf.getUUID()));
    }

    /** O alarme já soou neste tambor. */
    public static boolean isRaised(ServerLevel level, BlockPos drum) {
        Map<BlockPos, Alarm> alarms = ALARMS.get(level);
        Alarm alarm = alarms == null ? null : alarms.get(drum);
        return alarm != null && alarm.raised;
    }

    static @Nullable Player threat(ServerLevel level, Alarm alarm) {
        return level.getPlayerByUUID(alarm.threat) instanceof Player player && DwarfReputation.isHostile(player) ? player : null;
    }

    /** O civil olha em volta: jogador odiado à vista e colônia calma fazem dele o mensageiro. */
    static void watch(ServerLevel level, Dwarf dwarf) {
        BlockPos drum = dwarf.drum();
        if (drum == null || alarm(dwarf) != null || level.getGameTime() < QUIET.getOrDefault(level, Map.of()).getOrDefault(drum, 0L)) return;
        for (Player player : level.getEntitiesOfClass(Player.class, dwarf.getBoundingBox().inflate(16.0), DwarfReputation::isHostile)) {
            if (!dwarf.hasLineOfSight(player)) continue;
            ALARMS.computeIfAbsent(level, l -> new HashMap<>()).put(drum, new Alarm(drum, player.getUUID(), dwarf.getUUID()));
            return;
        }
    }

    /** O mensageiro bate no tambor; na terceira batida o alarme soa. */
    static void strike(ServerLevel level, Alarm alarm) {
        ColonyDrumBlock.strike(level, alarm.drum);
        if (++alarm.strikes >= 3) alarm.raised = true;
    }

    private static void tick(ServerLevel level) {
        Map<BlockPos, Alarm> alarms = ALARMS.get(level);
        if (alarms == null || alarms.isEmpty()) return;
        for (Iterator<Alarm> iterator = alarms.values().iterator(); iterator.hasNext(); ) {
            Alarm alarm = iterator.next();
            alarm.age++;
            Player threat = threat(level, alarm);
            boolean over = threat == null || !level.getBlockState(alarm.drum).is(ModBlocks.COLONY_DRUM);
            if (!over && !alarm.raised) {
                // o mensageiro morto, ferido ou lento demais não dá o alarme
                over = alarm.age > DEADLINE || !(level.getEntity(alarm.messenger) instanceof Dwarf messenger) || !messenger.isAlive() || messenger.isOnFire();
            } else if (!over) {
                boolean far = threat.distanceToSqr(alarm.drum.getX() + 0.5, alarm.drum.getY() + 0.5, alarm.drum.getZ() + 0.5) > CHASE * CHASE;
                alarm.lost = far ? alarm.lost + 1 : 0;
                over = alarm.lost > 100;
                if (!over && !far && alarm.age % 10 == 0) callGuards(level, alarm, threat);
            }
            if (over) {
                iterator.remove();
                QUIET.computeIfAbsent(level, l -> new HashMap<>()).put(alarm.drum, level.getGameTime() + (alarm.raised ? 600 : 100));
            }
        }
    }

    private static void callGuards(ServerLevel level, Alarm alarm, Player threat) {
        for (Dwarf guard : level.getEntitiesOfClass(Dwarf.class, new AABB(alarm.drum).inflate(RADIUS), dwarf -> dwarf.kind().dwarf == Kind.Dwarf.GUARD)) {
            if (guard.isAlive() && guard.getTarget() == null && guard.canAttack(threat)) guard.setTarget(threat);
        }
    }

    /** Longe demais do tambor para continuar a caçada. */
    static boolean isBeyondLeash(Dwarf guard, LivingEntity target) {
        BlockPos drum = guard.drum();
        if (drum == null) return false;
        double x = drum.getX() + 0.5, y = drum.getY() + 0.5, z = drum.getZ() + 0.5;
        return target.distanceToSqr(x, y, z) > CHASE * CHASE || guard.distanceToSqr(x, y, z) > 100.0 * 100.0;
    }
}
