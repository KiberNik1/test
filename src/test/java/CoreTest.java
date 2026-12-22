import dev.ninefold.core.*;
import static dev.ninefold.core.WeaponType.*;

public class CoreTest {
    static int passed, failed;
    static void check(boolean ok, String what) {
        if (ok) passed++; else { failed++; System.out.println("FAIL: " + what); }
    }
    public static void main(String[] args) {
        check(ClassType.values().length == 9, "nine classes");
        var used = java.util.EnumSet.noneOf(WeaponType.class);
        for (ClassType c : ClassType.values()) {
            check(c.health > 0 && c.speed > 0 && c.loadout.size() >= 3, c + " definition");
            used.addAll(c.loadout);
            check(ClassType.byId(c.ordinal()) == c, c + " id");
        }
        check(used.size() == WeaponType.values().length, "every weapon belongs to a class");
        for (WeaponType w : WeaponType.values()) {
            AmmoState a = new AmmoState(w);
            check(a.fire(), w + " fires when fresh");
            check(!a.fire() || w.interval == 0, w + " respects cooldown");
            if (w.clip > 0) {
                for (int i = 0; i < 10000 && a.clip > 0; i++) { a.tick(); a.fire(); }
                check(a.clip == 0 && !a.canFire(), w + " empties clip");
                check(a.startReload(), w + " starts reload");
                int before = a.reserve;
                for (int i = 0; i < 2000; i++) a.tick();
                check(a.clip == Math.min(w.clip, before), w + " reload fills clip");
                check(a.reserve == before - a.clip, w + " reload consumes reserve");
            }
        }
        AmmoState s = new AmmoState(SKYTUBE);
        s.fire(); s.startReload();
        for (int i = 0; i < 16; i++) s.tick();
        check(s.canFire(), "single-shell reload can be interrupted");
        check(Combat.isBackstab(0, 1, 0, 1), "backstab from behind");
        check(!Combat.isBackstab(0, 1, 0, -1), "no backstab from front");
        check(!Combat.isBackstab(0, 1, 1, 0), "no backstab from side");
        check(Combat.isHeadshot(1.6, 0, 1.8) && !Combat.isHeadshot(1.0, 0, 1.8), "headshot zone");
        check(Combat.sniperDamage(0, false, true) == 50, "unscoped has no headshot bonus");
        check(Combat.sniperDamage(66, true, false) == 150, "full charge body");
        check(Combat.sniperDamage(200, true, true) == 450, "full charge head");
        check(Combat.splash(90, 0, 3) == 90 && Combat.splash(90, 3, 3) == 0, "splash bounds");
        check(Combat.critChance(0) > 0 && Combat.critChance(100000) <= 0.12f, "crit chance bounds");
        double[] up = Movement.blastImpulse(0, 1, 0, 4, 1.1);
        check(up[1] > 0.8 && up[0] == 0, "rocket jump pushes up");
        check(Movement.blastImpulse(9, 0, 0, 4, 1)[0] == 0, "no impulse outside blast");
        double[] v = Movement.airAccelerate(0, 0.5, 1, 0, 0.08, 0.04);
        check(v[0] > 0 && v[1] == 0.5, "strafing adds sideways speed and keeps momentum");
        double[] f = Movement.airAccelerate(0, 0.5, 0, 1, 0.08, 0.04);
        check(f[1] == 0.5, "holding forward adds nothing above cap");
        Surge u = new Surge();
        check(!u.activate(), "surge needs full charge");
        for (int i = 0; i < 900; i++) u.heal(true);
        check(u.activate(), "surge activates when full");
        for (int i = 0; i < Surge.DURATION; i++) u.tick();
        check(u.active == 0 && u.charge == 0, "surge drains");
        check(BuildingKind.maxHealth(3) > BuildingKind.maxHealth(1), "upgrades add health");
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
