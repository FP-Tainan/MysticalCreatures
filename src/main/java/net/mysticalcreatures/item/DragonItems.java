package net.mysticalcreatures.item;

import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.Dragon;
import net.mysticalcreatures.entity.ice.DragonEgg;
import net.mysticalcreatures.entity.ice.Element;
import net.mysticalcreatures.entity.ice.IceMount;
import net.mysticalcreatures.entity.ice.Trophy;

/** Os itens de dragão que fazem alguma coisa: o ovo, a carne, a caveira, a trompa que o guarda e a flauta que o chama para baixo. */
final class DragonItems {
    private DragonItems() {}

    private static ChatFormatting color(Element element) {
        return switch (element) {
            case FIRE -> ChatFormatting.DARK_RED;
            case ICE -> ChatFormatting.BLUE;
            case LIGHTNING -> ChatFormatting.DARK_PURPLE;
        };
    }

    /** Posto no chão, vira o ovo que choca. */
    static final class Egg extends Item {
        private final int egg;

        Egg(int egg, Properties properties) {
            super(properties);
            this.egg = egg;
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            if (context.getLevel() instanceof ServerLevel level) {
                DragonEgg laid = DragonEgg.lay(level, Vec3.atBottomCenterOf(context.getClickedPos().relative(context.getClickedFace())), this.egg, context.getPlayer() == null ? null : context.getPlayer().getUUID());
                laid.setCustomName(context.getItemInHand().get(DataComponents.CUSTOM_NAME));
                context.getItemInHand().consume(1, context.getPlayer());
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            lines.accept(Component.translatable("tooltip.mysticalcreatures.dragon." + Element.ofEgg(this.egg).id + "_egg").withStyle(ChatFormatting.GRAY));
        }
    }

    /** A carne guarda um resto do sopro. */
    static final class Flesh extends Item {
        private final Element element;

        Flesh(Element element, Properties properties) {
            super(properties);
            this.element = element;
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
            if (level instanceof ServerLevel server) {
                switch (this.element) {
                    case FIRE -> eater.igniteForSeconds(5.0F);
                    case ICE -> eater.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 2));
                    case LIGHTNING -> {
                        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(server, EntitySpawnReason.TRIGGERED);
                        if (bolt != null) {
                            bolt.snapTo(eater.position());
                            server.addFreshEntity(bolt);
                        }
                    }
                }
            }
            return super.finishUsingItem(stack, level, eater);
        }
    }

    /** Posta no chão ou na parede; a de dragão guarda a idade dele, que é o tamanho dela. */
    static final class Skull extends Item {
        private final Trophy.Head head;

        Skull(Trophy.Head head, Properties properties) {
            super(properties);
            this.head = head;
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Direction face = context.getClickedFace();
            if (context.getLevel() instanceof ServerLevel level) {
                ItemStack stack = context.getItemInHand();
                Trophy trophy = Trophy.place(level, context.getClickedPos().relative(face), this.head, stack.getOrDefault(IceItems.DRAGON_AGE, 75), face == Direction.UP ? context.getRotation() : context.getHorizontalDirection().toYRot());
                trophy.setCustomName(stack.get(DataComponents.CUSTOM_NAME));
                stack.consume(1, context.getPlayer());
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            if (this.head.isDragon()) lines.accept(stage(stack.getOrDefault(IceItems.DRAGON_AGE, 75)));
        }
    }

    private static Component stage(int days) {
        return Component.translatable("tooltip.mysticalcreatures.dragon.stage", Dragon.stageAt(days), days).withStyle(ChatFormatting.GRAY);
    }

    /** Guarda o dragão do dono e o solta onde tocar o chão. */
    static final class Horn extends Item {
        Horn(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND || !(target instanceof Dragon dragon) || !dragon.isOwnedBy(player) || dragon.isCorpse() || stack.has(DataComponents.ENTITY_DATA)) return InteractionResult.PASS;
            if (!(player.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            dragon.ejectPassengers();
            TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            dragon.saveWithoutId(output);
            CompoundTag tag = output.buildResult();
            for (String key : List.of("Pos", "Motion", "Rotation", "OnGround", "fall_distance", "HurtTime")) tag.remove(key);
            ItemStack held = player.getItemInHand(hand);
            held.set(DataComponents.ENTITY_DATA, TypedEntityData.of(dragon.getType(), tag));
            held.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(dragon.element().id), List.of()));
            level.playSound(null, player.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.NEUTRAL, 3.0F, 0.75F);
            dragon.discard();
            return InteractionResult.SUCCESS_SERVER;
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            ItemStack stack = context.getItemInHand();
            TypedEntityData<net.minecraft.world.entity.EntityType<?>> kept = stack.get(DataComponents.ENTITY_DATA);
            if (context.getClickedFace() != Direction.UP || kept == null) return InteractionResult.PASS;
            if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            Entity freed = kept.type().create(level, EntitySpawnReason.TRIGGERED);
            if (freed == null) return InteractionResult.PASS;
            kept.loadInto(freed);
            BlockPos pos = context.getClickedPos();
            freed.snapTo(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 180.0F + context.getHorizontalDirection().toYRot(), 0.0F);
            if (level.addFreshEntity(freed)) {
                stack.remove(DataComponents.ENTITY_DATA);
                stack.remove(DataComponents.CUSTOM_MODEL_DATA);
            }
            return InteractionResult.SUCCESS_SERVER;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            TypedEntityData<net.minecraft.world.entity.EntityType<?>> kept = stack.get(DataComponents.ENTITY_DATA);
            if (kept == null) return;
            CompoundTag tag = kept.copyTagWithoutId();
            for (Element element : Element.values()) {
                if (element.dragon().type() == kept.type()) lines.accept(kept.type().getDescription().copy().withStyle(color(element)));
            }
            lines.accept(Component.translatable("tooltip.mysticalcreatures.dragon." + (tag.getBooleanOr("Female", false) ? "female" : "male")).withStyle(ChatFormatting.GRAY));
            lines.accept(stage(tag.getIntOr("Lived", 0) / Dragon.DAY));
        }
    }

    /** Quem voa e é do músico desce. */
    static final class Flute extends Item {
        private static final double REACH = 128.0;

        Flute(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            player.getCooldowns().addCooldown(player.getItemInHand(hand), 60);
            if (level instanceof ServerLevel server) {
                server.getEntitiesOfClass(IceMount.class, player.getBoundingBox().inflate(REACH, 256.0, REACH)).stream()
                        .sorted(Comparator.comparingDouble(player::distanceToSqr)).forEach(mount -> mount.heedFlute(player));
                SoundEvent tune = MysticalCreatures.sound("ice.dragonflute");
                if (tune != null) server.playSound(null, player.blockPosition(), tune, SoundSource.NEUTRAL, 1.0F, 1.75F);
            }
            return InteractionResult.SUCCESS;
        }
    }
}
