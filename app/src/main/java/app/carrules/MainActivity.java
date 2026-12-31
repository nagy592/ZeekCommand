package app.carrules;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Space;
import android.widget.TextView;
import android.widget.Toast;
import app.carrules.core.ActionType;
import app.carrules.core.ConditionType;
import app.carrules.core.PassengerClimate;
import app.carrules.core.Rule;
import app.carrules.core.TileSlots;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The main screen: nothing but rule tiles, 20 to a page. The side menu stays hidden until you swipe
 * in from the left edge (or tap the small tab) and hides itself again after a few seconds.
 */
public class MainActivity extends Activity implements CarLink.Listener {
    private static final int COLUMNS = 5;
    private static final int ROWS = 4;
    private static final int PER_PAGE = COLUMNS * ROWS;

    private RuleStore store;
    /** Where each tile sits: slot number (page * PER_PAGE + cell) to rule id. */
    private java.util.TreeMap<Integer, String> layout = new java.util.TreeMap<Integer, String>();
    /** The tile being dragged, the slot it came from, and whether it has been over another slot yet. */
    private String draggingId;
    private int dragOrigin = -1;
    private boolean dragMoved;
    /** Redraws the tiles when a rule's action turns rules on or off while this screen is showing. */
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener rulesChanged = (prefs, key) -> {
        if (RuleStore.isRulesKey(key)) refresh();
    };
    private AppSettings settings;
    private Palette p;
    private String look;

    private FrameLayout root;
    private FrameLayout gridHost;
    private LinearLayout noteBar;
    private LinearLayout dots;
    private View scrim;
    private ScrollView menu;
    private TextView editButton;
    private TextView serviceText;
    private View serviceDot;
    private int menuWidth;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable hideMenuTask = new Runnable() {
        @Override
        public void run() {
            closeMenu();
        }
    };

    private final Runnable refreshServiceTask = new Runnable() {
        @Override
        public void run() {
            updateService();
        }
    };

    private final List<Rule> rules = new ArrayList<Rule>();
    private boolean menuOpen;
    private boolean edit;
    private int page;
    private boolean tracking;
    private float downX;
    private float downY;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new RuleStore(this);
        settings = new AppSettings(this);
        p = Palette.of(this);
        look = settings.scheme() + settings.accent();
        setTitle("ZeekCommand");
        Ui.window(this, p);

        root = new FrameLayout(this);
        root.setBackgroundColor(p.bg);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        gridHost = new FrameLayout(this);
        gridHost.setPadding(Ui.dp(this, 24), Ui.dp(this, 8), Ui.dp(this, 26), Ui.dp(this, 2));
        content.addView(gridHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        noteBar = new LinearLayout(this);
        noteBar.setOrientation(LinearLayout.HORIZONTAL);
        noteBar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteParams.setMargins(Ui.dp(this, 24), Ui.dp(this, 2), Ui.dp(this, 26), Ui.dp(this, 8));
        content.addView(noteBar, noteParams);

        root.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        dots = new LinearLayout(this);
        dots.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams dotsParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        root.addView(dots, dotsParams);

        root.addView(buildEdgeTab());

        scrim = new View(this);
        scrim.setBackgroundColor(0x66000000);
        scrim.setVisibility(View.GONE);
        scrim.setOnClickListener(v -> closeMenu());
        root.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        menuWidth = Math.min(Ui.dp(this, 260), screenWidth * 45 / 100);
        menu = buildMenu();
        menu.setVisibility(View.GONE);
        root.addView(menu, new FrameLayout.LayoutParams(
                menuWidth, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.LEFT));

        setContentView(root);
        requestNotificationPermission();
        AutomationService.ensureRunning(this, false);
        KeepAliveJob.schedule(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        edit = false;
        // The colours may have been changed on the settings screen.
        if (!look.equals(settings.scheme() + settings.accent())) {
            recreate();
            return;
        }
        CarLink.get(this).addListener(this);
        store.listen(rulesChanged);
        refresh();
        AutomationService.refreshButton();
        // A service started a moment ago reports "running" shortly after.
        handler.postDelayed(refreshServiceTask, 800);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(hideMenuTask);
        handler.removeCallbacks(refreshServiceTask);
        CarLink.get(this).removeListener(this);
        store.unlisten(rulesChanged);
        super.onPause();
    }

    @Override
    public void carChanged() {
        if (edit && !ParkGate.allowed(this)) {
            edit = false;
            refresh();
        }
    }

    // ----- building the screen -----

    private void refresh() {
        rules.clear();
        rules.addAll(store.load());
        List<String> ids = new ArrayList<String>();
        for (Rule r : rules) ids.add(r.id);
        layout = TileSlots.layout(ids, TileSlots.decode(slotPrefs().getString("slots", "")));
        int pages = pageCount();
        if (page >= pages) page = pages - 1;
        if (page < 0) page = 0;
        buildGrid();
        buildNote();
        buildDots();
        editButton.setText(edit ? "EXIT EDIT" : "EDIT");
        updateService();
    }

    private int pageCount() {
        return TileSlots.pages(layout, PER_PAGE);
    }

    private void buildGrid() {
        gridHost.removeAllViews();
        if (rules.isEmpty()) {
            TextView empty = Ui.text(this, "NO RULES YET\nSwipe in from the left edge and tap NEW", 16, p.muted, true);
            empty.setGravity(Gravity.CENTER);
            gridHost.addView(empty, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            return;
        }

        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        int first = page * PER_PAGE;
        int gap = Ui.dp(this, 3);
        for (int r = 0; r < ROWS; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < COLUMNS; c++) {
                int slot = first + r * COLUMNS + c;
                Rule here = ruleById(layout.get(slot));
                View cell = here != null ? tileFor(here, slot) : new View(this);
                cell.setOnDragListener(dropTarget(slot, here == null));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                lp.setMargins(gap, 0, gap, 0);
                row.addView(cell, lp);
            }
            rows.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        gridHost.addView(rows, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private Rule ruleById(String id) {
        if (id == null) return null;
        for (Rule r : rules) {
            if (r.id.equals(id)) return r;
        }
        return null;
    }

    private android.content.SharedPreferences slotPrefs() {
        return getSharedPreferences("tile_layout", MODE_PRIVATE);
    }

    /**
     * Every cell of the grid, empty or not, takes a dragged tile. Dropped on another cell it moves there (two
     * tiles swap); let go where it started without having moved, it does what holding it used to do.
     */
    private View.OnDragListener dropTarget(final int slot, final boolean empty) {
        return (v, event) -> {
            switch (event.getAction()) {
                case DragEvent.ACTION_DRAG_STARTED:
                    if (draggingId == null) return false;
                    if (empty) v.setBackground(Ui.box(this, 0x00000000, p.line, 1f, 10));
                    return true;
                case DragEvent.ACTION_DRAG_ENTERED:
                    if (slot != dragOrigin) dragMoved = true;
                    if (empty) v.setBackground(Ui.box(this, 0x00000000, p.accent, 2f, 10));
                    v.setAlpha(slot == dragOrigin ? 0.3f : 0.6f);
                    return true;
                case DragEvent.ACTION_DRAG_EXITED:
                    v.setAlpha(slot == dragOrigin ? 0.3f : 1f);
                    if (empty) v.setBackground(Ui.box(this, 0x00000000, p.line, 1f, 10));
                    return true;
                case DragEvent.ACTION_DROP:
                    finishDrop(slot);
                    return true;
                case DragEvent.ACTION_DRAG_ENDED:
                    if (draggingId != null) {
                        // Let go outside the grid: nothing changes.
                        draggingId = null;
                        handler.post(this::refresh);
                    }
                    return true;
                default:
                    return true;
            }
        };
    }

    private void finishDrop(int slot) {
        String id = draggingId;
        draggingId = null;
        Rule rule = ruleById(id);
        if (rule != null && slot == dragOrigin && !dragMoved) {
            handler.post(this::refresh);
            if (rule.action == ActionType.PASSENGER_CLIMATE) {
                showClimateQuickMenu(rule);
            } else {
                openEditor(rule.id);
            }
            return;
        }
        if (rule != null && slot != dragOrigin) {
            slotPrefs().edit().putString("slots", TileSlots.encode(TileSlots.move(layout, id, slot))).apply();
        }
        handler.post(this::refresh);
    }

    private View tileFor(final Rule rule, final int slot) {
        int conditionCount = (rule.condition != ConditionType.ALWAYS ? 1 : 0) + rule.extras.size();
        TileView tile = new TileView(this, p,
                Words.actionIcon(rule.action),
                Words.isAutoName(rule.name) ? Words.triggerLine(rule) : rule.name,
                rule.enabled,
                conditionCount,
                edit,
                settings.tileColoursEnabled() ? settings.tileColour(rule.id) : 0);
        tile.setOnClickListener(v -> {
            if (edit) {
                if (ParkGate.check(this)) openEditor(rule.id);
            } else {
                rule.enabled = !rule.enabled;
                store.upsert(rule);
                AutomationService.rulesChanged();
                buildGrid();
            }
        });
        tile.setOnLongClickListener(v -> {
            if (!ParkGate.check(this)) return true;
            // Hold, then drag to any cell to move the tile; let go without moving to edit it (see dropTarget).
            draggingId = rule.id;
            dragOrigin = slot;
            dragMoved = false;
            boolean started = v.startDragAndDrop(android.content.ClipData.newPlainText("tile", rule.id),
                    new View.DragShadowBuilder(v), rule.id, 0);
            if (!started) {
                draggingId = null;
                if (rule.action == ActionType.PASSENGER_CLIMATE) {
                    showClimateQuickMenu(rule);
                } else {
                    openEditor(rule.id);
                }
                return true;
            }
            v.setAlpha(0.3f);
            return true;
        });
        return tile;
    }

    /** Long-press on a climate tile: a quick way to either save the car's current settings into this
     * rule without opening the editor, or jump straight into editing just this one rule. */
    private void showClimateQuickMenu(final Rule rule) {
        String title = Words.isAutoName(rule.name) ? Words.triggerLine(rule) : rule.name;
        new AlertDialog.Builder(this, AppPicker.dialogTheme(p))
                .setTitle(title)
                .setItems(new String[] {"SAVE CURRENT CLIMATE", "EDIT RULE"}, (d, which) -> {
                    if (which == 0) {
                        quickSaveClimate(rule);
                    } else if (ParkGate.check(this)) {
                        openEditor(rule.id);
                    }
                })
                .show();
    }

    /** Reads the car's current climate settings for this rule's zone and saves them into the rule,
     * without opening the editor. Mirrors ParamForm's "SAVE CURRENT" button. */
    private void quickSaveClimate(final Rule rule) {
        final PassengerClimate.Part part = PassengerClimate.Part.from(rule.actionParams.get("who"));
        Toast.makeText(this, "Reading the car\u2026", Toast.LENGTH_SHORT).show();
        CarLink.get(this).readClimate(part, read -> {
            if (read == null || read.isEmpty()) {
                Toast.makeText(this, "The car did not answer.", Toast.LENGTH_SHORT).show();
                return;
            }
            String saved = rule.actionParams.get("saved");
            String encoded = PassengerClimate.encode(PassengerClimate.merge(
                    PassengerClimate.decode(saved == null ? "" : saved), read, part));
            rule.actionParams.put("saved", encoded);
            store.upsert(rule);
            AutomationService.rulesChanged();
            AppGraph.log(this).log(part.label + " climate saved from tile: "
                    + PassengerClimate.describe(read, part).replace("\n", "; "));
            String label = Words.isAutoName(rule.name) ? Words.triggerLine(rule) : rule.name;
            Toast.makeText(this, "Saved the current " + part.label.toLowerCase(Locale.ROOT)
                    + " climate to \u201c" + label + "\u201d.", Toast.LENGTH_SHORT).show();
        });
    }

    private void buildNote() {
        noteBar.removeAllViews();
        if (edit) {
            noteBar.setOnClickListener(null);
            noteBar.setClickable(false);
            noteBar.setBackground(Ui.box(this, p.bg, p.warn, 1.5f, 10));
            noteBar.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
            TextView label = Ui.text(this, "EDIT MODE  ·  TAP A TILE TO CHANGE IT", 12, p.warn, true);
            label.setLetterSpacing(0.05f);
            noteBar.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView cancel = Ui.button(this, p, "CANCEL", Ui.WARN, v -> {
                edit = false;
                refresh();
            });
            cancel.setMinHeight(Ui.dp(this, 34));
            noteBar.addView(cancel);
            return;
        }

        noteBar.setBackground(Ui.box(this, p.panel, p.line, 1f, 10));
        noteBar.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        SpannableStringBuilder sb = new SpannableStringBuilder();
        if (!new VehicleSignals(this).available()) {
            String locked = "PARK · DRIVE · PARKED";
            sb.append(locked);
            sb.setSpan(new ForegroundColorSpan(p.warn), 0, locked.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new StyleSpan(Typeface.BOLD), 0, locked.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.append(" unlock once the car's own signals can be read. ");
        }
        sb.append("Tap a tile to switch it on or off, or press and hold it for more: drag to move it, or let go to open its options.");
        int pages = pageCount();
        if (pages > 1) {
            sb.append(page < pages - 1 ? " Swipe down for the next page." : " Swipe up to go back.");
        }
        boolean askForButton = settings.buttonEnabled() && !FloatingButton.permitted(this);
        if (askForButton) {
            sb.clear();
            sb.append("Floating button: tap here to allow \"Display over other apps\".");
            sb.setSpan(new ForegroundColorSpan(p.accent), 0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            noteBar.setOnClickListener(v -> {
                if (ParkGate.check(this)) startActivity(new Intent(this, SettingsActivity.class));
            });
        } else {
            noteBar.setOnClickListener(null);
            noteBar.setClickable(false);
        }
        TextView note = Ui.text(this, "", askForButton ? 13 : 11, p.muted, false);
        note.setText(sb);
        note.setMaxLines(2);
        noteBar.addView(note, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    }

    private void buildDots() {
        dots.removeAllViews();
        int pages = pageCount();
        dots.setVisibility(pages > 1 ? View.VISIBLE : View.GONE);
        for (int i = 0; i < pages; i++) {
            final int target = i;
            boolean active = i == page;
            FrameLayout cell = new FrameLayout(this);
            View pill = new View(this);
            GradientDrawable shape = Ui.box(this, active ? p.accent : p.line2, 0, 0, 4);
            pill.setBackground(shape);
            cell.addView(pill, new FrameLayout.LayoutParams(Ui.dp(this, 8), Ui.dp(this, active ? 22 : 8), Gravity.CENTER));
            cell.setOnClickListener(v -> goPage(target));
            dots.addView(cell, new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, active ? 36 : 22)));
        }
    }

    private View buildEdgeTab() {
        FrameLayout tab = new FrameLayout(this);
        float r = Ui.dp(this, 10);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(p.panel);
        shape.setStroke(Math.max(1, Ui.dp(this, 1)), p.line2);
        shape.setCornerRadii(new float[] {0, 0, r, r, r, r, 0, 0});
        tab.setBackground(shape);
        tab.setContentDescription("Open menu");
        IconView chevron = new IconView(this, Icons.CHEVRON, p.muted);
        tab.addView(chevron, new FrameLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18), Gravity.CENTER));
        tab.setOnClickListener(v -> openMenu());
        tab.setLayoutParams(new FrameLayout.LayoutParams(
                Ui.dp(this, 22), Ui.dp(this, 90), Gravity.LEFT | Gravity.CENTER_VERTICAL));
        return tab;
    }

    private ScrollView buildMenu() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(Ui.box(this, p.side, p.line, 1f, 0));
        scroll.setFillViewport(true);
        scroll.setClickable(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 14);
        col.setPadding(pad, pad, pad, pad);
        scroll.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView brand = Ui.text(this, "ZeekCommand", 17, p.accent, true);
        brand.setLetterSpacing(0.1f);
        col.addView(brand);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = Ui.dp(this, 12);
        TextView newButton = Ui.button(this, p, "NEW", Ui.PRIMARY, v -> {
            closeMenu();
            if (ParkGate.check(this)) openEditor(null);
        });
        editButton = Ui.button(this, p, "EDIT", Ui.OUTLINE, v -> {
            closeMenu();
            if (!edit && !ParkGate.check(this)) return;
            edit = !edit;
            refresh();
        });
        LinearLayout.LayoutParams left = Ui.weight(1f);
        left.rightMargin = Ui.dp(this, 4);
        LinearLayout.LayoutParams right = Ui.weight(1f);
        right.leftMargin = Ui.dp(this, 4);
        actions.addView(newButton, left);
        actions.addView(editButton, right);
        col.addView(actions, actionsParams);

        col.addView(navRow(Icons.SLIDERS, "RULES", true, v -> closeMenu()));
        col.addView(navRow(Icons.LIST, "LOG", false, v -> {
            closeMenu();
            startActivity(new Intent(this, LogActivity.class));
        }));
        col.addView(navRow(Icons.GEAR, "SETTINGS", false, v -> {
            closeMenu();
            if (ParkGate.check(this)) startActivity(new Intent(this, SettingsActivity.class));
        }));

        TextView colourHeading = Ui.heading(this, p, "DISPLAY MODE");
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headingParams.topMargin = Ui.dp(this, 16);
        headingParams.bottomMargin = Ui.dp(this, 6);
        col.addView(colourHeading, headingParams);
        String current = settings.scheme();
        int selected = AppSettings.LIGHT.equals(current) ? 1 : AppSettings.DARK.equals(current) ? 2 : 0;
        col.addView(new Ui.Segmented(this, p, new String[] {"AUTO", "LIGHT", "DARK"}, selected, index -> {
            settings.setScheme(index == 1 ? AppSettings.LIGHT : index == 2 ? AppSettings.DARK : AppSettings.AUTO);
            recreate();
        }));

        col.addView(navRow(Icons.SLIDERS, "COLOUR SCHEME", false, v -> {
            closeMenu();
            if (ParkGate.check(this)) startActivity(new Intent(this, SettingsActivity.class));
        }));

        LinearLayout service = new LinearLayout(this);
        service.setOrientation(LinearLayout.HORIZONTAL);
        service.setGravity(Gravity.CENTER_VERTICAL);
        service.setOnClickListener(v -> toggleService());
        service.setContentDescription("Start or stop the automation service");
        serviceDot = new View(this);
        serviceText = Ui.text(this, "", 12, p.muted, true);
        serviceText.setLetterSpacing(0.05f);
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(Ui.dp(this, 10), Ui.dp(this, 10));
        dotParams.rightMargin = Ui.dp(this, 8);
        service.addView(serviceDot, dotParams);
        service.addView(serviceText);
        LinearLayout.LayoutParams serviceParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        serviceParams.topMargin = Ui.dp(this, 10);
        col.addView(service, serviceParams);

        // Any touch inside the menu keeps it open a little longer.
        scroll.setOnTouchListener((v, event) -> {
            armMenu();
            return false;
        });
        return scroll;
    }

    private View navRow(String icon, String label, boolean current, View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        if (current) row.setBackground(Ui.box(this, p.selected, p.selected, 0, 10));
        IconView iconView = new IconView(this, icon, current ? p.accent : p.muted);
        row.addView(iconView, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
        TextView text = Ui.text(this, label, 14, current ? p.text : p.muted, true);
        text.setLetterSpacing(0.05f);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.leftMargin = Ui.dp(this, 12);
        row.addView(text, tp);
        row.setOnClickListener(listener);
        Ui.pressable(row);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46));
        lp.topMargin = Ui.dp(this, 4);
        row.setLayoutParams(lp);
        return row;
    }

    // ----- side menu -----

    private void openMenu() {
        if (menuOpen) return;
        menuOpen = true;
        scrim.setAlpha(0f);
        scrim.setVisibility(View.VISIBLE);
        scrim.animate().alpha(1f).setDuration(160).start();
        menu.setVisibility(View.VISIBLE);
        menu.setTranslationX(-menuWidth);
        menu.animate().translationX(0f).setDuration(180).start();
        armMenu();
    }

    private void closeMenu() {
        handler.removeCallbacks(hideMenuTask);
        if (!menuOpen) return;
        menuOpen = false;
        scrim.animate().alpha(0f).setDuration(140).withEndAction(new Runnable() {
            @Override
            public void run() {
                if (!menuOpen) scrim.setVisibility(View.GONE);
            }
        }).start();
        menu.animate().translationX(-menuWidth).setDuration(160).withEndAction(new Runnable() {
            @Override
            public void run() {
                if (!menuOpen) menu.setVisibility(View.GONE);
            }
        }).start();
    }

    /** Restarts the countdown that hides the menu again. */
    private void armMenu() {
        handler.removeCallbacks(hideMenuTask);
        if (menuOpen) handler.postDelayed(hideMenuTask, settings.menuSeconds() * 1000L);
    }

    // ----- paging and swipes -----

    private void goPage(int target) {
        int pages = pageCount();
        if (target < 0 || target >= pages || target == page) return;
        page = target;
        buildGrid();
        buildNote();
        buildDots();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (menuOpen) {
            int action = ev.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_UP) armMenu();
            return super.dispatchTouchEvent(ev);
        }
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                tracking = true;
                downX = ev.getRawX();
                downY = ev.getRawY();
                break;
            case MotionEvent.ACTION_UP:
                if (tracking) {
                    tracking = false;
                    if (handleSwipe(ev.getRawX() - downX, ev.getRawY() - downY)) {
                        // A swipe must not also count as a tap on the tile underneath.
                        MotionEvent cancel = MotionEvent.obtain(ev);
                        cancel.setAction(MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(cancel);
                        cancel.recycle();
                        return true;
                    }
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                tracking = false;
                break;
            default:
                break;
        }
        return super.dispatchTouchEvent(ev);
    }

    private boolean handleSwipe(float dx, float dy) {
        int w = root.getWidth();
        int h = root.getHeight();
        if (w == 0 || h == 0) return false;
        boolean horizontal = Math.abs(dx) > 1.5f * Math.abs(dy);
        boolean vertical = Math.abs(dy) > 1.5f * Math.abs(dx);
        if (downX < w * 0.15f && dx > w * 0.07f && horizontal) {
            openMenu();
            return true;
        }
        if (Math.abs(dy) > h * 0.12f && vertical) {
            goPage(dy > 0 ? page + 1 : page - 1);
            return true;
        }
        return false;
    }

    @Override
    public void onBackPressed() {
        if (menuOpen) {
            closeMenu();
        } else if (edit) {
            edit = false;
            refresh();
        } else {
            super.onBackPressed();
        }
    }

    // ----- actions -----

    private void openEditor(String ruleId) {
        Intent intent = new Intent(this, RuleEditorActivity.class);
        if (ruleId != null) intent.putExtra(RuleEditorActivity.EXTRA_RULE_ID, ruleId);
        startActivity(intent);
    }

    private void updateService() {
        boolean running = AutomationService.isRunning();
        serviceText.setText(running ? "SERVICE RUNNING" : "SERVICE STOPPED · TAP TO START");
        serviceText.setTextColor(running ? p.text : p.muted);
        serviceDot.setBackground(Ui.box(this, running ? p.accent : p.line2, 0, 0, 5));
    }

    private void toggleService() {
        Intent intent = new Intent(this, AutomationService.class);
        if (AutomationService.isRunning()) {
            AutomationService.setStoppedByUser(this, true);
            stopService(intent);
        } else {
            AutomationService.setStoppedByUser(this, false);
            startForegroundService(intent);
        }
        KeepAliveJob.schedule(this);
        // The service flips its state a moment after the call returns.
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                updateService();
            }
        }, 600);
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }
}
