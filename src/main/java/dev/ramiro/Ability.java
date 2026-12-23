package dev.ramiro;

/** Cooldowns in ticks and reach in blocks. Tune here. */
public enum Ability {
    DISINTEGRATION(40, 32), SONIC_WHISTLE(60, 0), MATH_ELIMINATION(100, 32), SONIC_PUNCH(20, 6),
    SEISMIC_JUMP(100, 0), FLIGHT(10, 0), MATH_EXAM(100, 6);

    public final int cooldown;
    public final double reach;

    Ability(int cooldown, double reach) {
        this.cooldown = cooldown;
        this.reach = reach;
    }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    public String key() { return "item.ramiro.book_" + id(); }

    public static Ability byIndex(int i) {
        return i >= 0 && i < values().length ? values()[i] : null;
    }
}
