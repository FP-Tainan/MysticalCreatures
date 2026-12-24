package net.mysticalcreatures.entity.saint;

import java.util.Locale;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;

/** As oito raças de dragão do Saint's Dragons e as medidas em que uma difere da outra. */
public enum Breed {
    ATROXIIA(baby(30, 0.3F).tame(60, 0.2F, null, 0.0F).ride(0.12F, 0.43F).jump(1.15).egg(24000).gear()
            .seat(0.8, 4.5, 0.3, 7.2, 0.3, 7.2, 0.7, 4.5, 0.8, 4.5, 0.8, 4.5, 0.8, 4.5).mouth(4.8, 3.0, 4.2, 7.4, 4.2, 6.6, 4.6, 3.3, 4.8, 3.0, 4.8, 3.0, 4.8, 3.0)),
    CINDERVANE(baby(40, 0.5F).tame(0, 0.25F, Items.CHICKEN, 0.33F).ride(0.18F, 0.45F).fly(0.6F).egg(12000).gear().seats(2)
            .seat(0.7, 0.8, 0.6, 0.8, 0.7, 0.8, 0.6, 0.9, 0.4, 1.1, 0.6, 0.9, 0.7, 0.8).mouth(8.0, 1.7, 7.0, 2.6, 2.0, 0.3, 8.0, 0.7, 6.0, 4.4, 8.2, 0.5, 8.0, 1.7)),
    IGNIVORUS(baby(90, 0.55F).tame(150, 0.143F, Items.BEEF, 0.2F).ride(0.25F, 0.55F).fly(0.55F).egg(36000)
            .seat(12.2, 5.0, 9.3, 12.6, 5.6, 7.2, 12.2, 9.8, 9.8, 13.4, 13.1, 5.2, 8.1, 14.0).mouth(14.6, 2.9, 11.4, 10.2, 6.4, 6.2, 15.6, 8.2, 12.2, 10.6, 16.4, 3.2, 10.1, 11.6)),
    NULLJAW(baby(20, 0.5F).tame(0, 0.25F, null, 0.0F).ride(0.2F, 0.32F).fly(0.4F).egg(18000)
            .seat(0.35, -1.1, 0.35, -1.1, 0.35, -1.1, 0.35, -1.1, 0.35, -1.1, 0.35, -1.1, 0.35, -1.1).mouth(3.4, 0.8, 3.4, 0.8, 3.4, 0.8, 3.4, 0.8, 3.4, 0.8, 3.4, 0.8, 3.4, 0.8)),
    RAEVYX(baby(60, 0.45F).tame(60, 0.2F, null, 0.0F).ride(0.2F, 0.35F).fly(0.6F).egg(18000)
            .seat(3.3, 2.5, 2.4, 4.1, 3.1, 1.6, 2.9, 4.8, 2.1, 5.3, 3.1, 2.4, 3.3, 2.5).mouth(7.2, 1.2, 6.8, 3.6, 6.0, 0.5, 7.2, 4.4, 6.4, 5.5, 7.4, 1.6, 7.2, 1.2)),
    STEGONAUT(baby(50, 0.65F).tame(0, 1.0F, null, 0.0F).ride(0.1F, 0.25F).jump(0.75).egg(30000).gear()
            .seat(2.0, 1.8, 1.5, 1.7, 2.0, 1.6, 1.5, 2.4, 2.0, 1.8, 2.0, 1.8, 2.0, 1.8).mouth(3.8, 0.9, 3.8, 1.3, 3.8, 0.5, 3.8, 2.0, 3.8, 0.9, 3.8, 0.9, 3.8, 0.9)),
    VARASUCHUS(baby(80, 0.5F).tame(0, 0.167F, Items.TROPICAL_FISH, 0.25F).ride(0.15F, 0.3F).jump(1.0).swim(0.55F).egg(24000).fierce()
            .seat(3.5, 2.6, 2.5, 5.2, 3.3, 1.4, 3.3, 2.7, 3.5, 2.6, 3.5, 2.6, 2.7, 6.1).mouth(6.4, 1.7, 5.8, 4.6, 6.4, 0.7, 6.4, 2.1, 6.4, 1.7, 6.4, 1.7, 6.0, 5.6)),
    VOLITANS(baby(60, 0.55F).tame(60, 0.2F, null, 0.0F).ride(0.24F, 0.34F).fly(0.5F).swim(0.6F).egg(18000).fierce()
            .seat(3.1, 2.4, 2.1, 4.1, 2.9, 2.0, 2.9, 2.8, 1.3, 5.3, 2.9, 2.8, 3.1, 2.4).mouth(5.6, 1.4, 5.2, 3.8, 5.0, 1.2, 5.7, 2.1, 4.6, 5.0, 5.7, 2.1, 5.6, 1.4));

    /** Quanto o filhote cresce a cada refeição, em ticks. */
    public static final int GROWTH = 2400;
    public final String id = this.name().toLowerCase(Locale.ROOT);
    /** O que ela come, e com que se amansa. */
    public final TagKey<Item> food = TagKey.create(Registries.ITEM, MysticalCreatures.id("food_" + this.id));
    public final float babySize, walk, run, wing, fin, chance, treatChance;
    public final int babyHealth, stunHealth, hatch, seats;
    public final double jump;
    /** Leva sela e baú; as outras se montam em pelo. */
    public final boolean gear;
    /** Ataca gente e bicho por conta própria enquanto é selvagem. */
    public final boolean fierce;
    private final @Nullable Item treat;
    private final double[] seat, mouth;

    Breed(Traits traits) {
        this.babyHealth = traits.babyHealth;
        this.babySize = traits.babySize;
        this.stunHealth = traits.stunHealth;
        this.chance = traits.chance;
        this.treat = traits.treat;
        this.treatChance = traits.treatChance;
        this.walk = traits.walk;
        this.run = traits.run;
        this.wing = traits.wing;
        this.fin = traits.fin;
        this.jump = traits.jump;
        this.hatch = traits.hatch;
        this.gear = traits.gear;
        this.fierce = traits.fierce;
        this.seats = traits.seats;
        this.seat = traits.seat;
        this.mouth = traits.mouth;
    }

    public static Breed of(Kind.Ice species) {
        return valueOf(species.name());
    }

    public boolean flies() {
        return this.wing > 0.0F;
    }

    public boolean swims() {
        return this.fin > 0.0F;
    }

    /** O ovo do Nulljaw não existe: o filhote dele nasce pronto. */
    public boolean laysEggs() {
        return this != NULLJAW;
    }

    float chanceWith(ItemStack food) {
        return this.treat != null && food.is(this.treat) ? this.treatChance : this.chance;
    }

    /** Onde fica a sela, em blocos à frente e acima dos pés, na mistura de poses do momento. */
    Vec3 seat(float[] poses) {
        return blend(this.seat, poses);
    }

    Vec3 mouth(float[] poses) {
        return blend(this.mouth, poses);
    }

    private static Vec3 blend(double[] places, float[] poses) {
        double front = 0.0, up = 0.0, sum = 0.0;
        for (int i = 0; i < poses.length; i++) {
            if (poses[i] <= 0.0F) continue;
            int at = SaintPose.at(i).stance.ordinal() * 2;
            front += places[at] * poses[i];
            up += places[at + 1] * poses[i];
            sum += poses[i];
        }
        return sum <= 0.0 ? new Vec3(0.0, places[1], places[0]) : new Vec3(0.0, up / sum, front / sum);
    }

    private static Traits baby(int health, float size) {
        Traits traits = new Traits();
        traits.babyHealth = health;
        traits.babySize = size;
        return traits;
    }

    /** A ficha em que cada raça preenche só o que tem. */
    private static final class Traits {
        private float babySize, walk, run, wing, fin, chance, treatChance;
        private int babyHealth, stunHealth, hatch, seats = 1;
        private double jump;
        private boolean gear, fierce;
        private @Nullable Item treat;
        private double[] seat = {}, mouth = {};

        /** Com quanta vida ela cai atordoada (0 = se amansa de pé), a chance por refeição e o petisco que a aumenta. */
        Traits tame(int stunHealth, float chance, @Nullable Item treat, float treatChance) {
            this.stunHealth = stunHealth;
            this.chance = chance;
            this.treat = treat;
            this.treatChance = treatChance;
            return this;
        }

        Traits ride(float walk, float run) {
            this.walk = walk;
            this.run = run;
            return this;
        }

        Traits fly(float speed) {
            this.wing = speed;
            return this;
        }

        Traits swim(float speed) {
            this.fin = speed;
            return this;
        }

        Traits jump(double strength) {
            this.jump = strength;
            return this;
        }

        Traits egg(int ticks) {
            this.hatch = ticks;
            return this;
        }

        Traits seats(int seats) {
            this.seats = seats;
            return this;
        }

        Traits gear() {
            this.gear = true;
            return this;
        }

        Traits fierce() {
            this.fierce = true;
            return this;
        }

        Traits seat(double... places) {
            this.seat = places;
            return this;
        }

        Traits mouth(double... places) {
            this.mouth = places;
            return this;
        }
    }
}
