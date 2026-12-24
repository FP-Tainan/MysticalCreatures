package net.mysticalcreatures.entity.ice;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** Uma colônia de myrmex: a planta dela, quem vive nela, quem a atacou e o que ela pensa de cada jogador. */
public final class Hive {
    /** Abaixo disto ela ataca, a partir disto comercia, e a partir disto obedece ao cajado. */
    public static final int FOE = 25, TRADE = 50, KEEPER = 75, FULL = 100;
    /** Cada sala comporta tantos. */
    private static final int PER_ROOM = 6;
    /** Quem não dá notícia por tanto tempo de vida da rainha deixa de contar; e por quanto tempo se guarda rancor. */
    private static final long FORGOTTEN = 12000L, GRUDGE = 600L;
    static final Codec<Hive> CODEC = RecordCodecBuilder.create(i -> i.group(Nest.CODEC.fieldOf("nest").forGetter(Hive::nest), Codec.BOOL.optionalFieldOf("breeds", true).forGetter(Hive::breeds),
            Codec.LONG.optionalFieldOf("age", 0L).forGetter(hive -> hive.age), Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).optionalFieldOf("regard", Map.of()).forGetter(hive -> hive.regard),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).optionalFieldOf("members", Map.of()).forGetter(hive -> hive.members)).apply(i, Hive::new));

    private record Foe(LivingEntity who, long until) {}

    private Nest nest;
    private boolean breeds;
    private long age;
    private final Map<UUID, Integer> regard;
    private final Map<UUID, Long> members;
    private final List<Foe> foes = new ArrayList<>();
    private @Nullable UUID queen;
    @Nullable Hives owner;

    private Hive(Nest nest, boolean breeds, long age, Map<UUID, Integer> regard, Map<UUID, Long> members) {
        this.nest = nest;
        this.breeds = breeds;
        this.age = age;
        this.regard = new HashMap<>(regard);
        this.members = new HashMap<>(members);
    }

    Hive(Nest nest) {
        this(nest, true, 0L, Map.of(), Map.of());
    }

    private void changed() {
        if (this.owner != null) this.owner.setDirty();
    }

    public Nest nest() {
        return this.nest;
    }

    public UUID id() {
        return this.nest.id();
    }

    /** Se a rainha põe mais ovos; quem a colônia obedece decide. */
    public boolean breeds() {
        return this.breeds;
    }

    public void setBreeds(boolean breeds) {
        this.breeds = breeds;
        this.changed();
    }

    // ---------------------------------------------------------------- moradores

    public int size() {
        return this.members.size();
    }

    public int limit() {
        return Math.max(1, this.nest.rooms()) * PER_ROOM;
    }

    public boolean wantsMore() {
        return this.breeds && this.size() < this.limit();
    }

    /** Um morador dá sinal de vida. */
    public void hears(UUID member) {
        if (this.members.getOrDefault(member, -1000L) + 200L < this.age) this.changed();
        this.members.put(member, this.age);
    }

    void loses(UUID member) {
        if (this.members.remove(member) != null) this.changed();
    }

    /** Se é esta a rainha que manda; morta ou sumida a que mandava, a primeira que perguntar toma o lugar. */
    boolean reigns(UUID one) {
        if (this.queen == null || !this.members.containsKey(this.queen)) this.queen = one;
        return this.queen.equals(one);
    }

    /** Quem criou a rainha começa com toda a confiança. */
    void adopt(UUID keeper) {
        this.regard.put(keeper, FULL);
        this.changed();
    }

    /** O relógio da colônia anda com a rainha: longe dos jogadores ela e os outros param juntos. */
    void tick() {
        if (++this.age % 200L != 0L) return;
        this.members.values().removeIf(heard -> this.age - heard > FORGOTTEN);
        this.changed();
    }

    // ---------------------------------------------------------------- jogadores

    public int regard(UUID player) {
        return this.regard.getOrDefault(player, 0);
    }

    public boolean hates(Player player) {
        return this.regard(player.getUUID()) < FOE;
    }

    public boolean trusts(Player player, int level) {
        return this.regard(player.getUUID()) >= level;
    }

    public void regard(Player player, int change) {
        int before = this.regard(player.getUUID()), now = Math.clamp(before + change, 0, FULL);
        this.regard.put(player.getUUID(), now);
        this.changed();
        if (now == before) return;
        player.sendOverlayMessage(Component.translatable("message.mysticalcreatures.myrmex." + (now > before ? "raised" : "lowered"), Math.abs(now - before), now));
        crossed(player, before, now, FOE, "peace", "war");
        crossed(player, before, now, TRADE, "trade", "no_trade");
        crossed(player, before, now, KEEPER, "keeper", "no_keeper");
    }

    private static void crossed(Player player, int before, int now, int line, String up, String down) {
        if (before < line == now < line) return;
        player.sendSystemMessage(Component.translatable("message.mysticalcreatures.myrmex." + (now >= line ? up : down)));
    }

    // ---------------------------------------------------------------- inimigos

    void resents(LivingEntity who, long now) {
        this.foes.removeIf(foe -> foe.who == who || foe.until < now || !foe.who.isAlive() || foe.who.isRemoved());
        this.foes.add(new Foe(who, now + GRUDGE));
    }

    @Nullable LivingEntity foe(Myrmex near, double range, long now) {
        LivingEntity best = null;
        for (Foe foe : this.foes) {
            if (foe.until < now || !foe.who.isAlive() || foe.who.isRemoved() || foe.who.level() != near.level() || foe.who.distanceToSqr(near) > range * range) continue;
            if (best == null || foe.who.distanceToSqr(near) < best.distanceToSqr(near)) best = foe.who;
        }
        return best;
    }
}
