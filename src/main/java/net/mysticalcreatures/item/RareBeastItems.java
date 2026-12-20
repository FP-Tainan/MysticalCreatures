package net.mysticalcreatures.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;

/**
 * Os itens e efeitos das feras raras do Luminous Beasts que entraram na fatia 12: a pena de fênix (morrer com ela na mão
 * guarda o inventário), a presa da serpente do mar (na água, Resistência e Visão Noturna), a trouxa de esporos (salva da
 * morte e infecta quem está perto), os desenhos dos tiros e os efeitos Infecção, Infecção Distorcida e Antídoto.
 */
public final class RareBeastItems {
    public static Holder<MobEffect> INFECTION, WARPED_INFECTION, ANTIDOTE;
    public static Item PHOENIX_FEATHER, SEA_VIPER_FANG, SPORE_BUNDLE, WIND_ITEM, CRIMSON_SHOT, WARPED_SHOT;

    /** O dano da infecção: 2 a cada segundo, enquanto houver 3 de vida. */
    public static final ResourceKey<net.minecraft.world.damagesource.DamageType> INFECTION_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, MysticalCreatures.id("infection_damage"));

    /** O inventário e a experiência guardados pela pena de fênix, até o jogador voltar (gravados com ele, se sair morto). */
    record Kept(List<ItemStack> items, int level, float progress, int total) {
        static final Codec<Kept> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStack.OPTIONAL_CODEC.listOf().fieldOf("items").forGetter(Kept::items),
                Codec.INT.fieldOf("level").forGetter(Kept::level),
                Codec.FLOAT.fieldOf("progress").forGetter(Kept::progress),
                Codec.INT.fieldOf("total").forGetter(Kept::total)).apply(i, Kept::new));
    }

    static AttachmentType<Kept> KEPT;
    /** Os ticks contados pela infecção em cada um (o "PotionDur" do original, que segue de um efeito para o outro). */
    private static final Map<LivingEntity, int[]> INFECTION_TICKS = new WeakHashMap<>();
    /** Ticks com a presa na água, por quem a segura. */
    private static final Map<LivingEntity, int[]> FANG_TICKS = new WeakHashMap<>();
    /** A pena age depois dos outros salvamentos (chocalho, trouxa), para não guardar o inventário de quem não morre. */
    private static final Identifier LAST = MysticalCreatures.id("last");

    private RareBeastItems() {}

    public static void register() {
        INFECTION = effect("infection", new Infection(0x941818));
        WARPED_INFECTION = effect("warped_infection", new Infection(0x119B85));
        ANTIDOTE = effect("antidote", new Antidote());

        PHOENIX_FEATHER = LuminousItems.signature("phoenix_feather", "one_use", new Item.Properties().stacksTo(1), null);
        SEA_VIPER_FANG = LuminousItems.signature("sea_viper_fang", "location", new Item.Properties().durability(750), RareBeastItems::seaViperFang);
        SPORE_BUNDLE = LuminousItems.signature("spore_bundle", "one_use", new Item.Properties(), null);
        // só os desenhos dos tiros; ficam fora da aba criativa, como no original
        WIND_ITEM = ModItems.registerHidden("wind_item", Item::new, new Item.Properties().stacksTo(1));
        CRIMSON_SHOT = ModItems.registerHidden("crimson_shot", Item::new, new Item.Properties().stacksTo(1));
        WARPED_SHOT = ModItems.registerHidden("warped_shot", Item::new, new Item.Properties().stacksTo(1));

        KEPT = AttachmentRegistry.<Kept>builder().persistent(Kept.CODEC).buildAndRegister(MysticalCreatures.id("phoenix_feather_kept"));
        ServerLivingEntityEvents.ALLOW_DEATH.register(RareBeastItems::sporeBundle);
        ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(Event.DEFAULT_PHASE, LAST);
        ServerLivingEntityEvents.ALLOW_DEATH.register(LAST, RareBeastItems::phoenixFeather);
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> giveBack(oldPlayer, newPlayer));
    }

    private static Holder<MobEffect> effect(String id, MobEffect effect) {
        return Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ResourceKey.create(Registries.MOB_EFFECT, MysticalCreatures.id(id)), effect);
    }

    // ---------------------------------------------------------------- efeitos

    /** Os reis cogumelo não pegam a infecção (a etiqueta immune_to_infection do original). */
    public static boolean immuneToInfection(LivingEntity entity) {
        return entity instanceof Creature creature && creature.kind().beast == Kind.Beast.MUSHLIN;
    }

    /** Infecta quem não é imune, sem esconder as partículas, como no original. */
    public static void infect(LivingEntity entity, Holder<MobEffect> effect, int ticks, @org.jspecify.annotations.Nullable LivingEntity source) {
        if (!immuneToInfection(entity)) entity.addEffect(new MobEffectInstance(effect, ticks, 0, false, true), source);
    }

    /**
     * As duas infecções do original fazem o mesmo: a cada 20 ticks, 2 de dano (se houver 3 de vida) e o fim da corrida;
     * a contagem fica parada em 20 enquanto a vida não chega a 3.
     */
    static final class Infection extends MobEffect {
        Infection(int color) {
            super(MobEffectCategory.HARMFUL, color);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
            return true;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
            int[] ticks = INFECTION_TICKS.computeIfAbsent(mob, m -> new int[1]);
            if (ticks[0] <= 19) ticks[0]++;
            if (ticks[0] == 20 && !immuneToInfection(mob) && mob.getHealth() >= 3.0F) {
                mob.hurtServer(level, new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(INFECTION_DAMAGE)), 2.0F);
                ticks[0] = 0;
                if (mob.isSprinting() && !(mob instanceof Player player && player.isCreative())) mob.setSprinting(false);
            }
            return true;
        }
    }

    /** O antídoto da trouxa de esporos: tira as duas infecções, o Veneno e o Wither enquanto dura. */
    static final class Antidote extends MobEffect {
        Antidote() {
            super(MobEffectCategory.BENEFICIAL, 0x9AD96E);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
            return true;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
            mob.removeEffect(INFECTION);
            mob.removeEffect(WARPED_INFECTION);
            mob.removeEffect(MobEffects.POISON);
            mob.removeEffect(MobEffects.WITHER);
            return true;
        }
    }

    // ---------------------------------------------------------------- presa da serpente

    /** Na mão secundária e dentro d'água: Resistência I e Visão Noturna, e 1 de desgaste a cada 8 s. */
    private static void seaViperFang(ItemStack stack, ServerLevel level, LivingEntity owner, EquipmentSlot slot) {
        if (slot != EquipmentSlot.OFFHAND || !owner.isInWater()) return;
        if (owner instanceof Player player && player.isCreative()) return;
        owner.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 0));
        owner.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 240, 0));
        int[] ticks = FANG_TICKS.computeIfAbsent(owner, o -> new int[1]);
        if (++ticks[0] < 160) return;
        ticks[0] = 0;
        stack.hurtAndBreak(1, owner, EquipmentSlot.OFFHAND);
    }

    // ---------------------------------------------------------------- trouxa de esporos

    /**
     * Como um totem: quem morre com a trouxa na mão volta com 6 de vida, Antídoto por 20 s e Regeneração por 2 s, e
     * todos a até 3,5 blocos (menos ele, que tem o antídoto) pegam a infecção por 15 s. Não salva de {@code /kill} nem
     * do vazio, como o chocalho de osso.
     */
    static boolean sporeBundle(LivingEntity entity, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(entity.level() instanceof ServerLevel level)) return true;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = entity.getItemInHand(hand);
            if (!stack.is(SPORE_BUNDLE)) continue;
            stack.shrink(1);
            entity.setHealth(6.0F);
            entity.addEffect(new MobEffectInstance(ANTIDOTE, 400, 0, true, true));
            entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 0, true, true));
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, SoundSource.NEUTRAL, 1.0F, 1.0F);
            level.sendParticles(new DustParticleOptions(0x941717, 1.5F), entity.getX(), entity.getY() + 1.0, entity.getZ(), 300, 1.5, 0.0, 1.5, 0.0);
            level.sendParticles(new DustParticleOptions(0x941717, 1.5F), entity.getX(), entity.getY() + 1.0, entity.getZ(), 200, 1.5, 0.0, 1.5, 0.0);
            level.sendParticles(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFF0000), entity.getX(), entity.getY() + 1.0, entity.getZ(), 100, 1.5, 0.0, 1.5, 0.0);
            Vec3 center = entity.position().add(0.0, 1.0, 0.0);
            for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(3.5))) {
                if (near != entity) infect(near, INFECTION, 300, entity);
            }
            return false;
        }
        return true;
    }

    // ---------------------------------------------------------------- pena de fênix

    /**
     * Quem morre com a pena na mão gasta a pena e volta com o inventário e a experiência (o original ligava o
     * keepInventory e matava o jogador). O totem, quando salva, vem antes, e a pena fica.
     */
    static boolean phoenixFeather(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayer player) || player.isSpectator() || player.hasAttached(KEPT)) return true;
        ServerLevel level = player.level();
        if (level.getGameRules().get(GameRules.KEEP_INVENTORY)) return true;
        InteractionHand featherHand = null;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && stack.has(DataComponents.DEATH_PROTECTION)) return true;
            if (featherHand == null && stack.is(PHOENIX_FEATHER)) featherHand = hand;
        }
        if (featherHand == null) return true;
        player.getItemInHand(featherHand).shrink(1);
        Inventory inventory = player.getInventory();
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++) items.add(inventory.removeItemNoUpdate(i));
        player.setAttached(KEPT, new Kept(items, player.experienceLevel, player.experienceProgress, player.totalExperience));
        // sem experiência, a morte não solta orbes; ela volta com o resto
        player.experienceLevel = 0;
        player.experienceProgress = 0.0F;
        player.totalExperience = 0;
        level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY(), player.getZ(), 20, 2.0, 2.0, 2.0, 0.0);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), java.util.Objects.requireNonNull(MysticalCreatures.sound("phoenix.scream")), SoundSource.NEUTRAL, 0.5F, 1.0F);
        return true;
    }

    /** O jogador voltou: devolve o que a pena guardou. */
    private static void giveBack(ServerPlayer oldPlayer, ServerPlayer newPlayer) {
        Kept kept = oldPlayer.removeAttached(KEPT);
        if (kept == null) return;
        Inventory inventory = newPlayer.getInventory();
        for (int i = 0; i < kept.items().size() && i < inventory.getContainerSize(); i++) {
            ItemStack stack = kept.items().get(i);
            if (stack.isEmpty()) continue;
            if (inventory.getItem(i).isEmpty()) inventory.setItem(i, stack);
            else inventory.placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        newPlayer.experienceLevel = kept.level();
        newPlayer.experienceProgress = kept.progress();
        newPlayer.totalExperience = kept.total();
    }
}
