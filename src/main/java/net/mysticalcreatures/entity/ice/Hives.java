package net.mysticalcreatures.entity.ice;

import com.mojang.serialization.Codec;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/** As colônias de um mundo, guardadas com ele. */
public final class Hives extends SavedData {
    private static final Codec<Hives> CODEC = Hive.CODEC.listOf().xmap(Hives::new, hives -> List.copyOf(hives.all.values()));
    private static final SavedDataType<Hives> TYPE = new SavedDataType<>(MysticalCreatures.id("hives"), () -> new Hives(List.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    private final Map<UUID, Hive> all = new LinkedHashMap<>();

    private Hives(List<Hive> hives) {
        for (Hive hive : hives) this.add(hive);
    }

    public static Hives of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    private Hive add(Hive hive) {
        hive.owner = this;
        this.all.put(hive.id(), hive);
        return hive;
    }

    public @Nullable Hive get(UUID id) {
        return this.all.get(id);
    }

    /** A colônia dessa planta, que passa a existir se ainda não existia. */
    public Hive found(Nest nest) {
        Hive known = this.all.get(nest.id());
        if (known != null) return known;
        this.setDirty();
        return this.add(new Hive(nest));
    }

    public @Nullable Hive nearest(BlockPos pos, double range) {
        Hive best = null;
        double near = range * range;
        for (Hive hive : this.all.values()) {
            double away = hive.nest().center().distSqr(pos);
            if (away > near) continue;
            near = away;
            best = hive;
        }
        return best;
    }

    /** A rainha morreu sem deixar outra, ou abandonou a casa: a colônia acaba. */
    public void end(UUID id) {
        Hive gone = this.all.remove(id);
        if (gone == null) return;
        gone.owner = null;
        this.setDirty();
    }
}
