package net.mysticalcreatures.entity.prim;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** O lagarto gatuno: cata minério do chão e do inventário do jogador, e com a mão cheia foge em pé. Qualquer pancada o faz largar. */
public class FilchLizard extends PrimCreature {
    /** O que ele quer: ouro, ferro, lápis-lazúli, diamante, esmeralda, pérola do End e sílex. */
    public static final TagKey<Item> WANTED = TagKey.create(Registries.ITEM, MysticalCreatures.id("filch_lizard_wants"));
    private static final EntityDimensions STANDING = EntityDimensions.scalable(0.6F, 0.75F);
    private boolean standing;

    public FilchLizard(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.25));
        this.goalSelector.addGoal(2, new Grab(this));
        this.goalSelector.addGoal(3, new Pickpocket(this));
        this.goalSelector.addGoal(4, new AvoidEntityGoal<>(this, Player.class, 16.0F, 1.0, 1.33) {
            @Override
            public boolean canUse() {
                return FilchLizard.this.isLoaded() && super.canUse();
            }
        });
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    /** Com alguma coisa na mão. */
    public boolean isLoaded() {
        return !this.getMainHandItem().isEmpty();
    }

    void take(ItemStack stack) {
        this.setItemSlot(EquipmentSlot.MAINHAND, stack);
        this.setGuaranteedDrop(EquipmentSlot.MAINHAND);
        this.playSound(SoundEvents.ITEM_PICKUP, 0.3F, 1.6F);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        if (this.random.nextInt(4) == 0) {
            ItemStack loot = this.lucky(level.getLevel(), "spawn/filch_lizard");
            this.setItemSlot(EquipmentSlot.MAINHAND, loot.isEmpty() ? new ItemStack(Items.IRON_INGOT) : loot);
            this.setGuaranteedDrop(EquipmentSlot.MAINHAND);
        }
        return super.finalizeSpawn(level, difficulty, reason, spawnData);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isLoaded()) {
            this.spawnAtLocation(level, this.getMainHandItem().copy());
            this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        return super.hurtServer(level, source, damage);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.standing != this.isLoaded()) {
            this.standing = this.isLoaded();
            this.refreshDimensions();
        }
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return this.standing ? STANDING : super.getDefaultDimensions(pose);
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        look.standing = this.isLoaded();
        look.item("rightHand", this.getMainHandItem());
    }

    /** Vai até o item caído e o leva. */
    private static final class Grab extends Goal {
        private final FilchLizard lizard;
        private @Nullable ItemEntity prize;

        Grab(FilchLizard lizard) {
            this.lizard = lizard;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.lizard.isLoaded() || this.lizard.random.nextInt(5) != 0) return false;
            List<ItemEntity> items = this.lizard.level().getEntitiesOfClass(ItemEntity.class, this.lizard.getBoundingBox().inflate(8.0, 4.0, 8.0), item -> item.isAlive() && item.getItem().is(WANTED));
            this.prize = items.isEmpty() ? null : items.getFirst();
            return this.prize != null;
        }

        @Override
        public boolean canContinueToUse() {
            return !this.lizard.isLoaded() && this.prize != null && this.prize.isAlive() && this.lizard.distanceToSqr(this.prize) < 256.0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (this.prize == null) return;
            this.lizard.getNavigation().moveTo(this.prize, 0, 1.2);
            this.lizard.getLookControl().setLookAt(this.prize, 30.0F, 30.0F);
            if (this.lizard.distanceToSqr(this.prize) > 1.5) return;
            this.lizard.take(this.prize.getItem().copy());
            this.prize.discard();
        }
    }

    /** Chega por trás de quem carrega o que ele quer e leva uma unidade. */
    private static final class Pickpocket extends Goal {
        private final FilchLizard lizard;
        private @Nullable Player victim;
        private int wait;

        Pickpocket(FilchLizard lizard) {
            this.lizard = lizard;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        private int slotOf(Player player) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (player.getInventory().getItem(i).is(WANTED)) return i;
            return -1;
        }

        @Override
        public boolean canUse() {
            if (this.lizard.isLoaded() || --this.wait > 0) return false;
            this.wait = 10;
            this.victim = null;
            for (Player player : this.lizard.level().players()) {
                if (huntable(player) && player.distanceToSqr(this.lizard) < 100.0 && this.slotOf(player) >= 0) this.victim = player;
            }
            return this.victim != null;
        }

        @Override
        public boolean canContinueToUse() {
            return !this.lizard.isLoaded() && huntable(this.victim) && this.victim.distanceToSqr(this.lizard) < 256.0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (this.victim == null) return;
            this.lizard.getNavigation().moveTo(this.victim, 0, 0.8);
            this.lizard.getLookControl().setLookAt(this.victim, 30.0F, 30.0F);
            if (this.lizard.distanceToSqr(this.victim) > 2.5) return;
            int slot = this.slotOf(this.victim);
            if (slot < 0) {
                this.victim = null;
                return;
            }
            this.lizard.take(this.victim.getInventory().removeItem(slot, 1));
        }
    }
}
