package net.mysticalcreatures.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * As missões do rei anão: as 85 do Dwarfs Tyranny, em {@code data/mysticalcreatures/dwarf_quests.json}. São de matar,
 * quebrar blocos, entregar itens ou descobrir biomas, com recompensa em reputação e às vezes um item. O jogador leva uma
 * por vez, que fica guardada nele e sobrevive à morte, e pode entregá-la a qualquer rei.
 */
public final class DwarfQuests {
    public enum Type { KILL, BREAK, COLLECT, DISCOVER_BIOME }

    public record Quest(String id, Type type, Identifier target, int min, int max, int reputation, @Nullable Identifier reward, int rewardMin, int rewardMax,
            int weight, int difficulty) {
        public Component title() {
            return Component.translatable("quest.mysticalcreatures." + this.id + ".title");
        }

        public Component description(int amount) {
            return Component.translatable("quest.mysticalcreatures." + this.id + ".description", amount);
        }

        public Item targetItem() {
            return BuiltInRegistries.ITEM.getValue(this.target);
        }

        public @Nullable Item rewardItem() {
            return this.reward == null ? null : BuiltInRegistries.ITEM.getValue(this.reward);
        }
    }

    /** Uma missão com a quantidade já sorteada. */
    public record Offer(Quest quest, int amount) {}

    /** A missão em andamento: quantidade pedida, quanto já foi feito e os biomas já contados. */
    public record Active(String id, int amount, int progress, List<String> seen) {
        static final Codec<Active> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(Active::id), Codec.INT.fieldOf("amount").forGetter(Active::amount),
                Codec.INT.optionalFieldOf("progress", 0).forGetter(Active::progress), Codec.STRING.listOf().optionalFieldOf("seen", List.of()).forGetter(Active::seen)
        ).apply(i, Active::new));

        public @Nullable Quest quest() {
            return ALL.get(this.id);
        }
    }

    /** O que o jogador guarda: a missão, a última cumprida (que não volta logo) e quantas já fez, que mudam o sorteio. */
    public record State(Optional<Active> active, String last, int rolls) {
        static final State EMPTY = new State(Optional.empty(), "", 0);
        static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                Active.CODEC.optionalFieldOf("active").forGetter(State::active), Codec.STRING.optionalFieldOf("last", "").forGetter(State::last),
                Codec.INT.optionalFieldOf("rolls", 0).forGetter(State::rolls)
        ).apply(i, State::new));
    }

    public static final Map<String, Quest> ALL = new LinkedHashMap<>();
    private static final Identifier ANY = Identifier.withDefaultNamespace("any");
    private static AttachmentType<State> STATE;

    private DwarfQuests() {}

    static void register() {
        load();
        STATE = AttachmentRegistry.<State>builder().persistent(State.CODEC).copyOnDeath().buildAndRegister(MysticalCreatures.id("dwarf_quest"));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (source.getEntity() instanceof ServerPlayer player) killed(player, entity);
        });
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer server) broke(server, state.getBlock());
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 != 10) return;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) explored(player);
        });
    }

    private static void load() {
        try (InputStream in = DwarfQuests.class.getResourceAsStream("/data/mysticalcreatures/dwarf_quests.json")) {
            if (in == null) throw new IllegalStateException("sem as missões dos anões");
            for (JsonElement element : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray()) {
                JsonObject q = element.getAsJsonObject();
                JsonArray amount = q.getAsJsonArray("amount"), count = q.has("count") ? q.getAsJsonArray("count") : amount;
                Quest quest = new Quest(q.get("id").getAsString(), Type.valueOf(q.get("type").getAsString().toUpperCase(java.util.Locale.ROOT)), Identifier.parse(q.get("target").getAsString()),
                        amount.get(0).getAsInt(), amount.get(1).getAsInt(), q.get("reputation").getAsInt(), q.has("item") ? Identifier.parse(q.get("item").getAsString()) : null,
                        count.get(0).getAsInt(), count.get(1).getAsInt(), q.get("weight").getAsInt(), q.get("difficulty").getAsInt());
                ALL.put(quest.id(), quest);
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public static State state(ServerPlayer player) {
        return player.getAttachedOrElse(STATE, State.EMPTY);
    }

    public static @Nullable Active active(ServerPlayer player) {
        return state(player).active().filter(active -> active.quest() != null).orElse(null);
    }

    /** Três ofertas do rei para o dia: sorteio por peso, sem repetir nem trazer a última cumprida. */
    public static List<Offer> offers(ServerPlayer player, UUID king, long day) {
        State state = state(player);
        UUID who = player.getUUID();
        Random random = new Random(who.getMostSignificantBits() ^ who.getLeastSignificantBits() ^ king.getMostSignificantBits() ^ king.getLeastSignificantBits()
                ^ day * -7046029254386353131L ^ state.rolls() * 0x5DEECE66DL);
        List<Quest> pool = new ArrayList<>(ALL.values());
        String active = state.active().map(Active::id).orElse("");
        pool.removeIf(quest -> quest.id().equals(state.last()) || quest.id().equals(active));
        List<Offer> offers = new ArrayList<>();
        while (offers.size() < 3 && !pool.isEmpty()) {
            int roll = random.nextInt(pool.stream().mapToInt(Quest::weight).sum());
            for (Quest quest : pool) {
                roll -= quest.weight();
                if (roll >= 0) continue;
                pool.remove(quest);
                offers.add(new Offer(quest, quest.min() + random.nextInt(quest.max() - quest.min() + 1)));
                break;
            }
        }
        return offers;
    }

    /** Aceita a missão, se não há outra em andamento. */
    public static boolean accept(ServerPlayer player, Offer offer) {
        State state = state(player);
        if (active(player) != null) return false;
        player.setAttached(STATE, new State(Optional.of(new Active(offer.quest().id(), offer.amount(), 0, List.of())), state.last(), state.rolls()));
        player.sendSystemMessage(Component.translatable("message.mysticalcreatures.dwarfs.accepted", offer.quest().title()).withStyle(ChatFormatting.GOLD));
        return true;
    }

    public static void abandon(ServerPlayer player) {
        State state = state(player);
        player.setAttached(STATE, new State(Optional.empty(), state.last(), state.rolls() + 1));
        player.sendSystemMessage(Component.translatable("message.mysticalcreatures.dwarfs.abandoned").withStyle(ChatFormatting.GRAY));
    }

    /** O que já foi feito; na entrega, o que o jogador leva agora. */
    public static int progress(ServerPlayer player, Active active) {
        Quest quest = active.quest();
        if (quest == null) return 0;
        return Math.min(active.amount(), quest.type() == Type.COLLECT ? player.getInventory().countItem(quest.targetItem()) : active.progress());
    }

    /** Entrega a missão ao rei: tira os itens pedidos e dá a reputação; o item da recompensa volta para o rei soltar. */
    public static Optional<ItemStack> claim(ServerPlayer player) {
        Active active = active(player);
        Quest quest = active == null ? null : active.quest();
        if (quest == null) return Optional.empty();
        if (progress(player, active) < active.amount()) {
            if (quest.type() == Type.COLLECT) player.sendSystemMessage(Component.translatable("message.mysticalcreatures.dwarfs.items_missing").withStyle(ChatFormatting.RED));
            return Optional.empty();
        }
        if (quest.type() == Type.COLLECT) take(player.getInventory(), quest.targetItem(), active.amount());
        State state = state(player);
        player.setAttached(STATE, new State(Optional.empty(), quest.id(), state.rolls() + 1));
        DwarfReputation.add(player, quest.reputation());
        player.sendSystemMessage(Component.translatable("message.mysticalcreatures.dwarfs.reward", quest.reputation()).withStyle(ChatFormatting.GREEN));
        Item reward = quest.rewardItem();
        return Optional.of(reward == null ? ItemStack.EMPTY : new ItemStack(reward, quest.rewardMin() + player.getRandom().nextInt(quest.rewardMax() - quest.rewardMin() + 1)));
    }

    private static void take(Inventory inventory, Item item, int amount) {
        for (int slot = 0; slot < inventory.getContainerSize() && amount > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.is(item)) continue;
            int part = Math.min(amount, stack.getCount());
            stack.shrink(part);
            amount -= part;
        }
        inventory.setChanged();
    }

    public static void killed(ServerPlayer player, LivingEntity victim) {
        advance(player, Type.KILL, BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()), false);
    }

    /** O minério da ardósia vale pelo da pedra. */
    public static void broke(ServerPlayer player, Block block) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(block);
        advance(player, Type.BREAK, id.getPath().startsWith("deepslate_") && id.getPath().endsWith("_ore") ? id.withPath(id.getPath().substring(10)) : id, false);
    }

    private static void explored(ServerPlayer player) {
        Active active = active(player);
        if (active == null || active.quest().type() != Type.DISCOVER_BIOME || !player.isAlive()) return;
        player.level().getBiome(player.blockPosition()).unwrapKey().ifPresent(key -> advance(player, Type.DISCOVER_BIOME, key.identifier(), true));
    }

    private static void advance(ServerPlayer player, Type type, Identifier what, boolean distinct) {
        Active active = active(player);
        if (active == null || active.progress() >= active.amount()) return;
        Quest quest = active.quest();
        if (quest.type() != type || !quest.target().equals(ANY) && !quest.target().equals(what)) return;
        List<String> seen = active.seen();
        if (distinct) {
            if (seen.contains(what.toString())) return;
            seen = new ArrayList<>(seen);
            seen.add(what.toString());
        }
        Active next = new Active(active.id(), active.amount(), active.progress() + 1, List.copyOf(seen));
        State state = state(player);
        player.setAttached(STATE, new State(Optional.of(next), state.last(), state.rolls()));
        if (player.connection == null) return;
        if (next.progress() >= next.amount()) player.sendSystemMessage(Component.translatable("message.mysticalcreatures.dwarfs.complete").withStyle(ChatFormatting.GREEN));
        else player.sendOverlayMessage(Component.translatable("message.mysticalcreatures.dwarfs.progress", next.progress(), next.amount()));
    }
}
