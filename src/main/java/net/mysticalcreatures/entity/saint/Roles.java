package net.mysticalcreatures.entity.saint;

/** A pose de fundo das criaturas pequenas do Saint's Dragons: uma por vez, com a passagem de uma para a outra. */
public final class Roles {
    private String now = "idle", before = "idle";
    private int age = 100, blend = 1;

    /** Passa para esta pose em tantos ticks; a que já está continua. */
    public void play(String role, int blend) {
        this.age++;
        if (role.equals(this.now)) return;
        this.before = this.now;
        this.now = role;
        this.age = 0;
        this.blend = blend;
    }

    public String now() {
        return this.now;
    }

    public void look(SaintLook look, float partialTick) {
        look.role = this.now;
        look.before = this.before;
        look.blend = Math.min(1.0F, (this.age + partialTick) / this.blend);
        look.roleSeconds = (this.age + partialTick) / 20.0F;
    }
}
