package app.carrules.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The car's driver profiles. The car numbers them 1 to 5 and gives each three sub profiles (1 to 3: seat,
 * mirror, HUD and mode settings). While the car loads another profile it reports 13 for about three seconds;
 * that is not a profile and is treated as "not known". Only numbers are used here, never names or faces.
 */
public final class Profiles {
    public static final int MAX_PROFILE = 5;
    public static final int MAX_SUB = 3;
    public static final String ANY = "Any";
    public static final String KEEP = "Keep";
    public static final String[] PROFILE_CHOICES = {"1", "2", "3", "4", "5"};
    public static final String[] SUB_CHOICES = {"1", "2", "3"};

    private Profiles() {}

    /** "Any" plus the numbers, for a trigger. */
    public static String[] withAny(String[] numbers) {
        List<String> all = new ArrayList<String>();
        all.add(ANY);
        all.addAll(Arrays.asList(numbers));
        return all.toArray(new String[0]);
    }

    /** "Keep" plus the numbers, for the action. */
    public static String[] withKeep(String[] numbers) {
        List<String> all = new ArrayList<String>();
        all.add(KEEP);
        all.addAll(Arrays.asList(numbers));
        return all.toArray(new String[0]);
    }

    public static boolean validProfile(Integer id) {
        return id != null && id >= 1 && id <= MAX_PROFILE;
    }

    public static boolean validSub(Integer pref) {
        return pref != null && pref >= 1 && pref <= MAX_SUB;
    }

    /** The number in a rule's text, or null for "Any", "Keep", empty and anything that is not a number. */
    public static Integer number(String text) {
        if (text == null) return null;
        String t = text.trim();
        if (t.isEmpty()) return null;
        try {
            return Integer.valueOf(Integer.parseInt(t));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** True if the rule's text asks for any profile (or says nothing). */
    public static boolean isAny(String text) {
        return text == null || text.trim().isEmpty() || text.trim().equalsIgnoreCase(ANY);
    }

    public interface Car {
        /** The profile number the car reports now (13 and other odd numbers while switching), or null. */
        Integer currentProfile() throws Exception;

        /** The sub profile number the car reports now, or null. */
        Integer currentSub() throws Exception;

        void login(int profile) throws Exception;

        void selectSub(int sub) throws Exception;
    }

    public interface Wait {
        void pause() throws InterruptedException;
    }

    /** How many times the profile is read after a switch; the car takes about three seconds. */
    static final int PROFILE_TRIES = 10;
    static final int SUB_TRIES = 4;

    /**
     * Switches the driver profile and/or the sub profile, only in P, and reads the car back. The profile is
     * switched first, because the car loads the new profile's own default sub profile. Throws if nothing
     * was asked or if the car did not end up as asked.
     */
    public static String set(Car car, Integer profile, Integer sub, GearState gear, Wait wait) throws Exception {
        if (profile == null && sub == null) throw new IllegalStateException("No profile or sub profile is chosen.");
        if (profile != null && !validProfile(profile)) throw new IllegalStateException("Profile number is not valid.");
        if (sub != null && !validSub(sub)) throw new IllegalStateException("Sub profile number is not valid.");
        if (gear != GearState.PARK) {
            throw new IllegalStateException("Not sent: the driver profile is only changed in P.");
        }
        Integer now = car.currentProfile();
        if (!validProfile(now)) throw new IllegalStateException("Not sent: the car does not say which profile is on.");
        List<String> said = new ArrayList<String>();
        if (profile != null) {
            if (profile.equals(now)) {
                said.add("profile " + profile + " already on");
            } else {
                car.login(profile);
                Integer after = null;
                for (int i = 0; i < PROFILE_TRIES; i++) {
                    wait.pause();
                    after = car.currentProfile();
                    if (profile.equals(after)) break;
                }
                if (!profile.equals(after)) {
                    throw new IllegalStateException("Profile DID NOT CHANGE (the car says "
                            + (validProfile(after) ? String.valueOf(after) : "switching or unknown") + ")");
                }
                // The car has just loaded that profile's own default sub profile.
                wait.pause();
                said.add("profile " + now + " to " + profile);
            }
        }
        if (sub != null) {
            Integer before = car.currentSub();
            if (sub.equals(before)) {
                said.add("sub profile " + sub + " already on");
            } else {
                car.selectSub(sub);
                Integer after = null;
                for (int i = 0; i < SUB_TRIES; i++) {
                    wait.pause();
                    after = car.currentSub();
                    if (sub.equals(after)) break;
                }
                if (!sub.equals(after)) {
                    throw new IllegalStateException("Sub profile DID NOT CHANGE (the car says "
                            + (validSub(after) ? String.valueOf(after) : "unknown") + ")");
                }
                said.add("sub profile " + (validSub(before) ? String.valueOf(before) : "?") + " to " + sub);
            }
        }
        StringBuilder text = new StringBuilder();
        for (String s : said) {
            if (text.length() > 0) text.append("; ");
            text.append(s);
        }
        return text.toString();
    }
}
