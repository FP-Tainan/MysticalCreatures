package net.mysticalcreatures.entity;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.world.DwarfVillageStructure;
import org.jspecify.annotations.Nullable;

/** As construções das vilas de anões vistas por quem mora nelas: a oficina de cada ofício, as casas e o trono do rei. */
final class DwarfPlaces {
    /** Uma construção da vila: o nome do molde, a caixa dela e como foi girada. */
    record Place(String name, BoundingBox box, BlockPos origin, Rotation rotation) {
        BlockPos at(int x, int y, int z) {
            return this.origin.offset(StructureTemplate.transform(new BlockPos(x, y, z), Mirror.NONE, this.rotation, BlockPos.ZERO));
        }
    }

    static final int RANGE = 48;

    private DwarfPlaces() {}

    /** Onde o ofício trabalha; quem não tem oficina (aldeão e guarda) recebe null. */
    static @Nullable String workplace(Kind.Dwarf dwarf, boolean skeleton) {
        String name = switch (dwarf) {
            case KING -> "village_chief_house_1";
            case JEWELER -> "dwarf_jewelry_1";
            case BLACKSMITH -> "village_blacksmith_1";
            case INNKEEPER -> "dwarf_inn_1";
            default -> null;
        };
        return name != null && skeleton ? "abandoned_" + name : name;
    }

    /** Onde o anão vivo descansa: o guarda na casa da guarda, o aldeão e o ferreiro nas casas, os outros no trabalho. */
    static Predicate<String> restPlace(Kind.Dwarf dwarf) {
        if (dwarf == Kind.Dwarf.GUARD) return "village_guard_house_1"::equals;
        if (dwarf == Kind.Dwarf.VILLAGER || dwarf == Kind.Dwarf.BLACKSMITH) return name -> name.startsWith("dwarf_house_");
        return String.valueOf(workplace(dwarf, false))::equals;
    }

    /** A construção mais perto, a até 48 blocos, só em pedaços do mundo já carregados. */
    static @Nullable Place nearest(ServerLevel level, BlockPos pos, Predicate<String> name) {
        Set<StructureStart> starts = new HashSet<>();
        int cx = SectionPos.blockToSectionCoord(pos.getX()), cz = SectionPos.blockToSectionCoord(pos.getZ()), chunks = RANGE / 16;
        for (int x = cx - chunks; x <= cx + chunks; x++) {
            for (int z = cz - chunks; z <= cz + chunks; z++) {
                if (level.hasChunk(x, z)) starts.addAll(level.structureManager().startsForStructure(x, z, structure -> structure instanceof DwarfVillageStructure));
            }
        }
        Place best = null;
        double bestDistance = RANGE * RANGE;
        for (StructureStart start : starts) {
            for (StructurePiece piece : start.getPieces()) {
                if (!(piece instanceof PoolElementStructurePiece pool) || !(pool.getElement() instanceof SinglePoolElement element)) continue;
                String path = element.getTemplateLocation().getPath();
                String template = path.substring(path.lastIndexOf('/') + 1);
                double distance = pool.getBoundingBox().getCenter().distSqr(pos);
                if (distance > bestDistance || !name.test(template)) continue;
                best = new Place(template, pool.getBoundingBox(), pool.getPosition(), pool.getRotation());
                bestDistance = distance;
            }
        }
        return best;
    }

    /** Um lugar de pé sorteado dentro da construção: chão firme, dois blocos livres e, se pedido, sem céu. */
    static @Nullable Vec3 spotInside(ServerLevel level, BoundingBox box, RandomSource random, int tries, boolean nearCenter) {
        Vec3 best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int i = 0; i < tries; i++) {
            int x = box.minX() + random.nextInt(box.getXSpan()), z = box.minZ() + random.nextInt(box.getZSpan());
            for (int y = box.minY() + 1; y < box.maxY(); y++) {
                BlockPos at = new BlockPos(x, y, z);
                if (!isFree(level, at)) continue;
                Vec3 spot = Vec3.atBottomCenterOf(at);
                if (!nearCenter) return spot;
                double distance = at.distSqr(box.getCenter());
                if (distance < bestDistance) {
                    best = spot;
                    bestDistance = distance;
                }
                break;
            }
        }
        return best;
    }

    /** Dá para ficar de pé aqui: chão firme que não queima, sem líquido, com espaço para o corpo. */
    static boolean isFree(ServerLevel level, BlockPos pos) {
        BlockState floor = level.getBlockState(pos.below());
        return floor.isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP) && !floor.is(Blocks.MAGMA_BLOCK) && level.getFluidState(pos).isEmpty()
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
    }

    /** Lugar coberto sorteado em volta, para o ferido sem casa; null = não achou. */
    static @Nullable Vec3 roofedNear(ServerLevel level, BlockPos center, RandomSource random) {
        for (int i = 0; i < 24; i++) {
            BlockPos pos = center.offset(random.nextIntBetweenInclusive(-16, 16), random.nextIntBetweenInclusive(-7, 7), random.nextIntBetweenInclusive(-16, 16));
            if (!level.canSeeSky(pos) && isFree(level, pos)) return Vec3.atBottomCenterOf(pos);
        }
        return null;
    }
}
