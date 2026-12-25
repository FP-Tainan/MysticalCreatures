package net.mysticalcreatures.entity.brood;

import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;

/** O que a picada das aranhas passa: a teia, o gelo nos pés, o atoleiro e a necrose. */
public final class BroodEffects {
    /** Preso no lugar até se debater o bastante: não anda, não pula nem bate. */
    public static Holder<MobEffect> WEBBED;
    /** Todo chão escorrega. */
    public static Holder<MobEffect> ICY;
    /** Afunda na água e pesa no ar. */
    public static Holder<MobEffect> BOG;
    /** Um veneno que mata. */
    public static Holder<MobEffect> NECROSIS;
    public static Holder<Potion> ICY_POTION, LONG_ICY_POTION;
    /** Quanto se debater para rasgar a teia, quanto vale cada golpe com espada e quantos golpes a rasgam em quem não é jogador. */
    public static final int STRUGGLE = 16, BLADE = 4, HITS = 3;
    private static final int PACE = 2;
    private static final int NECROSIS_BEAT = 25;
    /** De quem está preso: quanto já se soltou, e quando foi o último puxão. */
    private static final Map<LivingEntity, int[]> TORN = new WeakHashMap<>();

    private BroodEffects() {}

    /** Antes dos itens e das criaturas. */
    public static void register() {
        WEBBED = put("webbed", new Plain(0xC8C8C0)
                .addAttributeModifier(Attributes.MOVEMENT_SPEED, MysticalCreatures.id("webbed"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                .addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, MysticalCreatures.id("webbed"), 0.5, AttributeModifier.Operation.ADD_VALUE));
        // o chão comum prende 0,4 do passo; com um vigésimo disso, ele fica como o gelo
        ICY = put("icy", new Plain(0x7FC7FF).addAttributeModifier(Attributes.FRICTION_MODIFIER, MysticalCreatures.id("icy"), -0.95, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        BOG = put("bog", new Plain(0x4A5D23));
        NECROSIS = put("necrosis", new Necrosis());
        ICY_POTION = Registry.registerForHolder(BuiltInRegistries.POTION, MysticalCreatures.id("icy"), new Potion("mysticalcreatures.icy", new MobEffectInstance(ICY, 2400)));
        LONG_ICY_POTION = Registry.registerForHolder(BuiltInRegistries.POTION, MysticalCreatures.id("long_icy"), new Potion("mysticalcreatures.icy", new MobEffectInstance(ICY, 4800)));
    }

    static void registerEvents() {
        // preso, o golpe do jogador é na teia
        AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> player.hasEffect(WEBBED) && !player.isSpectator() ? InteractionResult.FAIL : InteractionResult.PASS);
        // quem não é jogador se solta de tanto apanhar
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, before, taken, blocked) -> {
            if (!blocked && !(victim instanceof Player) && source.getEntity() != null && victim.hasEffect(WEBBED)) tear(victim, 1, HITS);
        });
    }

    private static Holder<MobEffect> put(String id, MobEffect effect) {
        return Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ResourceKey.create(Registries.MOB_EFFECT, MysticalCreatures.id(id)), effect);
    }

    // ---------------------------------------------------------------- a teia

    /** O braço do jogador se mexeu: preso, ele rasga um pouco da teia; com espada, quatro vezes mais. */
    public static void swung(LivingEntity entity) {
        if (WEBBED == null || !(entity instanceof Player player) || !(player.level() instanceof ServerLevel) || !player.hasEffect(WEBBED)) return;
        int[] torn = TORN.computeIfAbsent(player, key -> new int[] {0, -PACE});
        if (player.tickCount - torn[1] < PACE && player.tickCount >= torn[1]) return;
        torn[1] = player.tickCount;
        tear(player, player.getMainHandItem().is(ItemTags.SWORDS) ? BLADE : 1, STRUGGLE);
    }

    private static void tear(LivingEntity victim, int much, int all) {
        if (!(victim.level() instanceof ServerLevel level)) return;
        int[] torn = TORN.computeIfAbsent(victim, key -> new int[] {0, -PACE});
        torn[0] += much;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState()), victim.getX(), victim.getY(0.5), victim.getZ(), 6, 0.3, 0.4, 0.3, 0.02);
        level.playSound(null, victim.blockPosition(), SoundEvents.COBWEB.hitSound().orElseThrow().value(), SoundSource.PLAYERS, 0.8F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        if (torn[0] < all) return;
        victim.removeEffect(WEBBED);
        TORN.remove(victim);
        level.playSound(null, victim.blockPosition(), SoundEvents.COBWEB.breakSound().orElseThrow().value(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    public static boolean isStuck(LivingEntity entity) {
        return WEBBED != null && entity.hasEffect(WEBBED);
    }

    // ---------------------------------------------------------------- a cada tick

    /** Nos dois lados: quem move o jogador é o cliente dele. */
    public static void tick(LivingEntity entity) {
        if (BOG == null) return;
        // quem se livrou de outro jeito (leite, tempo) começa do zero da próxima vez
        if (!TORN.isEmpty() && !entity.level().isClientSide() && !entity.hasEffect(WEBBED)) TORN.remove(entity);
        if (!entity.hasEffect(BOG) || !entity.isLocalInstanceAuthoritative() || entity instanceof Player player && player.getAbilities().flying) return;
        Vec3 pace = entity.getDeltaMovement();
        if (entity.isInWater()) entity.setDeltaMovement(pace.x * 0.85, pace.y - 0.08, pace.z * 0.85);
        else if (!entity.onGround() && pace.y < 0.0) entity.setDeltaMovement(pace.multiply(1.0, 1.05, 1.0));
    }

    private static final class Plain extends MobEffect {
        Plain(int color) {
            super(MobEffectCategory.HARMFUL, color);
        }
    }

    private static final class Necrosis extends MobEffect {
        Necrosis() {
            super(MobEffectCategory.HARMFUL, 0x3A1F2B);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int left, int amplifier) {
            return left % NECROSIS_BEAT == 0;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity victim, int amplifier) {
            victim.hurtServer(level, victim.damageSources().magic(), 1.0F + amplifier);
            return true;
        }
    }
}
