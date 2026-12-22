package app.carrules;

import android.app.Activity;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import app.carrules.core.GearState;

/**
 * Covers an editing screen whenever the gear is not P. What was already typed stays underneath and is
 * there again after shifting back. Rules keep running in the background; this only limits editing.
 */
final class ParkGate implements CarLink.Listener {
    private final Activity activity;
    private final CarLink link;
    private final LinearLayout cover;
    private final TextView title;
    private final TextView detail;
    /** What the screen is for: "edit" for the editing screens, "test" for the probe and the drive test. */
    private final String verb;

    /** Call after setContentView. */
    ParkGate(Activity activity, Palette p) {
        this(activity, p, "edit");
    }

    /** Call after setContentView. */
    ParkGate(Activity activity, Palette p, String verb) {
        this.verb = verb;
        this.activity = activity;
        this.link = CarLink.get(activity);
        cover = new LinearLayout(activity);
        cover.setOrientation(LinearLayout.VERTICAL);
        cover.setGravity(Gravity.CENTER);
        cover.setBackgroundColor(p.bg);
        cover.setClickable(true);
        cover.setFocusableInTouchMode(true);
        title = Ui.text(activity, "", 22, p.warn, true);
        title.setGravity(Gravity.CENTER);
        cover.addView(title);
        detail = Ui.text(activity, "", 14, p.muted, false);
        detail.setGravity(Gravity.CENTER);
        detail.setPadding(Ui.dp(activity, 24), Ui.dp(activity, 10), Ui.dp(activity, 24), Ui.dp(activity, 18));
        cover.addView(detail);
        cover.addView(Ui.button(activity, p, "TILES", Ui.PRIMARY, v -> activity.finish()),
                new LinearLayout.LayoutParams(Ui.dp(activity, 180), ViewGroup.LayoutParams.WRAP_CONTENT));
        cover.setVisibility(View.GONE);
        activity.addContentView(cover, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    static boolean allowed(Context context) {
        return CarLink.get(context).gearState().editingAllowed();
    }

    /** True if editing is fine now; otherwise says why not. */
    static boolean check(Context context) {
        return check(context, "edit");
    }

    /** True if the screen may open now; otherwise says why not ("edit", "test"). */
    static boolean check(Context context, String verb) {
        GearState state = CarLink.get(context).gearState();
        if (state.editingAllowed()) return true;
        Toast.makeText(context, state == GearState.UNKNOWN
                ? "Can't read the gear yet. Try again in a few seconds."
                : "Shift to P to " + verb + ".", Toast.LENGTH_SHORT).show();
        return false;
    }

    void start() {
        link.addListener(this);
        carChanged();
    }

    void stop() {
        link.removeListener(this);
    }

    @Override
    public void carChanged() {
        GearState state = link.gearState();
        if (state.editingAllowed()) {
            cover.setVisibility(View.GONE);
            return;
        }
        boolean unknown = state == GearState.UNKNOWN;
        boolean editing = verb.equals("edit");
        String what = editing ? "Editing" : "Testing";
        title.setText(unknown ? "CAN'T READ THE GEAR" : "SHIFT TO P TO " + verb.toUpperCase(java.util.Locale.ROOT));
        detail.setText(unknown
                ? what + " stays locked until the car reports the gear. Rules keep running."
                : what + " is only possible in Park. Rules keep running.");
        if (cover.getVisibility() != View.VISIBLE) {
            cover.setVisibility(View.VISIBLE);
            cover.bringToFront();
            InputMethodManager keyboard = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (keyboard != null) keyboard.hideSoftInputFromWindow(cover.getWindowToken(), 0);
            cover.requestFocus();
        }
    }
}
