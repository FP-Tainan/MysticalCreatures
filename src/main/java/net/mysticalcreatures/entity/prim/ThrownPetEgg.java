package net.mysticalcreatures.entity.prim;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.PrimItems;

/** O ovo de aranha e os três ovos misteriosos no ar: de onde caem sai um filhote que já é de quem atirou. */
public class ThrownPetEgg extends ThrowableItemProjectile {
    public ThrownPetEgg(EntityType<? extends ThrownPetEgg> type, Level level) {
        super(type, level);
    }

    public ThrownPetEgg(Level level, LivingEntity owner, ItemStack stack) {
        super(PrimEntities.PET_EGG, owner, level, stack);
    }

    public ThrownPetEgg(Level level, double x, double y, double z, ItemStack stack) {
        super(PrimEntities.PET_EGG, x, y, z, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return PrimItems.SPIDER_EGG;
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) return;
        ItemStack stack = this.getItem();
        if (stack.getItem() instanceof PrimItems.PetEgg egg) {
            Creature pet = Kind.byId(egg.pet).type().create(level, EntitySpawnReason.TRIGGERED);
            if (pet != null) {
                pet.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
                if (pet instanceof PrimCreeper creeper) creeper.setBaby(true);
                if (this.getOwner() instanceof Player player) pet.tame(player);
                level.addFreshEntity(pet);
            }
            if (stack.is(PrimItems.SPIDER_EGG)) this.spawnAtLocation(level, new ItemStack(PrimItems.SPIDER_EGGSHELL));
        }
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(stack)), this.getX(), this.getY(), this.getZ(), 8, 0.1, 0.1, 0.1, 0.08);
        this.discard();
    }
}
