package app.carrules;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.widget.EditText;
import android.text.InputType;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Settings: display mode, colour scheme, floating button, start on boot and the side menu.
 * Like all editing, this screen is only usable in P.
 */
public class SettingsActivity extends Activity {
    private static final String STATE_SCROLL = "scroll";
    // The first is "no own colour": the built-in green.
    static final int[] SWATCHES = {
        AppSettings.ACCENT_DEFAULT, 0xFFE5484D, 0xFFF97316, 0xFFFFD60A,
        0xFF22C55E, 0xFF3B82F6, 0xFF8B5CF6, 0xFFEC4899
    };
    static final String[] SWATCH_NAMES = {
        "Default green", "Red", "Orange", "Yellow", "Leaf green", "Blue", "Purple", "Pink"
    };

    private Palette p;
    private AppSettings settings;
    private RuleStore store;
    private ParkGate gate;
    private ScrollView scroll;
    private TextView buttonState;
    private TextView allowButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("Settings");
        p = Palette.of(this);
        Ui.window(this, p);
        settings = new AppSettings(this);
        store = new RuleStore(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(p.bg);
        int pad = Ui.dp(this, 16);
        root.setPadding(pad, Ui.dp(this, 10), pad, Ui.dp(this, 10));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(this, "SETTINGS", 18, p.text, true);
        title.setLetterSpacing(0.08f);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(Ui.button(this, p, "BACK", Ui.PRIMARY, v -> finish()));
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(0, Ui.dp(this, 12), 0, 0);
        column.addView(colourCard());
        column.addView(tileColourCard());
        column.addView(modeCard());
        column.addView(buttonCard());
        column.addView(bootCard());
        column.addView(wifiCard());
        column.addView(menuCard());
        column.addView(aboutCard());

        scroll = new ScrollView(this);
        scroll.addView(column);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        gate = new ParkGate(this, p);

        if (savedInstanceState != null) {
            final int y = savedInstanceState.getInt(STATE_SCROLL);
            scroll.post(() -> scroll.scrollTo(0, y));
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt(STATE_SCROLL, scroll.getScrollY());
    }

    @Override
    protected void onResume() {
        super.onResume();
        gate.start();
        showButtonState();
        // Coming back from the permission screen.
        AutomationService.refreshButton();
    }

    @Override
    protected void onPause() {
        gate.stop();
        super.onPause();
    }

    // ----- cards -----

    private View wifiCard() {
        LinearLayout card = Ui.card(this, p);
        card.addView(Ui.heading(this, p, "WI-FI NETWORKS"));

        final TextView now = Ui.text(this, "Internet now: " + HomeWifi.inUse(this), 13, p.text, true);
        now.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        card.addView(now);

        final LinearLayout saved = new LinearLayout(this);
        saved.setOrientation(LinearLayout.VERTICAL);
        card.addView(saved);

        final EditText name = Ui.field(this, p);
        name.setHint("Wi-Fi name, exactly as written");
        card.addView(name);

        final EditText password = Ui.field(this, p);
        password.setHint("Wi-Fi password");
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        card.addView(password);

        final TextView result = Ui.text(this, "", 12, p.muted, false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        row.addView(Ui.button(this, p, "ADD NETWORK", Ui.PRIMARY, v -> {
            String wanted = name.getText().toString().trim();
            String said = HomeWifi.save(this, wanted, password.getText().toString());
            result.setText(said);
            now.setText("Internet now: " + HomeWifi.inUse(this));
            AppGraph.log(this).log("Saved Wi-Fi: " + said);
            // Empty the boxes for the next one, but keep what was typed if it was not taken.
            if (HomeWifi.names(this).contains(wanted)) {
                name.setText("");
                password.setText("");
                listNetworks(saved, result);
            }
        }));
        card.addView(row);
        card.addView(result);
        card.addView(help("For a head unit that forgets Wi-Fi passwords. Add home, work and others one at a "
                + "time. Passwords stay inside this app on the car."));
        listNetworks(saved, result);
        return card;
    }

    private void listNetworks(LinearLayout saved, TextView result) {
        saved.removeAllViews();
        for (String network : HomeWifi.names(this)) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(0, 0, 0, Ui.dp(this, 8));
            line.addView(Ui.text(this, network, 15, p.text, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            line.addView(Ui.button(this, p, "REMOVE", Ui.OUTLINE, v -> {
                result.setText(HomeWifi.remove(this, network));
                listNetworks(saved, result);
            }));
            saved.addView(line);
        }
    }

    private View colourCard() {
        LinearLayout card = Ui.card(this, p);
        card.addView(Ui.heading(this, p, "COLOUR SCHEME"));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 10), 0, 0);

        LinearLayout swatches = new LinearLayout(this);
        swatches.setOrientation(LinearLayout.VERTICAL);
        LinearLayout line = null;
        for (int i = 0; i < SWATCHES.length; i++) {
            if (i % 4 == 0) {
                line = new LinearLayout(this);
                line.setOrientation(LinearLayout.HORIZONTAL);
                swatches.addView(line);
            }
            line.addView(swatch(SWATCHES[i], SWATCH_NAMES[i]));
        }
        row.addView(swatches);

        int shown = settings.accent() == AppSettings.ACCENT_DEFAULT ? p.accent : settings.accent();
        final View preview = new View(this);
        preview.setBackground(dot(shown, false));
        ColourWheel wheel = new ColourWheel(this, shown, (colour, done) -> {
            preview.setBackground(dot(colour, false));
            if (done) choose(colour);
        });
        LinearLayout.LayoutParams wheelParams = new LinearLayout.LayoutParams(Ui.dp(this, 160), Ui.dp(this, 160));
        wheelParams.leftMargin = Ui.dp(this, 24);
        row.addView(wheel, wheelParams);
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
        previewParams.leftMargin = Ui.dp(this, 16);
        row.addView(preview, previewParams);
        card.addView(row);

        card.addView(help("Sets the colour of the tiles that are on, and of buttons and highlights. "
                + "Tap a dot, or touch the wheel and lift your finger."));
        return card;
    }

    private View swatch(final int colour, String name) {
        boolean selected = settings.accent() == colour;
        View view = new View(this);
        int fill = colour != AppSettings.ACCENT_DEFAULT ? colour : p.dark ? 0xFF3DD6C6 : 0xFF0B7A70;
        view.setBackground(dot(fill, selected));
        view.setContentDescription(name + (selected ? ", selected" : ""));
        view.setOnClickListener(v -> choose(colour));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 52));
        lp.setMargins(0, 0, Ui.dp(this, 10), Ui.dp(this, 10));
        view.setLayoutParams(lp);
        return view;
    }

    private GradientDrawable dot(int fill, boolean selected) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(fill);
        d.setStroke(Ui.dp(this, selected ? 4 : 1), selected ? p.text : p.line2);
        return d;
    }

    private void choose(int colour) {
        settings.setAccent(colour);
        AutomationService.refreshButton();
        recreate();
    }

    private View modeCard() {
        LinearLayout card = Ui.card(this, p);
        card.addView(Ui.heading(this, p, "DISPLAY MODE"));
        String current = settings.scheme();
        int selected = AppSettings.LIGHT.equals(current) ? 1 : AppSettings.DARK.equals(current) ? 2 : 0;
        addChoice(card, new String[] {"AUTO", "LIGHT", "DARK"}, selected, index -> {
            settings.setScheme(index == 1 ? AppSettings.LIGHT : index == 2 ? AppSettings.DARK : AppSettings.AUTO);
            AutomationService.refreshButton();
            recreate();
        });
        card.addView(help("AUTO follows the system dark or light setting."));
        return card;
    }

    private View buttonCard() {
        LinearLayout card = Ui.card(this, p);
        card.addView(Ui.heading(this, p, "FLOATING BUTTON"));
        addChoice(card, new String[] {"ON", "OFF"}, settings.buttonEnabled() ? 0 : 1, index -> {
            settings.setButtonEnabled(index == 0);
            if (index == 0) {
                // The button is drawn by the service, so switching it on also starts the service.
                AutomationService.setStoppedByUser(this, false);
                if (!AutomationService.isRunning()) {
                    startForegroundService(new Intent(this, AutomationService.class));
                }
                KeepAliveJob.schedule(this);
            }
            AutomationService.refreshButton();
            showButtonState();
        });

        buttonState = help("");
        card.addView(buttonState);
        allowButton = Ui.button(this, p, "ALLOW \"DISPLAY OVER OTHER APPS\"", Ui.PRIMARY, v -> askForOverlay());
        LinearLayout.LayoutParams allowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        allowParams.topMargin = Ui.dp(this, 8);
        card.addView(allowButton, allowParams);

        TextView label = Ui.text(this, "TRANSPARENCY", 13, p.text, true);
        label.setPadding(0, Ui.dp(this, 12), 0, 0);
        card.addView(label);
        addChoice(card, new String[] {"0%", "20%", "40%", "60%", "80%"}, settings.buttonTransparency() / 20, index -> {
            settings.setButtonTransparency(index * 20);
            AutomationService.refreshButton();
        });
        card.addView(help("Tap the button to open ZeekCommand. Drag it to move it."));
        return card;
    }

    private void showButtonState() {
        boolean permitted = FloatingButton.permitted(this);
        if (!settings.buttonEnabled()) {
            buttonState.setText("The button is off.");
        } else if (!permitted) {
            buttonState.setText("Android needs your permission before the button can appear.");
        } else {
            buttonState.setText("The button stays on screen while the service is running.");
        }
        allowButton.setVisibility(settings.buttonEnabled() && !permitted ? View.VISIBLE : View.GONE);
    }

    private void askForOverlay() {
        Intent direct = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
        Intent list = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
        for (Intent intent : new Intent[] {direct, list}) {
            try {
                startActivity(intent);
                return;
            } catch (ActivityNotFoundException | SecurityException ignored) {
                // Try the next one.
            }
        }
        Toast.makeText(this, "This head unit has no screen for that permission. Switch it on the same way "
                + "you did for Zeekr Shortcut.", Toast.LENGTH_LONG).show();
    }

    private View tileColourCard() {
        LinearLayout card = Ui.card(this, p);
        card.addView(Ui.heading(this, p, "TILE COLOURS"));
        addChoice(card, new String[] {"ON", "OFF"}, settings.tileColoursEnabled() ? 0 : 1,
                index -> settings.setTileColoursEnabled(index == 0));
        card.addView(help("When ON, each rule can have its own tile colour, picked in the rule editor. "
                + "When OFF, every tile uses the colour scheme above (picked colours are kept for later)."));
        return card;
    }

    private View bootCard() {
        LinearLayout card = Ui.card(this, p);
        card.addView(Ui.heading(this, p, "START WITH THE HEAD UNIT"));
        addChoice(card, new String[] {"ON", "OFF"}, store.autostart() ? 0 : 1, index -> {
            store.setAutostart(index == 0);
            KeepAliveJob.schedule(this);
        });
        card.addView(help("When ON, the service and the floating button come back by themselves after a restart."));
        return card;
    }

    private View menuCard() {
        LinearLayout card = Ui.card(this, p);
        card.addView(Ui.heading(this, p, "SIDE MENU"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 8), 0, 0);
        TextView label = Ui.text(this, "HIDE AFTER", 13, p.text, true);
        row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(new Ui.Stepper(this, p, settings.menuSeconds(), AppSettings.MENU_MIN, AppSettings.MENU_MAX,
                " s", value -> settings.setMenuSeconds(value)));
        card.addView(row);
        card.addView(help("Swipe in from the left edge of the screen, or tap the small tab, to open the menu. "
                + "It hides itself again after this many seconds without a touch."));
        return card;
    }

    private View aboutCard() {
        LinearLayout card = Ui.card(this, p);
        card.addView(Ui.heading(this, p, "ABOUT"));
        card.addView(help("ZeekCommand v0.1.2 Beta\nUnofficial, personal-use software. Rules and settings stay on this device."));
        return card;
    }

    private void addChoice(LinearLayout card, String[] labels, int selected, Ui.Segmented.OnChange onChange) {
        Ui.Segmented choice = new Ui.Segmented(this, p, labels, selected, onChange);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        card.addView(choice, lp);
    }

    private TextView help(String text) {
        TextView view = Ui.text(this, text, 12, p.muted, false);
        view.setPadding(0, Ui.dp(this, 8), 0, 0);
        return view;
    }
}
