package app.carrules.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Steadies the car's driver profile readings. A reading counts once it has stayed the same for a moment, so
 * the "switching" number the car shows for about three seconds (13) never looks like a profile. The first
 * steady reading is only the starting point. Until a reading is steady (or while the car shows an odd
 * number) {@link #profile()} and {@link #sub()} answer null, so a rule's condition does not pass.
 */
public final class ProfileTracker {
    static final long STABLE_MS = 2000L;

    private Integer settledProfile;
    private Integer settledSub;
    private Integer pendingProfile;
    private Integer pendingSub;
    private long since;
    private Integer rawProfile;
    private Integer rawSub;

    /** Takes the car's latest numbers (null if unreadable); returns the events that happened, if any. */
    public List<TriggerEvent> update(Integer profile, Integer sub, long nowMs) {
        boolean valid = Profiles.validProfile(profile) && Profiles.validSub(sub);
        rawProfile = valid ? profile : null;
        rawSub = valid ? sub : null;
        if (!valid) {
            pendingProfile = null;
            pendingSub = null;
            return Collections.emptyList();
        }
        if (profile.equals(settledProfile) && sub.equals(settledSub)) {
            pendingProfile = null;
            pendingSub = null;
            return Collections.emptyList();
        }
        if (!profile.equals(pendingProfile) || !sub.equals(pendingSub)) {
            pendingProfile = profile;
            pendingSub = sub;
            since = nowMs;
            // The very first reading counts at once, as the starting point.
            if (settledProfile != null) return Collections.emptyList();
        } else if (nowMs - since < STABLE_MS) {
            return Collections.emptyList();
        }
        List<TriggerEvent> events = new ArrayList<TriggerEvent>();
        boolean first = settledProfile == null;
        if (!first && !profile.equals(settledProfile)) {
            events.add(TriggerEvent.profile(TriggerType.PROFILE_SWITCHED, String.valueOf(profile)));
        }
        if (!first && !sub.equals(settledSub)) {
            events.add(TriggerEvent.profile(TriggerType.SUBPROFILE_SELECTED, String.valueOf(sub)));
        }
        settledProfile = profile;
        settledSub = sub;
        pendingProfile = null;
        pendingSub = null;
        return events;
    }

    /** The driver profile now on, or null while it is not steady or not known. */
    public Integer profile() {
        return rawProfile != null && rawProfile.equals(settledProfile) ? settledProfile : null;
    }

    /** The sub profile now on, or null while it is not steady or not known. */
    public Integer sub() {
        return rawSub != null && rawSub.equals(settledSub) && rawProfile != null && rawProfile.equals(settledProfile)
                ? settledSub : null;
    }

    /** Forget everything, for example when the connection to the car was lost. */
    public void reset() {
        settledProfile = null;
        settledSub = null;
        pendingProfile = null;
        pendingSub = null;
        rawProfile = null;
        rawSub = null;
    }
}
