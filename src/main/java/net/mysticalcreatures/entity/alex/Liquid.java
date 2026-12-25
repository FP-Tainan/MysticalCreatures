package net.mysticalcreatures.entity.alex;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** O que quem nada na lava precisa saber dela: onde há, até onde vai e por onde passar. Na água elas também nadam. */
public final class Liquid {
    private Liquid() {}

    public static boolean at(LevelReader level, BlockPos pos) {
        return !level.getFluidState(pos).isEmpty();
    }

    public static boolean lava(LevelReader level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.LAVA);
    }

    /** A que altura fica a tona acima deste ponto; fora do líquido, a do próprio ponto. */
    public static double surface(Level level, Vec3 from) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(from).mutable();
        if (!at(level, pos)) return from.y;
        while (pos.getY() < level.getMaxY() && at(level, pos)) pos.move(0, 1, 0);
        return pos.getY() - 0.1;
    }

    /** Um ponto dentro dele, em volta, aonde ela chega em linha reta; nada = não achou. */
    public static @Nullable Vec3 course(Mob self, double reach, double depth) {
        RandomSource random = self.getRandom();
        Vec3 from = self.position().add(0.0, self.getBbHeight() * 0.5, 0.0);
        for (int i = 0; i < 10; i++) {
            Vec3 to = from.add((random.nextDouble() * 2.0 - 1.0) * reach, (random.nextDouble() * 2.0 - 1.0) * depth, (random.nextDouble() * 2.0 - 1.0) * reach);
            if (self.level().hasChunkAt(BlockPos.containing(to)) && at(self.level(), BlockPos.containing(to)) && open(self, from, to)) return to;
        }
        return null;
    }

    public static boolean open(Mob self, Vec3 from, Vec3 to) {
        return self.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, self)).getType() == HitResult.Type.MISS;
    }

    /** A lava mais perto, até tantos blocos; nada = não há. */
    public static @Nullable BlockPos nearest(Mob self, int reach) {
        return closest(self, reach, 4, pos -> lava(self.level(), pos));
    }

    /** O bloco mais perto que serve, até tantos para os lados e tantos para cima e para baixo. */
    public static @Nullable BlockPos closest(Mob self, int wide, int high, Predicate<BlockPos> fits) {
        for (BlockPos pos : BlockPos.withinBoxByManhattanDistance(self.blockPosition(), wide, high, wide)) if (fits.test(pos)) return pos.immutable();
        return null;
    }
}
