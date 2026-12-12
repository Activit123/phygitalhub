package ro.rorosoftware.phygitalhub.gamification;

/**
 * Niveluri din XP: nivelul N cere 50·N·(N−1) XP (1: 0, 2: 100, 3: 300, 4: 600, 5: 1.000...).
 * Fiecare nivel cere cu 100 XP mai mult decât precedentul.
 */
public final class Levels {

    private Levels() {
    }

    public static int levelFor(int xp) {
        int level = 1;
        while (xpForLevel(level + 1) <= xp) {
            level++;
        }
        return level;
    }

    public static int xpForLevel(int level) {
        return 50 * level * (level - 1);
    }

    public record LevelInfo(int level, int xp, int levelStartXp, int nextLevelXp) {
    }

    public static LevelInfo info(int xp) {
        int level = levelFor(xp);
        return new LevelInfo(level, xp, xpForLevel(level), xpForLevel(level + 1));
    }
}
