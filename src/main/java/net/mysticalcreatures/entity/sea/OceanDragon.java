package net.mysticalcreatures.entity.sea;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import com.mojang.serialization.Codec;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/**
 * O dragão do oceano, velho e curioso. Não ataca ninguém que não o tenha atacado; pede dez coisas, uma de cada vez, e paga cada uma.
 * Quem atende ao último pedido ganha a amizade dele: perto do dragão, a água cuida desse jogador.
 */
public final class OceanDragon extends SeaCreature {
    public static final int REQUESTS = 10;
    private static final List<TagKey<Item>> WANTS = new ArrayList<>();
    private static final Codec<List<UUID>> FRIENDS = UUIDUtil.CODEC.listOf();
    private static final double BLESSING = 32.0, ROAM = 12.0;
    private final List<UUID> friends = new ArrayList<>();
    /** Quantos pedidos já foram atendidos. */
    private int served;

    static {
        for (int i = 1; i <= REQUESTS; i++) WANTS.add(TagKey.create(Registries.ITEM, MysticalCreatures.id("dragon_request_" + i)));
    }

    public OceanDragon(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Hunt(1.2, 24));
        this.goalSelector.addGoal(2, new Patrol());
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 10.0F));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override
    protected float turn() {
        return 5.0F;
    }

    @Override
    protected boolean driesOut() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /** Flechas e tridentes resvalam nas escamas; o raio é velho conhecido. */
    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return source.getDirectEntity() instanceof AbstractArrow || source.is(DamageTypes.LIGHTNING_BOLT) || source.is(DamageTypes.IN_WALL) || super.isInvulnerableTo(level, source);
    }

    @Override
    protected MowzAnim biteAnim() {
        return MowzAnim.OCEANDRAGON_ATTACK;
    }

    @Override
    protected int biteTick() {
        return 9;
    }

    @Override
    protected double biteReach() {
        return 1.8;
    }

    // ---------------------------------------------------------------- pedidos

    public int served() {
        return this.served;
    }

    public boolean isFriend(Player player) {
        return this.friends.contains(player.getUUID());
    }

    private void say(Player player, String line, ChatFormatting color) {
        player.sendSystemMessage(Component.translatable("message.mysticalcreatures.ocean_dragon.says", this.getDisplayName(), Component.translatable("message.mysticalcreatures.ocean_dragon." + line).withStyle(color)));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || this.getTarget() != null) return InteractionResult.PASS;
        if (!(this.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (!this.idle()) return InteractionResult.CONSUME;
        ItemStack stack = player.getItemInHand(hand);
        this.face(player, 360.0F);
        if (this.getHealth() < this.getMaxHealth()) {
            this.say(player, "hurt", ChatFormatting.RED);
            this.animate(MowzAnim.OCEANDRAGON_NO);
        } else if (this.served >= REQUESTS) {
            this.say(player, "friend", ChatFormatting.AQUA);
            this.animate(MowzAnim.OCEANDRAGON_YES);
        } else if (stack.is(WANTS.get(this.served))) this.serve(level, player, stack);
        else {
            this.say(player, "ask." + (this.served + 1), ChatFormatting.DARK_AQUA);
            this.animate(stack.isEmpty() ? MowzAnim.OCEANDRAGON_YES : MowzAnim.OCEANDRAGON_NO);
        }
        return InteractionResult.SUCCESS;
    }

    private void serve(ServerLevel level, Player player, ItemStack stack) {
        boolean food = stack.has(net.minecraft.core.component.DataComponents.FOOD);
        stack.consume(1, player);
        this.served++;
        this.say(player, "thanks." + this.served, ChatFormatting.GREEN);
        this.animate(food ? MowzAnim.OCEANDRAGON_EAT : MowzAnim.OCEANDRAGON_HAPPY);
        if (food) this.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 0.6F);
        level.sendParticles(ParticleTypes.HEART, this.getX(), this.getY(1.0), this.getZ(), 7, 1.2, 0.5, 1.2, 0.0);
        ResourceKey<LootTable> gift = ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("gameplay/ocean_dragon_" + this.served));
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, this.position()).withParameter(LootContextParams.THIS_ENTITY, this).create(LootContextParamSets.GIFT);
        for (ItemStack reward : level.getServer().reloadableRegistries().getLootTable(gift).getRandomItems(params)) player.getInventory().placeItemBackInInventory(reward, net.minecraft.util.Prediction.SERVER_ONLY);
        if (this.served >= REQUESTS) this.friends.add(player.getUUID());
        this.setPersistenceRequired();
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.tickCount % 40 == 0 && this.getTarget() == null) this.heal(1.0F);
        if (this.tickCount % 100 != 0) return;
        for (Player friend : level.players()) if (this.isFriend(friend) && friend.isInWater() && friend.distanceToSqr(this) < BLESSING * BLESSING) friend.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, 260, 0, true, true), this);
    }

    /** Do amigo ele não guarda rancor. */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(target instanceof Player player && this.isFriend(player) ? null : target);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Served", this.served);
        output.store("Friends", FRIENDS, this.friends);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.served = Math.clamp(input.getIntOr("Served", 0), 0, REQUESTS);
        this.friends.clear();
        input.read("Friends", FRIENDS).ifPresent(this.friends::addAll);
    }

    // ---------------------------------------------------------------- desenho e voz

    @Override
    protected String pose() {
        return this.isInWater() ? super.pose() : "on_land";
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.CONDUIT_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.TURTLE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ELDER_GUARDIAN_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.6F;
    }

    /** Dá uma volta perto da gruta de vez em quando, e volta para ela. */
    private final class Patrol extends Goal {
        private @Nullable Vec3 to;
        private int left;

        Patrol() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            OceanDragon self = OceanDragon.this;
            if (!self.isInWater() || self.random.nextInt(reducedTickDelay(160)) != 0) return false;
            Vec3 home = self.home();
            for (int i = 0; i < 8; i++) {
                Vec3 at = home.add((self.random.nextDouble() - 0.5) * 2.0 * ROAM, self.random.nextDouble() * 5.0, (self.random.nextDouble() - 0.5) * 2.0 * ROAM);
                if (!self.isWater(BlockPos.containing(at)) || !self.isWater(BlockPos.containing(at).above(3)) || !self.level().noCollision(self, self.getBoundingBox().move(at.subtract(self.position())))) continue;
                this.to = at;
                this.left = 200;
                return true;
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return this.to != null && this.left > 0 && OceanDragon.this.idle() && OceanDragon.this.isInWater() && !OceanDragon.this.horizontalCollision && OceanDragon.this.distanceToSqr(this.to) > 2.0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.left--;
            if (this.to != null) OceanDragon.this.moveControl.setWantedPosition(this.to.x, this.to.y, this.to.z, 0.7);
        }
    }
}
