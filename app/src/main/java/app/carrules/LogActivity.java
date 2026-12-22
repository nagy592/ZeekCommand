package app.carrules;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import app.carrules.core.Seats;

/** Shows what the app knows about the device and the most recent rule activity (newest first). */
public class LogActivity extends Activity {
    private Palette p;
    private TextView deviceText;
    private TextView logText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("Activity log");
        p = Palette.of(this);
        Ui.window(this, p);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(p.bg);
        int pad = Ui.dp(this, 16);
        root.setPadding(pad, Ui.dp(this, 10), pad, Ui.dp(this, 10));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(this, "ACTIVITY LOG", 18, p.text, true);
        title.setLetterSpacing(0.08f);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(Ui.button(this, p, "REFRESH", Ui.OUTLINE, v -> refresh()));
        header.addView(spacer());
        header.addView(Ui.button(this, p, "CLEAR", Ui.DANGER, v -> {
            AppGraph.log(this).clear();
            refresh();
        }));
        header.addView(spacer());
        header.addView(Ui.button(this, p, "BACK", Ui.PRIMARY, v -> finish()));
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(0, Ui.dp(this, 12), 0, 0);

        LinearLayout deviceCard = Ui.card(this, p);
        deviceCard.addView(Ui.heading(this, p, "THIS HEAD UNIT"));
        deviceText = Ui.text(this, "", 13, p.text, false);
        deviceText.setPadding(0, Ui.dp(this, 8), 0, 0);
        deviceText.setLineSpacing(0, 1.2f);
        deviceCard.addView(deviceText);
        column.addView(deviceCard);

        LinearLayout logCard = Ui.card(this, p);
        logCard.addView(Ui.heading(this, p, "ACTIVITY, NEWEST FIRST"));
        logText = Ui.text(this, "", 12, p.text, false);
        logText.setTypeface(Typeface.MONOSPACE);
        logText.setTextIsSelectable(true);
        logText.setPadding(0, Ui.dp(this, 8), 0, 0);
        logText.setLineSpacing(0, 1.15f);
        logCard.addView(logText);
        column.addView(logCard);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(column);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    private android.view.View spacer() {
        android.view.View v = new android.view.View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 8), 1));
        return v;
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        boolean automotive = getPackageManager().hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE);
        StringBuilder sb = new StringBuilder();
        sb.append("Device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
        sb.append("Android: ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("Automotive system feature: ").append(automotive ? "yes" : "no").append('\n');
        sb.append("Service: ").append(AutomationService.isRunning() ? "running" : "stopped").append('\n');
        CarLink link = CarLink.get(this);
        sb.append("Car signals: ").append(link.present() ? "available" : "not available").append('\n');
        sb.append("Gear: ").append(link.gearState());
        Boolean seat = link.passengerSeated();
        sb.append("\nFront passenger: ").append(seat == null ? "unknown" : seat ? "seated" : "empty");
        for (String rear : new String[] {Seats.REAR_LEFT, Seats.REAR_MIDDLE, Seats.REAR_RIGHT}) {
            Boolean in = link.seatOccupied(rear);
            sb.append("\n").append(rear).append(": ").append(in == null ? "unknown" : in ? "seated" : "empty");
        }
        deviceText.setText(sb.toString());

        String log = AppGraph.log(this).readAll();
        if (log.isEmpty()) {
            logText.setText("(nothing yet)");
            return;
        }
        SpannableStringBuilder out = new SpannableStringBuilder();
        for (String line : log.split("\n")) {
            if (line.isEmpty()) continue;
            // Lines look like "2026-12-16 09:15:00  message".
            String stamp = line.length() >= 19 ? line.substring(11, 19) : "";
            String message = line.length() > 21 ? line.substring(21) : line;
            String tag;
            int colour;
            if (message.contains("FAILED")) {
                tag = "FAILED";
                colour = p.danger;
            } else if (message.contains(" skipped")) {
                tag = "SKIPPED";
                colour = p.warn;
            } else if (message.contains(" ran (")) {
                tag = "RAN";
                colour = p.accent;
            } else {
                tag = "EVENT";
                colour = p.muted;
            }
            int start = out.length();
            out.append(String.format("%-8s", tag));
            out.setSpan(new ForegroundColorSpan(colour), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            out.append(stamp).append("  ").append(message).append('\n');
        }
        logText.setText(out);
    }
}
