package net.mysticalcreatures.entity.mowz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.EarthItems;
import org.jspecify.annotations.Nullable;

/** A geomancia nas mãos do jogador, pela manopla do Escultor: erguer e socar rochas, subir numa coluna e nadar pela terra. */
public final class EarthPower {
    /** O que se deixa atravessar cavando. */
    public static final TagKey<Block> TUNNELABLE = TagKey.create(Registries.BLOCK, MysticalCreatures.id("geomancy_tunnelable"));
    /** O gasto por tick de cavar e o de subir na coluna. */
    static final int DIG_COST = 5, CLIMB_COST = 6;
    private static final int HOLE = 15;

    /** A rocha que cresce no chão enquanto o botão fica apertado. */
    private static final class Lift {
        final BlockPos pos;
        final BlockState state;
        int charge;
        Geomancy.Tier tier = Geomancy.Tier.SMALL;

        Lift(BlockPos pos, BlockState state) {
            this.pos = pos;
            this.state = state;
        }
    }

    private static final class Climb {
        final Vec3 foot;
        final BlockState state;
        int tick;
        @Nullable Pillar pillar;

        Climb(Vec3 foot, BlockState state) {
            this.foot = foot;
            this.state = state;
        }
    }

    /** O túnel corre igual nos dois lados: o jogador se move no cliente, e os blocos somem no servidor. */
    private static final class Tunnel {
        final InteractionHand hand;
        /** Os vãos abertos por ele, com a hora de cada um. */
        final Map<BlockPos, Long> holes = new HashMap<>();
        int tick, above, under;
        boolean inside;
        BlockState dug = Blocks.DIRT.defaultBlockState();

        Tunnel(InteractionHand hand) {
            this.hand = hand;
        }
    }

    private static final Map<Player, Lift> LIFTS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Player, Climb> CLIMBS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Player, Tunnel> TUNNELS = Collections.synchronizedMap(new WeakHashMap<>());

    private EarthPower() {}

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) tick(player);
        });
        // mexer nos blocos perto do Escultor é trapaça
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> cheat(player));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (player.getItemInHand(hand).getItem() instanceof BlockItem) cheat(player);
            return InteractionResult.PASS;
        });
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (player.getItemInHand(hand).is(Items.WATER_BUCKET)) cheat(player);
            return InteractionResult.PASS;
        });
        // a armadura geomante
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (taken <= 0.0F || !(entity.level() instanceof ServerLevel level)) return;
            if (entity instanceof Player player && robed(player)) throwUp(level, player);
            if (source.getEntity() instanceof Player player && player != entity && robed(player)) throwUp(level, player);
        });
        ServerEntityEvents.EQUIPMENT_CHANGE.register((entity, slot, before, after) -> {
            if (slot == EquipmentSlot.HEAD || slot == EquipmentSlot.MAINHAND) EarthItems.beads(entity);
            if (slot == EquipmentSlot.LEGS) EarthItems.belt(entity);
        });
    }

    private static void cheat(Player player) {
        if (player.level().isClientSide()) return;
        for (Sculptor sculptor : player.level().getEntitiesOfClass(Sculptor.class, player.getBoundingBox().inflate(Sculptor.RADIUS + 3, Sculptor.HEIGHT, Sculptor.RADIUS + 3))) sculptor.cheated();
    }

    // ---------------------------------------------------------------- quem pode

    private static @Nullable InteractionHand gloved(Player player) {
        return player.getMainHandItem().is(EarthItems.GAUNTLET) ? InteractionHand.MAIN_HAND : player.getOffhandItem().is(EarthItems.GAUNTLET) ? InteractionHand.OFF_HAND : null;
    }

    /** Está com a manopla numa das mãos. */
    public static boolean can(Player player) {
        return player.isAlive() && !player.isSpectator() && gloved(player) != null;
    }

    /** No meio de cavar ou de subir na coluna: a manopla não se recupera. */
    public static boolean busy(Player player) {
        return CLIMBS.containsKey(player) || TUNNELS.containsKey(player);
    }

    /** Ainda dá para gastar tanto dela? */
    private static boolean lasts(ItemStack stack, int cost) {
        return stack.is(EarthItems.GAUNTLET) && stack.getDamageValue() + cost < stack.getMaxDamage();
    }

    private static boolean spend(Player player, ItemStack stack, int cost) {
        if (!lasts(stack, cost)) return false;
        if (!player.level().isClientSide() && !player.hasInfiniteMaterials()) stack.setDamageValue(stack.getDamageValue() + cost);
        return true;
    }

    private static void sound(Player player, String event, float volume, float pitch) {
        SoundEvent sound = MysticalCreatures.sound("mowz." + event);
        if (sound != null) player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** Um tick de tudo o que este jogador faz com a terra; o cliente só chama para o dele. */
    public static void tick(Player player) {
        if (player instanceof ServerPlayer server) {
            Lift lift = LIFTS.get(player);
            if (lift != null && !lift(server, lift)) LIFTS.remove(player);
            Climb climb = CLIMBS.get(player);
            if (climb != null && !climb(server, climb)) {
                if (climb.pillar != null) climb.pillar.stop();
                CLIMBS.remove(player);
            }
        }
        Tunnel tunnel = TUNNELS.get(player);
        if (tunnel != null && !tunnel(player, tunnel)) TUNNELS.remove(player);
    }

    // ---------------------------------------------------------------- a rocha

    /** Começa a erguer a rocha deste bloco, se der. */
    public static boolean lift(Player player, BlockPos pos, Direction face) {
        Level level = player.level();
        BlockState state = level.getBlockState(pos);
        if (busy(player) || face == Direction.DOWN || !Geomancy.useable(state) || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) return false;
        if (player instanceof ServerPlayer) {
            if (LIFTS.containsKey(player)) return false;
            LIFTS.put(player, new Lift(pos.immutable(), state));
            sound(player, "geomancy.bouldercharge", 1.0F, 1.0F);
        }
        return true;
    }

    private static boolean lift(ServerPlayer player, Lift lift) {
        if (!can(player)) return false;
        ServerLevel level = player.level();
        Vec3 top = Vec3.atBottomCenterOf(lift.pos.above());
        int now = ++lift.charge;
        if (now > 2) player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 3, 0, false, false));
        double ring = 0.0;
        switch (now) {
            case 6 -> ring = 0.5;
            case 14 -> {
                lift.tier = Geomancy.Tier.MEDIUM;
                ring = 0.8;
            }
            case 22 -> {
                lift.tier = Geomancy.Tier.LARGE;
                ring = 1.2;
            }
            case 30 -> {
                lift.tier = Geomancy.Tier.HUGE;
                ring = 1.6;
            }
            case 45 -> {
                level.sendParticles(Puff.of(Puff.Sprite.RING, Boulder.GREEN, 0.0, 4.0, 20).alpha(0.7), player.getX(), player.getY(0.5), player.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
                sound(player, "geomancy.hitsmall", 1.0F, 1.0F);
            }
            default -> { }
        }
        if (ring > 0.0) level.sendParticles(Puff.of(Puff.Sprite.RING, Boulder.GREEN, ring, ring, 10).alpha(0.7).onGround(), top.x, top.y + 0.01, top.z, 1, 0.0, 0.0, 0.0, 0.0);
        double far = player.distanceToSqr(lift.pos.getX(), lift.pos.getY(), lift.pos.getZ());
        Geomancy.Tier next = Geomancy.Tier.values()[Math.min(lift.tier.ordinal() + 1, 4)];
        boolean held = player.isUsingItem() && player.getUseItem().is(EarthItems.GAUNTLET);
        // solta quando o botão sobe, quando ela já é a maior ou quando a próxima não cabe
        if (held && now < 50 && far <= 36.0 && level.noCollision(Boulder.size(next).makeBoundingBox(top.add(0.0, 1.0, 0.0)))) return true;
        if (!held && far >= 36.0) return false;
        Boulder boulder = Boulder.of(player, lift.state, lift.tier, top.add(0.0, 1.0, 0.0));
        if (boulder.fits(level)) level.addFreshEntity(boulder);
        player.swing(InteractionHand.MAIN_HAND, player.getMainHandItem().getAttackAnimation(), true);
        return false;
    }

    // ---------------------------------------------------------------- a coluna

    /** O pulo de quem está agachado com a manopla. */
    public static void jumped(LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player) || !player.isShiftKeyDown() || !can(player) || busy(player) || LIFTS.containsKey(player)) return;
        ItemStack glove = player.getItemInHand(gloved(player));
        if (!lasts(glove, CLIMB_COST)) return;
        ServerLevel level = player.level();
        Vec3 from = player.position();
        BlockHitResult hit = level.clip(new ClipContext(from, from.add(0.0, -12.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.MISS || hit.getDirection() != Direction.UP) return;
        BlockState state = level.getBlockState(hit.getBlockPos());
        if (!Geomancy.useable(state)) return;
        CLIMBS.put(player, new Climb(Vec3.atBottomCenterOf(hit.getBlockPos().above()), state));
        player.setDeltaMovement(player.getDeltaMovement().add(0.0, -2.0, 0.0));
        player.syncVelocity = true;
    }

    private static boolean climb(ServerPlayer player, Climb climb) {
        InteractionHand hand = gloved(player);
        if (hand == null || !player.isAlive() || !spend(player, player.getItemInHand(hand), CLIMB_COST)) return false;
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 3, 2, false, false));
        if (++climb.tick < 3) return true;
        if (climb.pillar == null) {
            climb.pillar = Pillar.of(player, climb.state, Geomancy.Tier.NONE, climb.foot);
            if (!player.level().getEntitiesOfClass(Pillar.class, climb.pillar.getBoundingBox().deflate(0.01)).isEmpty()) return false;
            player.level().addFreshEntity(climb.pillar);
            return true;
        }
        return player.isShiftKeyDown() && climb.tick <= 122 && !climb.pillar.isRemoved() && climb.pillar.getBoundingBox().inflate(0.0, 6.0, 0.0).intersects(player.getBoundingBox());
    }

    // ---------------------------------------------------------------- o túnel

    /** Salta e, com o olhar para baixo, mergulha no chão. */
    public static boolean dive(Player player, InteractionHand hand) {
        ItemStack glove = player.getItemInHand(hand);
        if (TUNNELS.containsKey(player)) return true;
        if (!lasts(glove, DIG_COST) || CLIMBS.containsKey(player) || LIFTS.containsKey(player)) return false;
        if (player.onGround()) player.push(0.0, 0.8, 0.0);
        TUNNELS.put(player, new Tunnel(hand));
        return true;
    }

    /** Está debaixo da terra agora. */
    public static boolean buried(Player player) {
        Tunnel tunnel = TUNNELS.get(player);
        return tunnel != null && tunnel.inside;
    }

    private static boolean inside(Player player, Tunnel tunnel) {
        long now = player.level().getGameTime();
        // o vão que já se fechou não conta mais
        tunnel.holes.entrySet().removeIf(hole -> now - hole.getValue() > HOLE && (now - hole.getValue() > 200 || !player.level().getBlockState(hole.getKey()).isAir()));
        AABB skin = player.getBoundingBox().inflate(0.3);
        return tunnel.holes.keySet().stream().anyMatch(pos -> skin.intersects(new AABB(pos)));
    }

    private static boolean tunnel(Player player, Tunnel tunnel) {
        ItemStack glove = player.getItemInHand(tunnel.hand);
        if (!player.isAlive() || player.isSpectator() || !glove.is(EarthItems.GAUNTLET)) return false;
        boolean using = player.isUsingItem() && player.getUseItem().is(EarthItems.GAUNTLET), was = tunnel.inside;
        // o servidor espera a notícia de que ele já saiu do chão
        if (tunnel.tick > (player.level().isClientSide() ? 1 : 5) && !tunnel.inside && (player.onGround() || player.isInWater() && !using)) return false;
        tunnel.tick++;
        player.getAbilities().flying = false;
        player.resetFallDistance();
        tunnel.inside = inside(player, tunnel);
        Vec3 look = player.getLookAngle();
        if (tunnel.inside) {
            tunnel.under++;
            boolean drives = using && spend(player, glove, DIG_COST);
            // sem forças, a terra o devolve para cima
            player.setDeltaMovement((drives ? look : look.multiply(0.3, 0.0, 0.3).add(0.0, 1.0, 0.0)).normalize().scale(0.3));
            if (player.level() instanceof ServerLevel level) {
                for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(2.0), other -> other != player && other.isAlive() && player.distanceTo(other) <= 2.0F + other.getBbWidth() / 2.0F)) other.hurtServer(level, player.damageSources().playerAttack(player), 3.0F);
                if (tunnel.under % 8 == 1) sound(player, "geomancy.rumble" + (1 + player.getRandom().nextInt(3)), 0.7F, 1.0F);
            }
        } else {
            tunnel.above++;
            Vec3 way = player.getDeltaMovement();
            player.setDeltaMovement(way.x, Math.max(way.y - 0.07, -1.3), way.z);
        }
        if (tunnel.inside && (was || look.y < 0.0) && tunnel.above > 5 || tunnel.tick > 1 && using && look.y < 0.0 && lasts(glove, DIG_COST)) dig(player, tunnel);
        if (tunnel.inside && !was) {
            tunnel.under = 0;
            if (!player.level().isClientSide()) sound(player, "geomancy.breakmedium" + new String[] {"", "2", "3"}[player.getRandom().nextInt(3)], 1.0F, 0.9F + player.getRandom().nextFloat() * 0.1F);
            ring(player);
        } else if (was && !tunnel.inside) {
            tunnel.above = 0;
            // sai da terra como uma flecha
            player.setDeltaMovement(tunnel.under > 10 ? player.getDeltaMovement().scale(10.0) : player.getDeltaMovement().multiply(3.0, 7.0, 3.0));
            ring(player);
            if (player.level() instanceof ServerLevel level) {
                sound(player, "geomancy.rockbreak", 1.0F, 0.9F + player.getRandom().nextFloat() * 0.1F);
                RandomSource random = player.getRandom();
                for (int i = 0; i < 6; i++) PopBlock.fling(level, player.position().add(0.0, 1.0, 0.0), tunnel.dug, new Vec3(random.nextFloat() * 0.8 - 0.4, 0.4 + random.nextFloat() * 0.8, random.nextFloat() * 0.8 - 0.4));
            }
        }
        return true;
    }

    private static void ring(Player player) {
        if (player.level() instanceof ServerLevel level) level.sendParticles(Puff.of(Puff.Sprite.RING, Boulder.GREEN, 1.0, 3.0, 10).onGround(), player.getX(), player.getY() + 0.02, player.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
    }

    /** Abre a terra em volta e no rumo dele, por três quartos de segundo. */
    private static void dig(Player player, Tunnel tunnel) {
        Level level = player.level();
        // no ar quem sabe a velocidade é o cliente
        Vec3 middle = player.position().add(0.0, player.getBbHeight() / 2.0F, 0.0), way = tunnel.inside ? player.getDeltaMovement() : player.getKnownMovement(), step = way.normalize();
        Set<BlockPos> open = new LinkedHashSet<>();
        for (int i = 0; i < way.length() * 4.0; i++) {
            for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(middle.x - 2.0), Mth.floor(middle.y - 2.0), Mth.floor(middle.z - 2.0), Mth.floor(middle.x + 2.0), Mth.floor(middle.y + 2.0), Mth.floor(middle.z + 2.0))) {
                if (Vec3.atCenterOf(pos).distanceToSqr(middle) > 4.0) continue;
                BlockPos to = BlockPos.containing(pos.getX() + 0.001 + step.x * i, pos.getY() + 0.001 + step.y * i, pos.getZ() + 0.001 + step.z * i);
                if (level.getBlockState(to).is(TUNNELABLE)) open.add(to);
            }
        }
        if (open.isEmpty()) return;
        List<BlockPos> blocks = new ArrayList<>(open);
        tunnel.dug = level.getBlockState(blocks.getLast());
        for (BlockPos pos : blocks) tunnel.holes.put(pos, level.getGameTime());
        if (level instanceof ServerLevel server) BlockSwap.swap(server, blocks, Blocks.AIR.defaultBlockState(), HOLE);
    }

    // ---------------------------------------------------------------- o manto

    private static boolean robed(Player player) {
        return player.getItemBySlot(EquipmentSlot.CHEST).is(EarthItems.ROBE);
    }

    /** Metade das vezes, uma pedra brota do chão por perto. */
    private static void throwUp(ServerLevel level, Player player) {
        RandomSource random = player.getRandom();
        if (random.nextFloat() > 0.5F) return;
        for (int i = 0; i < 10; i++) {
            double far = Math.sqrt(random.nextFloat()) * 10.0 + 3.0, angle = random.nextFloat() * Math.PI * 2.0;
            BlockPos.MutableBlockPos pos = BlockPos.containing(player.getX() + Math.cos(angle) * far, player.getY() + Mth.nextInt(random, 0, 15) * Mth.nextInt(random, -1, 1), player.getZ() + Math.sin(angle) * far).mutable();
            for (int j = 0; j < 10 && level.getBlockState(pos).canBeReplaced(); j++) pos.move(Direction.DOWN);
            for (int j = 0; j < 10 && !level.getBlockState(pos).canBeReplaced(); j++) pos.move(Direction.UP);
            pos.move(Direction.DOWN);
            BlockState state = level.getBlockState(pos);
            if (!Geomancy.useable(state)) continue;
            Boulder boulder = Boulder.of(player, state, Geomancy.Tier.SMALL, Vec3.atBottomCenterOf(pos.above(2)));
            if (!boulder.fits(level)) continue;
            level.addFreshEntity(boulder);
            return;
        }
    }
}
