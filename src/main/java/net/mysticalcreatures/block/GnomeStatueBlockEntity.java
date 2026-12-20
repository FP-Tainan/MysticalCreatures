package net.mysticalcreatures.block;

import java.util.Comparator;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Golems;

/**
 * O que a estátua guarda (o gnomo que dormiu nela) e o que ela faz parada, como no original: a do curandeiro põe
 * farinha de osso em volta a cada 5 s, a do guerreiro dá Força I aos jogadores perto a cada 2 s e a do arqueiro
 * atira flecha no monstro mais perto a cada 2 s.
 */
public class GnomeStatueBlockEntity extends BlockEntity {
    private CompoundTag storedData = new CompoundTag();

    public GnomeStatueBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.GNOME_STATUE, pos, state);
    }

    public CompoundTag storedData() {
        return this.storedData;
    }

    public void setStoredData(CompoundTag tag) {
        this.storedData = tag;
        this.setChanged();
    }

    void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof GnomeStatueBlock statue)) return;
        long time = level.getGameTime();
        switch (statue.gnome) {
            case "healing_gnome" -> { if (time % 100L == 0L) grow(level, pos); }
            case "warrior_gnome" -> { if (time % 40L == 0L) strengthen(level, pos); }
            case "archer_gnome" -> { if (time % 40L == 0L) shoot(level, pos); }
            default -> { }
        }
    }

    /** Farinha de osso, sem chance de falhar, em tudo que cresce num raio de 4 (2 para cima e para baixo). */
    private static void grow(ServerLevel level, BlockPos pos) {
        RandomSource random = level.getRandom();
        for (BlockPos target : BlockPos.betweenClosed(pos.offset(-4, -2, -4), pos.offset(4, 2, 4))) {
            BlockState state = level.getBlockState(target);
            if (state.getBlock() instanceof BonemealableBlock plant && plant.isValidBonemealTarget(level, target, state, BonemealSource.INTERACTION)) {
                BlockPos at = target.immutable();
                plant.performBonemeal(level, random, at, level.getBlockState(at), BonemealSource.INTERACTION);
                level.levelEvent(net.minecraft.world.level.block.LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, at, 15);
            }
        }
    }

    /** Força I por 3 s a quem está a até 8 blocos (o efeito some se o jogador se afastar). */
    private static void strengthen(ServerLevel level, BlockPos pos) {
        for (Player player : level.getEntitiesOfClass(Player.class, new AABB(pos).inflate(8.0), EntitySelector.NO_SPECTATORS)) {
            player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 60, 0, true, false, true));
        }
    }

    /**
     * Flecha no monstro vivo mais perto, a até 12 blocos. Os bichos do mod que não eram monstros no original e os
     * domados ficam de fora, como no golem de ferro.
     */
    private static void shoot(ServerLevel level, BlockPos pos) {
        Vec3 center = Vec3.atCenterOf(pos);
        Monster target = level.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(12.0), monster -> monster.isAlive() && !Golems.spares(monster))
                .stream().min(Comparator.comparingDouble(monster -> monster.distanceToSqr(center))).orElse(null);
        if (target == null) return;
        double toX = target.getX() - center.x, toZ = target.getZ() - center.z;
        double flat = Math.sqrt(toX * toX + toZ * toZ);
        double dirX = flat > 1.0E-4 ? toX / flat : 0.0, dirZ = flat > 1.0E-4 ? toZ / flat : 0.0;
        double startX = center.x + dirX * 0.9, startY = center.y + 0.5, startZ = center.z + dirZ * 0.9;
        Arrow arrow = new Arrow(level, startX, startY, startZ, new ItemStack(Items.ARROW), null);
        double dx = target.getX() - startX, dy = target.getY(0.5) - startY, dz = target.getZ() - startZ;
        arrow.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.2, dz, 1.6F, 6.0F);
        level.playSound(null, pos, SoundEvents.ARROW_SHOOT, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.addFreshEntity(arrow);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("StoredData", CompoundTag.CODEC, this.storedData);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedData = input.read("StoredData", CompoundTag.CODEC).orElseGet(CompoundTag::new);
    }
}
