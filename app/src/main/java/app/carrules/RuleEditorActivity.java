package app.carrules;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Space;
import android.widget.TextView;
import android.widget.Toast;
import app.carrules.core.ActionType;
import app.carrules.core.Availability;
import app.carrules.core.ConditionType;
import app.carrules.core.DriveMode;
import app.carrules.core.ExtraCondition;
import app.carrules.core.Menu;
import app.carrules.core.Seats;
import app.carrules.core.ParamDef;
import app.carrules.core.PassengerClimate;
import app.carrules.core.Places;
import app.carrules.core.Ports;
import app.carrules.core.Rule;
import app.carrules.core.RuleValidator;
import app.carrules.core.TriggerType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Create or edit one rule on one screen: 1 Trigger, 2 Condition, 3 Action. Each step is a set of keyword
 * tiles; the fields underneath change with the choice. SAVE and CANCEL return to the tile screen.
 */
public class RuleEditorActivity extends Activity {
    static final String EXTRA_RULE_ID = "rule_id";

    private interface OnPick {
        void picked(Object value);
    }

    private static final class Option {
        final Object value;
        final String icon;
        final String label;
        final boolean locked;
        /** True for a tile that opens a second step; it is only marked once that step has an answer. */
        final boolean opensDialog;

        Option(Object value, String icon, String label, boolean locked) {
            this(value, icon, label, locked, false);
        }

        Option(Object value, String icon, String label, boolean locked, boolean opensDialog) {
            this.value = value;
            this.icon = icon;
            this.label = label;
            this.locked = locked;
            this.opensDialog = opensDialog;
        }
    }

    /** The ONLY IF tile for doors and lock; it stands for the four door and lock conditions. */
    private static final Object DOORS_TILE = new Object();
    /** The ONLY IF tile for windows; it stands for the two window conditions. */
    private static final Object WINDOWS_TILE = new Object();
    /** The ONLY IF tile for the passenger; it stands for "passenger in" and "passenger out". */
    private static final Object PASSENGER_TILE = new Object();
    /** The ONLY IF tile for charge-port auto-unlock; it stands for the on and off conditions. */
    private static final Object AUTO_UNLOCK_TILE = new Object();

    private static final TriggerType[] DOOR_TRIGGERS = {TriggerType.DOOR_OPENED, TriggerType.DOOR_CLOSED,
            TriggerType.CAR_LOCKED, TriggerType.CAR_UNLOCKED};
    private static final ConditionType[] DOOR_CONDITIONS = {ConditionType.DOOR_IS_OPEN, ConditionType.DOOR_IS_CLOSED,
            ConditionType.CAR_IS_LOCKED, ConditionType.CAR_IS_UNLOCKED};
    private static final TriggerType[] WINDOW_TRIGGERS = {TriggerType.WINDOW_OPENED, TriggerType.WINDOW_CLOSED};
    private static final ConditionType[] WINDOW_CONDITIONS = {ConditionType.WINDOW_IS_OPEN,
            ConditionType.WINDOW_IS_CLOSED};
    private static final int MAX_EXTRAS = 5;

    private static boolean isDoorCondition(ConditionType c) {
        return c == ConditionType.DOOR_IS_OPEN || c == ConditionType.DOOR_IS_CLOSED
                || c == ConditionType.CAR_IS_LOCKED || c == ConditionType.CAR_IS_UNLOCKED;
    }

    private static boolean isPassengerCondition(ConditionType c) {
        return c == ConditionType.PASSENGER_IN || c == ConditionType.PASSENGER_OUT;
    }

    private static boolean isAutoUnlockCondition(ConditionType c) {
        return c == ConditionType.CHARGE_UNLOCK_ON || c == ConditionType.CHARGE_UNLOCK_OFF;
    }

    /** Called when the auto-unlock tile's second step has an answer: on or off. */
    private interface AutoUnlockDone {
        void done(ConditionType state);
    }

    /** The auto-unlock tile's second step: just on or off. */
    private void openAutoUnlock(final AutoUnlockDone done) {
        String[] labels = {"On", "Off"};
        String[] icons = {Icons.LOCK_AUTO, Icons.LOCK_AUTO};
        choose("AUTO-UNLOCK", icons, labels, -1, which ->
                done.done((Integer) which == 0 ? ConditionType.CHARGE_UNLOCK_ON : ConditionType.CHARGE_UNLOCK_OFF));
    }

    /** Called when the passenger has been chosen: in (true) or out, and the seat's name. */
    private interface PassengerDone {
        void done(boolean in, String seat);
    }

    private static Map<String, String> seatParams(String seat) {
        Map<String, String> keep = new LinkedHashMap<String, String>();
        keep.put("seat", seat);
        return keep;
    }

    /**
     * The passenger, in two steps like the doors: which seat, then in or out. For the WHEN step the second
     * step reads "gets in" and "gets out"; for ONLY IF it reads "is in" and "is out".
     */
    private void openPassenger(final boolean trigger, final PassengerDone done) {
        final String[] seats = Seats.ALL;
        String[] seatLabels = {"Front", "Rear left", "Rear middle", "Rear right"};
        String[] seatIcons = new String[seats.length];
        java.util.Arrays.fill(seatIcons, Words.conditionIcon(ConditionType.PASSENGER_IN));
        String now = trigger ? triggerForm.read().get("seat") : conditionForm.read().get("seat");
        int selectedSeat = -1;
        for (int i = 0; i < seats.length; i++) {
            if (seats[i].equalsIgnoreCase(Seats.normalise(now))
                    && (trigger ? Menu.When.of(currentTrigger) == Menu.When.PASSENGER
                    : isPassengerCondition(currentCondition))) {
                selectedSeat = i;
            }
        }
        choose("PASSENGER", seatIcons, seatLabels, selectedSeat, which -> {
            final String seat = seats[(Integer) which];
            String[] labels = trigger ? new String[] {"Gets in", "Gets out"} : new String[] {"Is in", "Is out"};
            String[] icons = {Words.conditionIcon(ConditionType.PASSENGER_IN),
                    Words.conditionIcon(ConditionType.PASSENGER_OUT)};
            choose(seatLabels[(Integer) which].toUpperCase(Locale.ROOT) + " PASSENGER", icons, labels, -1,
                    state -> done.done((Integer) state == 0, seat));
        });
    }

    private static boolean isWindowCondition(ConditionType c) {
        return c == ConditionType.WINDOW_IS_OPEN || c == ConditionType.WINDOW_IS_CLOSED;
    }

    /** One further ONLY IF on screen: its type, its fields and the row that holds them. */
    private static final class ExtraRow {
        ConditionType type;
        ParamForm form;
        LinearLayout view;
    }

    private final List<ExtraRow> extraRows = new ArrayList<ExtraRow>();
    private LinearLayout extrasBox;

    /** Called when the second step of doors or windows has an answer: which of the types, and the fields. */
    private interface OpeningDone {
        void done(int index, Map<String, String> params);
    }

    private final List<PickView> conditionTiles = new ArrayList<PickView>();
    private final List<Option> conditionOptionList = new ArrayList<Option>();
    private TextView conditionPicked;

    private Ports.Signals signals;
    private ParkGate gate;

    private Palette p;
    private RuleStore store;
    private AppSettings appSettings;
    /** The colour picked for this rule's tile (ACCENT_DEFAULT: the scheme's). */
    private int tileColour = AppSettings.ACCENT_DEFAULT;
    private Rule rule;
    private boolean isNew;

    private EditText nameEdit;
    private Ui.Stepper delay;
    private LinearLayout triggerBox;
    private LinearLayout conditionBox;
    private LinearLayout actionBox;
    private ParamForm triggerForm;
    private ParamForm conditionForm;
    private ParamForm actionForm;
    // The ELSE of a "parked at a saved place" rule.
    private LinearLayout elseSection;
    private LinearLayout elseBox;
    private TextView elseToggle;
    private ParamForm elseForm;
    private boolean elseOn;
    private ActionType elseFor;
    private TriggerType currentTrigger;
    private ConditionType currentCondition;
    private ActionType currentAction;
    private String driveMode;
    private PassengerClimate.Part climatePart;
    private final List<PickView> whenTiles = new ArrayList<PickView>();
    private final List<PickView> thenTiles = new ArrayList<PickView>();
    private TextView whenPicked;
    private TextView thenPicked;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        p = Palette.of(this);
        Ui.window(this, p);
        signals = new VehicleSignals(this);
        store = new RuleStore(this);
        appSettings = new AppSettings(this);
        String id = getIntent().getStringExtra(EXTRA_RULE_ID);
        rule = id == null ? null : store.find(id);
        isNew = rule == null;
        if (isNew) {
            rule = Rule.create("");
            rule.trigger = TriggerType.SCREEN_ON;
        }
        setTitle(isNew ? "New rule" : "Edit rule");
        tileColour = appSettings.tileColour(rule.id);

        currentTrigger = rule.trigger;
        currentCondition = rule.condition;
        currentAction = rule.action;
        String savedMode = rule.action == ActionType.SET_DRIVE_MODE ? rule.actionParams.get("mode") : null;
        driveMode = savedMode == null ? ActionType.SET_DRIVE_MODE.params()[0].defaultValue : savedMode;

        climatePart = PassengerClimate.Part.from(
                rule.action == ActionType.PASSENGER_CLIMATE ? rule.actionParams.get("who") : null);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(p.bg);
        int pad = Ui.dp(this, 12);
        root.setPadding(pad, Ui.dp(this, 8), pad, Ui.dp(this, 8));

        // Name
        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading = Ui.heading(this, p, isNew ? "NEW RULE" : "EDIT RULE");
        nameRow.addView(heading);
        nameEdit = Ui.field(this, p);
        nameEdit.setHint("Name (optional)");
        nameEdit.setText(rule.name);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nameParams.leftMargin = Ui.dp(this, 12);
        nameRow.addView(nameEdit, nameParams);
        LinearLayout.LayoutParams nameRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nameRowParams.bottomMargin = Ui.dp(this, 8);
        root.addView(nameRow, nameRowParams);
        if (appSettings.tileColoursEnabled()) root.addView(tileColourRow());

        // The three steps
        List<Option> conditionOptions = new ArrayList<Option>();
        for (ConditionType c : ConditionType.values()) {
            if (isDoorCondition(c) || isWindowCondition(c) || isPassengerCondition(c)
                    || isAutoUnlockCondition(c)) continue;
            boolean usable = Availability.condition(c, signals) || c == rule.condition;
            conditionOptions.add(new Option(c, Words.conditionIcon(c), Words.condition(c), !usable));
        }
        boolean doorsUsable = Availability.condition(ConditionType.DOOR_IS_OPEN, signals)
                || isDoorCondition(rule.condition);
        conditionOptions.add(new Option(DOORS_TILE, Icons.LOCK, "DOORS", !doorsUsable, true));
        boolean windowsUsable = Availability.condition(ConditionType.WINDOW_IS_OPEN, signals)
                || isWindowCondition(rule.condition);
        conditionOptions.add(new Option(WINDOWS_TILE, Icons.LOCK, "WINDOWS", !windowsUsable, true));
        boolean passengerUsable = Availability.condition(ConditionType.PASSENGER_IN, signals)
                || isPassengerCondition(rule.condition);
        conditionOptions.add(new Option(PASSENGER_TILE, Words.conditionIcon(ConditionType.PASSENGER_IN),
                "PASSENGER", !passengerUsable, true));
        boolean autoUnlockUsable = Availability.condition(ConditionType.CHARGE_UNLOCK_ON, signals)
                || isAutoUnlockCondition(rule.condition);
        conditionOptions.add(new Option(AUTO_UNLOCK_TILE, Icons.LOCK_AUTO, "AUTO-UNLOCK", !autoUnlockUsable, true));
        triggerBox = paramsBox();
        conditionBox = paramsBox();
        conditionPicked = pickedLine();
        LinearLayout conditionHolder = new LinearLayout(this);
        conditionHolder.setOrientation(LinearLayout.VERTICAL);
        conditionHolder.addView(conditionPicked);
        conditionHolder.addView(conditionBox);
        extrasBox = new LinearLayout(this);
        extrasBox.setOrientation(LinearLayout.VERTICAL);
        conditionHolder.addView(extrasBox);
        View addExtra = Ui.button(this, p, "+  ANOTHER CONDITION", Ui.OUTLINE, v -> chooseExtra());
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        addParams.topMargin = Ui.dp(this, 10);
        conditionHolder.addView(addExtra, addParams);
        for (ExtraCondition extra : rule.extras) addExtra(extra.condition, extra.params);
        actionBox = paramsBox();
        elseOn = rule.elseParams != null;
        elseBox = paramsBox();
        elseToggle = Ui.button(this, p, "", Ui.OUTLINE, v -> {
            elseOn = !elseOn;
            rebuildElse();
        });
        elseSection = new LinearLayout(this);
        elseSection.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        toggleParams.topMargin = Ui.dp(this, 12);
        elseSection.addView(elseToggle, toggleParams);
        elseSection.addView(elseBox);
        triggerForm = new ParamForm(this, p, triggerBox, currentTrigger.params(), rule.triggerParams);
        conditionForm = new ParamForm(this, p, conditionBox, currentCondition.params(), rule.conditionParams);
        actionForm = new ParamForm(this, p, actionBox, fields(currentAction), rule.actionParams);

        LinearLayout cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.HORIZONTAL);
        cards.setBaselineAligned(false);
        cards.addView(whenCard());
        cards.addView(card("2 · Condition", conditionOptions,
                isDoorCondition(currentCondition) ? DOORS_TILE
                        : isWindowCondition(currentCondition) ? WINDOWS_TILE
                        : isPassengerCondition(currentCondition) ? PASSENGER_TILE
                        : isAutoUnlockCondition(currentCondition) ? AUTO_UNLOCK_TILE : currentCondition, new OnPick() {
            @Override
            public void picked(Object value) {
                if (value == PASSENGER_TILE) {
                    openPassenger(false, (in, seat) -> setCondition(
                            in ? ConditionType.PASSENGER_IN : ConditionType.PASSENGER_OUT, seatParams(seat)));
                    return;
                }
                if (value == DOORS_TILE || value == WINDOWS_TILE) {
                    final boolean windows = value == WINDOWS_TILE;
                    openOpenings(windows, false, (index, keep) ->
                            setCondition((windows ? WINDOW_CONDITIONS : DOOR_CONDITIONS)[index], keep));
                    return;
                }
                if (value == AUTO_UNLOCK_TILE) {
                    openAutoUnlock(state -> setCondition(state, null));
                    return;
                }
                ConditionType c = (ConditionType) value;
                if (c == currentCondition) return;
                setCondition(c, null);
            }
        }, conditionHolder));
        showCondition();
        cards.addView(thenCard());

        ScrollView scroll = new ScrollView(this);
        scroll.addView(cards, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(bottomBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);
        gate = new ParkGate(this, p);
    }

    @Override
    protected void onResume() {
        super.onResume();
        gate.start();
    }

    @Override
    protected void onPause() {
        gate.stop();
        super.onPause();
    }

    private LinearLayout paramsBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        return box;
    }

    private View whenCard() {
        final Menu.When[] groups = Menu.When.values();
        List<Option> options = new ArrayList<Option>();
        for (Menu.When group : groups) {
            boolean usable = false;
            for (TriggerType t : group.choices()) {
                usable = usable || Availability.trigger(t, signals) || t == rule.trigger;
            }
            String icon = group.choices().length == 0 ? Icons.WHEEL : Words.triggerIcon(group.choices()[0]);
            options.add(new Option(group, icon, group.label, !usable));
        }
        whenPicked = pickedLine();
        View card = groupCard("1 \u00b7 Trigger", options, whenTiles, whenPicked, triggerBox,
                value -> openWhen((Menu.When) value));
        showWhen();
        return card;
    }

    private View thenCard() {
        List<Option> options = new ArrayList<Option>();
        for (Menu.Then group : Menu.Then.values()) {
            boolean usable = false;
            for (ActionType a : group.choices()) {
                usable = usable || Availability.action(a, signals) || a == rule.action;
            }
            options.add(new Option(group, thenIcon(group), group.label, !usable));
        }
        thenPicked = pickedLine();
        LinearLayout thenHolder = new LinearLayout(this);
        thenHolder.setOrientation(LinearLayout.VERTICAL);
        thenHolder.addView(actionBox);
        thenHolder.addView(elseSection);
        View card = groupCard("3 \u00b7 Action", options, thenTiles, thenPicked, thenHolder,
                value -> openThen((Menu.Then) value));
        showThen();
        return card;
    }

    private static String thenIcon(Menu.Then group) {
        switch (group) {
            case COMFORT:
                return Icons.THERMO;
            case DRIVING:
                return Icons.WHEEL;
            case ENTERTAINMENT:
                return Icons.APPS;
            case DATA:
                return Icons.CHAT;
            case LOCKS:
                return Icons.LOCK;
            case RULES:
                return Icons.LIST;
            default:
                return Icons.STAR;
        }
    }

    private TextView pickedLine() {
        TextView line = Ui.text(this, "", 14, p.text, true);
        line.setPadding(Ui.dp(this, 3), Ui.dp(this, 8), 0, Ui.dp(this, 2));
        return line;
    }

    /** A step with its subjects as tiles; tapping one opens the second step. */
    private View groupCard(String title, final List<Option> options, List<PickView> tiles, TextView picked,
            LinearLayout fields, final OnPick open) {
        LinearLayout card = Ui.card(this, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), Ui.dp(this, 4));
        card.setLayoutParams(lp);
        card.addView(Ui.heading(this, p, title));

        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, Ui.dp(this, 8), 0, 0);
        LinearLayout row = null;
        for (int i = 0; i < options.size(); i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                grid.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            final Option option = options.get(i);
            PickView tile = new PickView(this, p, option.icon, option.label, option.locked, false);
            tile.setOnClickListener(v -> {
                if (option.locked) {
                    toast(option.label + ": nothing here yet.");
                    return;
                }
                open.picked(option.value);
            });
            tiles.add(tile);
            LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, Ui.dp(this, 62), 1f);
            cell.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
            row.addView(tile, cell);
        }
        card.addView(grid);
        card.addView(picked);
        card.addView(fields);
        return card;
    }

    /** The second step, drawn with the same tiles as the first. */
    private void choose(String title, String[] icons, String[] labels, int selected, final OnPick onPick) {
        final Dialog dialog = new Dialog(this, AppPicker.dialogTheme(p));
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout card = Ui.card(this, p);
        card.addView(Ui.heading(this, p, title));

        int columns = Math.min(3, labels.length);
        if (labels.length == 4) columns = 2;
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        LinearLayout row = null;
        for (int i = 0; i < labels.length; i++) {
            if (i % columns == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                grid.addView(row);
            }
            final int index = i;
            PickView tile = new PickView(this, p, icons[i], labels[i], false, i == selected);
            tile.setOnClickListener(v -> {
                dialog.dismiss();
                onPick.picked(index);
            });
            LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(Ui.dp(this, 170), Ui.dp(this, 80));
            cell.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
            row.addView(tile, cell);
        }
        card.addView(grid);
        card.addView(Ui.button(this, p, "CANCEL", Ui.OUTLINE, v -> dialog.dismiss()));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(card);
        dialog.setContentView(scroll);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }
        dialog.show();
    }

    private void setCondition(ConditionType c, Map<String, String> keep) {
        currentCondition = c;
        conditionForm = new ParamForm(this, p, conditionBox, c.params(),
                keep != null ? keep : c == rule.condition ? rule.conditionParams : null);
        showCondition();
    }

    /** Marks the ONLY IF tile that matches the condition and shows the door line. */
    private void showCondition() {
        boolean door = isDoorCondition(currentCondition);
        boolean window = isWindowCondition(currentCondition);
        boolean passenger = isPassengerCondition(currentCondition);
        boolean autoUnlock = isAutoUnlockCondition(currentCondition);
        for (int i = 0; i < conditionTiles.size(); i++) {
            Object value = conditionOptionList.get(i).value;
            boolean on = door ? value == DOORS_TILE : window ? value == WINDOWS_TILE
                    : passenger ? value == PASSENGER_TILE : autoUnlock ? value == AUTO_UNLOCK_TILE
                    : value == currentCondition;
            conditionTiles.get(i).setChosen(on);
        }
        if (door || window || passenger || autoUnlock) {
            conditionPicked.setText((door ? "DOORS" : window ? "WINDOWS" : passenger ? "PASSENGER" : "AUTO-UNLOCK")
                    + "  \u203a  "
                    + (passenger ? Seats.normalise(conditionForm.read().get("seat")).toUpperCase(Locale.ROOT)
                    + "  \u203a  " + (currentCondition == ConditionType.PASSENGER_IN ? "IS IN" : "IS OUT")
                    : autoUnlock ? (currentCondition == ConditionType.CHARGE_UNLOCK_ON ? "ON" : "OFF")
                    : Words.conditionLine(currentCondition, conditionForm.read())));
            conditionPicked.setVisibility(View.VISIBLE);
        } else {
            conditionPicked.setText("");
            conditionPicked.setVisibility(View.GONE);
        }
    }

    /**
     * Doors or windows, in two steps: which one, then what about it. For doors, only "All" also offers locked
     * and unlocked, because the car has one lock for the whole car.
     */
    private void openOpenings(final boolean windows, final boolean trigger, final OpeningDone done) {
        final String[] names = windows
                ? new String[] {"Driver", "Passenger", "Rear R", "Rear L", "All"}
                : new String[] {"Driver", "Passenger", "Rear right", "Rear left", "All"};
        final String key = windows ? "win" : "door";
        String[] nameIcons = new String[names.length];
        java.util.Arrays.fill(nameIcons, Icons.LOCK);
        choose(windows ? "WINDOWS" : "DOORS", nameIcons, names, -1, which -> {
            final String name = names[(Integer) which];
            final boolean all = name.equals("All");
            final int count = windows ? 2 : all ? 4 : 2;
            String[] labels = new String[count];
            String[] icons = new String[count];
            for (int i = 0; i < count; i++) {
                labels[i] = windows ? Words.windowState(trigger, all, i) : Words.doorState(trigger, all, i);
                icons[i] = Icons.LOCK;
            }
            choose(name.toUpperCase(java.util.Locale.ROOT), icons, labels, -1, state -> {
                Map<String, String> keep = new java.util.LinkedHashMap<String, String>();
                keep.put(key, name);
                done.done((Integer) state, keep);
            });
        });
    }

    /** The + button: offers every condition that can be added, then puts it on screen. */
    private void chooseExtra() {
        if (extraRows.size() >= MAX_EXTRAS) {
            toast("That is enough conditions for one rule.");
            return;
        }
        final List<Object> values = new ArrayList<Object>();
        List<String> labels = new ArrayList<String>();
        for (ConditionType c : ConditionType.values()) {
            if (c == ConditionType.ALWAYS || isDoorCondition(c) || isWindowCondition(c)
                    || isPassengerCondition(c) || isAutoUnlockCondition(c)) continue;
            if (!Availability.condition(c, signals)) continue;
            values.add(c);
            labels.add(Words.condition(c));
        }
        if (Availability.condition(ConditionType.DOOR_IS_OPEN, signals)) {
            values.add(DOORS_TILE);
            labels.add("DOORS");
            values.add(WINDOWS_TILE);
            labels.add("WINDOWS");
        }
        if (Availability.condition(ConditionType.PASSENGER_IN, signals)) {
            values.add(PASSENGER_TILE);
            labels.add("PASSENGER");
        }
        if (Availability.condition(ConditionType.CHARGE_UNLOCK_ON, signals)) {
            values.add(AUTO_UNLOCK_TILE);
            labels.add("AUTO-UNLOCK");
        }
        String[] icons = new String[labels.size()];
        for (int i = 0; i < icons.length; i++) {
            Object v = values.get(i);
            icons[i] = v instanceof ConditionType ? Words.conditionIcon((ConditionType) v)
                    : v == PASSENGER_TILE ? Words.conditionIcon(ConditionType.PASSENGER_IN)
                    : v == AUTO_UNLOCK_TILE ? Icons.LOCK_AUTO : Icons.LOCK;
        }
        choose("ANOTHER CONDITION", icons, labels.toArray(new String[0]), -1, which -> {
            Object value = values.get((Integer) which);
            if (value == PASSENGER_TILE) {
                openPassenger(false, (in, seat) -> addExtra(
                        in ? ConditionType.PASSENGER_IN : ConditionType.PASSENGER_OUT, seatParams(seat)));
            } else if (value == DOORS_TILE || value == WINDOWS_TILE) {
                final boolean windows = value == WINDOWS_TILE;
                openOpenings(windows, false, (index, keep) ->
                        addExtra((windows ? WINDOW_CONDITIONS : DOOR_CONDITIONS)[index], keep));
            } else if (value == AUTO_UNLOCK_TILE) {
                openAutoUnlock(state -> addExtra(state, null));
            } else {
                addExtra((ConditionType) value, null);
            }
        });
    }

    /** Puts one further ONLY IF on screen, with its fields and a button to take it away again. */
    private void addExtra(ConditionType type, Map<String, String> params) {
        final ExtraRow row = new ExtraRow();
        row.type = type;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, Ui.dp(this, 10), 0, 0);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        Map<String, String> shown = params == null ? new LinkedHashMap<String, String>() : params;
        TextView text = Ui.text(this, "AND  " + Words.conditionLine(type, shown), 14, p.text, true);
        head.addView(text, Ui.weight(1f));
        head.addView(Ui.button(this, p, "REMOVE", Ui.OUTLINE, v -> {
            extraRows.remove(row);
            extrasBox.removeView(row.view);
        }));
        box.addView(head);

        LinearLayout fields = paramsBox();
        row.form = new ParamForm(this, p, fields, type.params(), params);
        box.addView(fields);

        row.view = box;
        extraRows.add(row);
        extrasBox.addView(box);
    }

    private void openWhen(Menu.When group) {
        if (group == Menu.When.PASSENGER) {
            openPassenger(true, (in, seat) -> {
                currentTrigger = in ? TriggerType.PASSENGER_SEATED : TriggerType.PASSENGER_LEFT;
                triggerForm = new ParamForm(this, p, triggerBox, currentTrigger.params(), seatParams(seat));
                showWhen();
            });
            return;
        }
        if (group == Menu.When.DOORS || group == Menu.When.WINDOWS) {
            final boolean windows = group == Menu.When.WINDOWS;
            openOpenings(windows, true, (index, keep) -> {
                currentTrigger = (windows ? WINDOW_TRIGGERS : DOOR_TRIGGERS)[index];
                triggerForm = new ParamForm(this, p, triggerBox, currentTrigger.params(), keep);
                showWhen();
            });
            return;
        }
        final TriggerType[] choices = group.choices();
        if (choices.length == 1) {
            setTrigger(choices[0]);
            return;
        }
        String[] labels = new String[choices.length];
        String[] icons = new String[choices.length];
        int selected = -1;
        for (int i = 0; i < labels.length; i++) {
            labels[i] = Words.choice(choices[i]);
            icons[i] = Words.triggerIcon(choices[i]);
            if (choices[i] == currentTrigger) selected = i;
        }
        choose(group.label, icons, labels, selected, which -> setTrigger(choices[(Integer) which]));
    }

    private void setTrigger(TriggerType t) {
        if (t != currentTrigger) {
            Map<String, String> keep = Places.isPlaceTrigger(t) && Places.isPlaceTrigger(currentTrigger)
                    ? triggerForm.read() : t == rule.trigger ? rule.triggerParams : null;
            currentTrigger = t;
            triggerForm = new ParamForm(this, p, triggerBox, t.params(), keep);
        }
        showWhen();
    }

    private void showWhen() {
        Menu.When chosen = Menu.When.of(currentTrigger);
        for (int i = 0; i < whenTiles.size(); i++) {
            whenTiles.get(i).setChosen(Menu.When.values()[i] == chosen);
        }
        String text = chosen == null ? Words.trigger(currentTrigger) : chosen.label;
        if (chosen == Menu.When.WINDOWS) {
            text += "  \u203a  " + Words.windowTrigger(currentTrigger, triggerForm.read().get("win"));
        } else if (chosen == Menu.When.DOORS) {
            text += "  \u203a  " + Words.doorTrigger(currentTrigger, triggerForm.read().get("door"));
            if (currentTrigger == TriggerType.CAR_LOCKED) text = chosen.label + "  \u203a  CAR LOCKS";
            if (currentTrigger == TriggerType.CAR_UNLOCKED) text = chosen.label + "  \u203a  CAR UNLOCKS";
        } else if (chosen == Menu.When.PASSENGER) {
            String seat = Seats.normalise(triggerForm.read().get("seat"));
            text += "  \u203a  " + seat.toUpperCase(Locale.ROOT) + "  \u203a  "
                    + (currentTrigger == TriggerType.PASSENGER_SEATED ? "GETS IN" : "GETS OUT");
        } else if (chosen != null && chosen.choices().length > 1) {
            text += "  \u203a  " + Words.choice(currentTrigger);
        }
        whenPicked.setText(text);
        rebuildElse();
    }

    private void openThen(final Menu.Then group) {
        final ActionType[] choices = group.choices();
        String[] labels = new String[choices.length];
        String[] icons = new String[choices.length];
        int selected = -1;
        for (int i = 0; i < labels.length; i++) {
            labels[i] = Words.choice(choices[i]);
            icons[i] = Words.actionIcon(choices[i]);
            if (choices[i] == currentAction) selected = i;
        }
        choose(group.label, icons, labels, selected, which -> {
            ActionType picked = choices[(Integer) which];
            if (picked == ActionType.PASSENGER_CLIMATE) {
                chooseClimatePart();
                return;
            }
            if (picked != ActionType.SET_DRIVE_MODE) {
                setAction(picked);
                return;
            }
            final String[] modes = picked.params()[0].choices;
            String[] modeIcons = new String[modes.length];
            int current = -1;
            for (int i = 0; i < modes.length; i++) {
                modeIcons[i] = Icons.WHEEL;
                if (modes[i].equals(driveMode) && currentAction == ActionType.SET_DRIVE_MODE) current = i;
            }
            choose("Drive mode", modeIcons, modes, current, mode -> {
                driveMode = modes[(Integer) mode];
                setAction(ActionType.SET_DRIVE_MODE);
            });
        });
    }

    /** The third step for the climate: which part of the cabin. */
    private void chooseClimatePart() {
        final PassengerClimate.Part[] parts = PassengerClimate.Part.values();
        String[] labels = new String[parts.length];
        String[] icons = new String[parts.length];
        for (int i = 0; i < parts.length; i++) {
            labels[i] = parts[i].label;
            icons[i] = Icons.THERMO;
        }
        int current = currentAction == ActionType.PASSENGER_CLIMATE ? climatePart.ordinal() : -1;
        choose("Climate", icons, labels, current, which -> setClimate(parts[(Integer) which]));
    }

    private void setClimate(PassengerClimate.Part part) {
        // What was already saved stays with the rule while switching between parts.
        Map<String, String> values = new LinkedHashMap<String, String>();
        if (currentAction == ActionType.PASSENGER_CLIMATE) {
            values.putAll(actionForm.read());
            if (values.get("saved") != null && values.get("saved").isEmpty()) values.remove("saved");
        } else if (rule.action == ActionType.PASSENGER_CLIMATE) {
            values.putAll(rule.actionParams);
        }
        values.put("who", part.label);
        climatePart = part;
        currentAction = ActionType.PASSENGER_CLIMATE;
        actionForm = new ParamForm(this, p, actionBox, fields(currentAction), values);
        showThen();
    }

    private void setAction(ActionType a) {
        if (a != currentAction) {
            currentAction = a;
            actionForm = new ParamForm(this, p, actionBox, fields(a), a == rule.action ? rule.actionParams : null);
        }
        showThen();
    }

    /** The fields shown under the tiles. The drive mode is picked in the pop-up, so it has none. */
    private static ParamDef[] fields(ActionType a) {
        return a == ActionType.SET_DRIVE_MODE ? new ParamDef[0] : a.params();
    }

    private void showThen() {
        Menu.Then chosen = Menu.Then.of(currentAction);
        for (int i = 0; i < thenTiles.size(); i++) {
            thenTiles.get(i).setChosen(Menu.Then.values()[i] == chosen);
        }
        String text = (chosen == null ? "" : chosen.label + "  \u203a  ") + Words.choice(currentAction);
        if (currentAction == ActionType.PASSENGER_CLIMATE) text += "  \u203a  " + climatePart.label;
        if (currentAction == ActionType.SET_DRIVE_MODE) {
            text += "  \u203a  " + driveMode;
            if (DriveMode.LAST_USED.equals(driveMode)) {
                DriveMode last = CarLink.get(this).lastDriveMode();
                text += last == null ? "\n(nothing remembered yet: drive once, then park)"
                        : "\n(now remembered: " + last.label + ")";
            }
        }
        thenPicked.setText(text);
        rebuildElse();
    }

    private static Map<String, String> defaultElse(ActionType a) {
        Map<String, String> values = new LinkedHashMap<String, String>();
        // The usual case: a limited tailgate height at home, fully open everywhere else.
        if (a == ActionType.TAILGATE) values.put("percent", "100");
        return values;
    }

    /** Shows or hides the ELSE part to match the trigger and action, and keeps its fields in step. */
    private void rebuildElse() {
        if (elseSection == null) return;
        boolean allowed = Rule.elseAllowed(currentTrigger, currentAction);
        elseSection.setVisibility(allowed ? View.VISIBLE : View.GONE);
        if (!allowed) return;
        if (!elseOn) {
            elseToggle.setText("+  ELSE: WHEN PARKED SOMEWHERE ELSE");
            elseBox.removeAllViews();
            elseForm = null;
            elseFor = null;
            return;
        }
        elseToggle.setText("\u2715  REMOVE THE ELSE");
        if (elseForm == null || elseFor != currentAction) {
            Map<String, String> values = rule.elseParams != null && rule.action == currentAction
                    ? rule.elseParams : defaultElse(currentAction);
            elseBox.removeAllViews();
            elseBox.addView(Ui.fieldLabel(this, p, "ELSE, WHEN PARKED SOMEWHERE ELSE"));
            LinearLayout form = paramsBox();
            elseBox.addView(form);
            elseForm = new ParamForm(this, p, form, fields(currentAction), values);
            elseFor = currentAction;
        }
    }

    /** One step of the rule: a heading, keyword tiles two to a row, a note about locked ones, then the fields. */
    private View card(String title, final List<Option> options, Object current, final OnPick onPick, LinearLayout fields) {
        LinearLayout card = Ui.card(this, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), Ui.dp(this, 4));
        card.setLayoutParams(lp);
        card.addView(Ui.heading(this, p, title));

        final List<PickView> tiles = new ArrayList<PickView>();
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, Ui.dp(this, 8), 0, 0);
        for (int i = 0; i < options.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < i + 2; j++) {
                LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, Ui.dp(this, 62), 1f);
                cell.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                if (j >= options.size()) {
                    row.addView(new Space(this), cell);
                    continue;
                }
                final Option option = options.get(j);
                PickView tile = new PickView(this, p, option.icon, option.label, option.locked,
                        option.value == current);
                tile.setOnClickListener(v -> {
                    if (option.locked) {
                        Toast.makeText(this, option.label + " needs the car's own signals, which can't be read yet.",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (option.opensDialog) {
                        onPick.picked(option.value);
                        return;
                    }
                    for (int k = 0; k < tiles.size(); k++) {
                        tiles.get(k).setChosen(options.get(k).value == option.value);
                    }
                    onPick.picked(option.value);
                });
                tiles.add(tile);
                conditionTiles.add(tile);
                conditionOptionList.add(option);
                row.addView(tile, cell);
            }
            grid.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        card.addView(grid);

        StringBuilder lockedNames = new StringBuilder();
        for (Option option : options) {
            if (!option.locked) continue;
            if (lockedNames.length() > 0) lockedNames.append(" · ");
            lockedNames.append(option.label);
        }
        if (lockedNames.length() > 0) {
            TextView note = Ui.text(this, lockedNames + " unlock once the car's own signals can be read.",
                    11, p.muted, false);
            note.setPadding(Ui.dp(this, 3), Ui.dp(this, 4), 0, 0);
            card.addView(note);
        }

        card.addView(fields);
        return card;
    }

    private View bottomBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, Ui.dp(this, 8), 0, 0);

        TextView test = Ui.button(this, p, "TEST NOW", Ui.OUTLINE, v -> testNow());
        test.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        bar.addView(test);

        TextView wait = Ui.text(this, "WAIT", 12, p.muted, true);
        wait.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams waitParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        waitParams.leftMargin = Ui.dp(this, 14);
        waitParams.rightMargin = Ui.dp(this, 6);
        bar.addView(wait, waitParams);
        delay = new Ui.Stepper(this, p, rule.delaySeconds, 0, 3600, " s", null);
        bar.addView(delay);

        bar.addView(new Space(this), new LinearLayout.LayoutParams(0, 1, 1f));

        if (!isNew) {
            TextView delete = Ui.button(this, p, "DELETE", Ui.DANGER, v -> confirmDelete());
            delete.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dp.rightMargin = Ui.dp(this, 8);
            bar.addView(delete, dp);
        }
        TextView cancel = Ui.button(this, p, "CANCEL", Ui.OUTLINE, v -> finish());
        cancel.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.rightMargin = Ui.dp(this, 8);
        bar.addView(cancel, cp);
        bar.addView(Ui.button(this, p, "SAVE", Ui.PRIMARY, v -> save()));
        return bar;
    }

    /** Reads the screen into a rule, or returns null after showing the reason it cannot be saved. */
    private Rule collect() {
        Rule r = new Rule();
        r.id = rule.id;
        r.enabled = rule.enabled;
        r.trigger = currentTrigger;
        r.triggerParams = triggerForm.read();
        r.condition = currentCondition;
        r.conditionParams = conditionForm.read();
        r.extras = new ArrayList<ExtraCondition>();
        for (ExtraRow extra : extraRows) r.extras.add(new ExtraCondition(extra.type, extra.form.read()));
        r.action = currentAction;
        r.actionParams = actionForm.read();
        if (currentAction == ActionType.SET_DRIVE_MODE) r.actionParams.put("mode", driveMode);
        if (currentAction == ActionType.PASSENGER_CLIMATE) r.actionParams.put("who", climatePart.label);
        r.elseParams = elseOn && elseForm != null && Rule.elseAllowed(currentTrigger, currentAction)
                ? elseForm.read() : null;
        r.delaySeconds = delay.value();

        String name = nameEdit.getText().toString().trim();
        if (Words.isAutoName(name)) name = "";
        r.name = name.isEmpty() ? "Rule" : name;
        String problem = RuleValidator.validate(r);
        if (problem != null) {
            toast(problem);
            return null;
        }
        if (name.isEmpty()) r.name = Words.autoName(this, r);
        return r;
    }

    /** A row of colour dots for this rule's tile; the first one is the scheme's own colour. */
    private View tileColourRow() {
        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(Ui.fieldLabel(this, p, "TILE COLOUR"));
        final List<View> dots = new ArrayList<View>();
        for (int i = 0; i < SettingsActivity.SWATCHES.length; i++) {
            final int colour = SettingsActivity.SWATCHES[i];
            final View dot = new View(this);
            dot.setContentDescription(i == 0 ? "Scheme colour" : SettingsActivity.SWATCH_NAMES[i]);
            dot.setOnClickListener(v -> {
                tileColour = colour;
                paintDots(dots);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34));
            lp.leftMargin = Ui.dp(this, 10);
            row.addView(dot, lp);
            dots.add(dot);
        }
        paintDots(dots);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.bottomMargin = Ui.dp(this, 8);
        row.setLayoutParams(rowParams);
        return row;
    }

    private void paintDots(List<View> dots) {
        for (int i = 0; i < dots.size(); i++) {
            int colour = SettingsActivity.SWATCHES[i];
            boolean chosen = colour == tileColour;
            android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
            d.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            d.setColor(colour == AppSettings.ACCENT_DEFAULT ? p.accent : colour);
            d.setStroke(Ui.dp(this, chosen ? 4 : 1), chosen ? p.text : p.line2);
            dots.get(i).setBackground(d);
        }
    }

    private void save() {
        if (!ParkGate.check(this)) return;
        Rule r = collect();
        if (r == null) return;
        if (appSettings.tileColoursEnabled()) appSettings.setTileColour(r.id, tileColour);
        store.upsert(r);
        AutomationService.rulesChanged();
        finish();
    }

    private void testNow() {
        if (!ParkGate.check(this)) return;
        Rule r = collect();
        if (r == null) return;
        AppGraph.engine(this).runNow(r);
        toast("Test started. The result appears in the log.");
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this, AppPicker.dialogTheme(p))
                .setTitle("Delete this rule?")
                .setMessage(rule.name)
                .setPositiveButton("Delete", (d, which) -> {
                    if (!ParkGate.check(this)) return;
                    store.delete(rule.id);
                    AutomationService.rulesChanged();
                    finish();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
