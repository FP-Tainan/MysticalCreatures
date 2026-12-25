package net.mysticalcreatures.entity.small;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Shearable;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.alex.AlexCreature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.saint.Roles;
import org.jspecify.annotations.Nullable;

/**
 * As criaturas da fatia 29: o Creatures and Beasts, o Ribbits, o Snuffles, a fada do Familiar Fauna e as abelhas da Bee Queen. O dono, os
 * filhotes e o voo são os do Alex's Mobs; o que esta base traz é a pose de fundo por nome, a vida menor dos filhotes e o que se tosquia
 * delas e nasce de novo.
 */
public abstract class SmallCreature extends AlexCreature {
    /** Já foi tosquiada, e a flor ou a felpa ainda não voltou. */
    protected static final int SHORN = MARK;
    /** A primeira marca livre para cada espécie. */
    protected static final int NEXT = MARK << 1;
    protected final Roles roles = new Roles();
    private int growing;
    private boolean wasBaby;

    protected SmallCreature(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** O que cada espécie exige do lugar além da regra dela, só para nascer sozinha. */
    public static boolean mayBeBorn(Kind kind, ServerLevelAccessor level, BlockPos pos) {
        return switch (kind.ice) {
            case SPORELING -> Sporeling.mayBeBorn(level, pos);
            case MEADOW_PIXIE -> MeadowPixie.mayBeBorn(level, pos);
            case SNUFFLE -> Snuffle.mayBeBorn(level, pos);
            default -> true;
        };
    }

    // ---------------------------------------------------------------- o que cresce de novo

    public final boolean isShorn() {
        return this.marked(SHORN);
    }

    /** Tosquiada: em tantos ticks o que se tirou volta. */
    public final void shear(int ticks) {
        this.growing = ticks;
        this.mark(SHORN, true);
    }

    /** Quanto falta para voltar o que se tirou. */
    public final int growing() {
        return this.growing;
    }

    /** O que se tirou acabou de voltar. */
    protected void regrown() {}

    /** Deixou de ser filhote. */
    protected void grownUp(ServerLevel level) {}

    /** A tesoura do jogador, nas que se deixam tosquiar; nada = não é com ela. */
    protected final @Nullable InteractionResult clip(Player player, InteractionHand hand) {
        ItemStack tool = player.getItemInHand(hand);
        if (!tool.is(Items.SHEARS) || !(this instanceof Shearable shearable) || !shearable.readyForShearing()) return null;
        if (this.level() instanceof ServerLevel level) {
            shearable.shear(level, SoundSource.PLAYERS, tool);
            this.gameEvent(GameEvent.SHEAR, player);
            tool.hurtAndBreak(1, player, hand.asEquipmentSlot());
        }
        return InteractionResult.SUCCESS;
    }

    /** A vida do filhote, quando é outra que a do adulto; 0 = a mesma. */
    protected float youngHealth() {
        return 0.0F;
    }

    /** Ao crescer, a vida passa para a do adulto, na mesma proporção. */
    private void fitHealth() {
        float young = this.youngHealth();
        if (young <= 0.0F) return;
        double wanted = this.isBaby() ? young : this.kind().health;
        AttributeInstance most = this.getAttribute(Attributes.MAX_HEALTH);
        if (most.getBaseValue() == wanted) return;
        float share = this.getHealth() / this.getMaxHealth();
        most.setBaseValue(wanted);
        this.setHealth(this.getMaxHealth() * share);
    }

    @Override
    public void setAge(int age) {
        super.setAge(age);
        if (!this.level().isClientSide()) this.fitHealth();
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.growing > 0 && --this.growing == 0) {
            this.mark(SHORN, false);
            this.regrown();
        }
        if (this.tickCount % 20 == 0) this.fitHealth();
        if (this.wasBaby && !this.isBaby()) this.grownUp(level);
        this.wasBaby = this.isBaby();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.isShorn()) output.putInt("Growing", this.growing);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.growing = input.getIntOr("Growing", 0);
        this.mark(SHORN, this.growing > 0);
        // a vida gravada já é a do tamanho dela
        float health = this.getHealth();
        this.fitHealth();
        this.setHealth(Math.min(health, this.getMaxHealth()));
    }

    // ---------------------------------------------------------------- pose e voz

    protected final boolean moves() {
        double x = this.getX() - this.xo, z = this.getZ() - this.zo;
        return x * x + z * z > 2.0E-5;
    }

    /** A pose de fundo de agora, pelo nome dela no arquivo do modelo. */
    protected String pose() {
        return this.moves() ? "walk" : "idle";
    }

    /** Em quantos ticks uma pose passa para a outra. */
    protected int poseBlend() {
        return 5;
    }

    @Override
    protected void tickBody() {
        if (this.level().isClientSide()) this.roles.play(this.pose(), this.poseBlend());
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        this.roles.look(look.saint, partialTick);
    }

    protected static @Nullable SoundEvent smallSound(String event) {
        return MysticalCreatures.sound("small." + event);
    }

    protected final void say(String event, float volume, float pitch) {
        SoundEvent sound = smallSound(event);
        if (sound != null) this.playSound(sound, volume, pitch);
    }

    /** O nome da voz dela; quase sempre o da espécie. */
    protected String tongue() {
        return this.kind().id;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return smallSound(this.tongue() + "_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return smallSound(this.tongue() + "_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        SoundEvent own = smallSound(this.tongue() + "_die");
        return own == null ? smallSound(this.tongue() + "_hurt") : own;
    }
}
