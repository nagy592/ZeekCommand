package app.carrules;

import android.app.Activity;
import android.content.Context;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.InputFilter;
import android.text.Editable;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.carrules.core.ParamDef;
import app.carrules.core.PassengerClimate;
import app.carrules.core.Places;
import app.carrules.core.Speed;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Builds input fields for a trigger, condition or action from its parameter definitions. */
final class ParamForm {
    private final ParamDef[] defs;
    private final Map<String, View> views = new LinkedHashMap<String, View>();

    ParamForm(final Activity activity, final Palette p, LinearLayout container, ParamDef[] defs, Map<String, String> values) {
        this.defs = defs;
        container.removeAllViews();
        for (final ParamDef def : defs) {
            String current = values == null ? null : values.get(def.key);
            if (current == null) current = def.defaultValue;

            boolean hidden = "door".equals(def.key) || "win".equals(def.key) || "seat".equals(def.key);
            if (!hidden) container.addView(Ui.fieldLabel(activity, p, def.label));
            if (def.kind == ParamDef.Kind.CLIMATE) {
                // Older versions kept one set of passenger settings for the whole app; start from that.
                if (current == null) current = PassengerClimate.encode(ClimateStore.load(activity));
                views.put(def.key, climatePicker(activity, p, container, current,
                        PassengerClimate.Part.from(values == null ? null : values.get("who"))));
            } else if (def.kind == ParamDef.Kind.RULE || def.kind == ParamDef.Kind.RULES) {
                views.put(def.key, rulePicker(activity, p, container, current == null ? "" : current,
                        def.kind == ParamDef.Kind.RULES));
            } else if (def.kind == ParamDef.Kind.PLACES) {
                views.put(def.key, placesPicker(activity, p, container, current == null ? "" : current));
            } else if (def.kind == ParamDef.Kind.CHOICE) {
                int selected = 0;
                for (int i = 0; i < def.choices.length; i++) {
                    if (def.choices[i].equals(current)) selected = i;
                }
                Ui.Segmented segmented = new Ui.Segmented(activity, p, def.choices, selected, null);
                views.put(def.key, segmented);
                // The door is picked in the step before; its value still travels with the rule.
                if (!hidden) container.addView(segmented);
            } else {
                final EditText edit = Ui.field(activity, p);
                if (def.hint != null) edit.setHint(def.hint);
                if (def.kind == ParamDef.Kind.INT) {
                    edit.setInputType(InputType.TYPE_CLASS_NUMBER
                            | (def.min < 0 ? InputType.TYPE_NUMBER_FLAG_SIGNED : 0));
                } else if (def.kind == ParamDef.Kind.URL) {
                    edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
                }
                if (current != null) edit.setText(current);
                views.put(def.key, edit);

                if ("package".equals(def.key)) {
                    // "Open app": offer the installed apps so nothing has to be typed.
                    LinearLayout row = new LinearLayout(activity);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.addView(edit, Ui.weight(1f));
                    View pick = Ui.button(activity, p, "PICK APP", Ui.PRIMARY, v ->
                            AppPicker.show(activity, p, pkg -> edit.setText(pkg)));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    lp.leftMargin = Ui.dp(activity, 8);
                    row.addView(pick, lp);
                    container.addView(row);
                } else {
                    container.addView(edit);
                }
            }
        }
        linkSpeedReset();
    }

    /**
     * A speed rule's reset limit follows its set speed: typing the speed fills in the default limit (70 % of it
     * for "rises above", 150 % for "falls below") unless a limit of the user's own is already there. A "rises
     * above" limit cannot be typed higher than 70 %; a "falls below" limit lower than 150 % is raised to it when
     * the field is left. Saving checks both again.
     */
    private void linkSpeedReset() {
        View speedView = views.get("kmh");
        final boolean above = views.get(Speed.RESET_BELOW) instanceof EditText;
        View resetView = views.get(above ? Speed.RESET_BELOW : Speed.RESET_ABOVE);
        if (!(speedView instanceof EditText) || !(resetView instanceof EditText)) return;
        final EditText speed = (EditText) speedView;
        final EditText reset = (EditText) resetView;
        final String[] auto = {null};
        final Runnable follow = () -> {
            Integer kmh = number(speed);
            if (kmh == null) return;
            String now = reset.getText().toString().trim();
            if (now.isEmpty() || now.equals(auto[0])) {
                auto[0] = String.valueOf(Speed.defaultReset(above, kmh));
                reset.setText(auto[0]);
            }
            reset.setHint((above ? "max " : "min ") + Speed.resetBound(above, kmh) + " km/h");
        };
        Integer start = number(speed);
        if (start != null) {
            if (reset.getText().toString().trim().isEmpty()) {
                auto[0] = String.valueOf(Speed.defaultReset(above, start));
                reset.setText(auto[0]);
            } else if (reset.getText().toString().trim().equals(String.valueOf(Speed.defaultReset(above, start)))) {
                auto[0] = reset.getText().toString().trim();
            }
            reset.setHint((above ? "max " : "min ") + Speed.resetBound(above, start) + " km/h");
        }
        speed.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                follow.run();
            }
        });
        if (above) {
            reset.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void afterTextChanged(Editable s) {
                    Integer kmh = number(speed);
                    Integer r = number(reset);
                    if (kmh == null || r == null) return;
                    int max = Speed.resetBound(true, kmh);
                    if (r > max) {
                        reset.setText(String.valueOf(max));
                        reset.setSelection(reset.getText().length());
                    }
                }
            });
        } else {
            reset.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) return;
                Integer kmh = number(speed);
                Integer r = number(reset);
                if (kmh == null || r == null) return;
                int min = Speed.resetBound(false, kmh);
                if (r < min) reset.setText(String.valueOf(min));
            });
        }
    }

    private static Integer number(EditText edit) {
        try {
            return Integer.valueOf(edit.getText().toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * The picked rule (or rules) by name, with a button to choose from the saved rules. The ids are in the tag,
     * separated by commas when several may be picked.
     */
    private static View rulePicker(final Activity activity, final Palette p, LinearLayout container, String current,
            final boolean several) {
        final TextView shown = Ui.text(activity, "", 13, p.text, false);
        shown.setTag(current);
        container.addView(shown);
        showRules(activity, shown);
        View pick = Ui.button(activity, p, several ? "PICK RULES" : "PICK RULE", Ui.PRIMARY, v -> {
            final List<app.carrules.core.Rule> all = new RuleStore(activity).load();
            if (all.isEmpty()) {
                shown.setText("There are no saved rules yet.");
                return;
            }
            final String[] names = new String[all.size()];
            for (int i = 0; i < names.length; i++) names[i] = all.get(i).name;
            if (!several) {
                new android.app.AlertDialog.Builder(activity)
                        .setTitle("Pick a rule")
                        .setItems(names, (d, which) -> {
                            shown.setTag(all.get(which).id);
                            showRules(activity, shown);
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
                return;
            }
            final boolean[] checked = new boolean[all.size()];
            java.util.Set<String> picked = new java.util.HashSet<String>(
                    java.util.Arrays.asList(((String) shown.getTag()).split(",")));
            for (int i = 0; i < checked.length; i++) checked[i] = picked.contains(all.get(i).id);
            new android.app.AlertDialog.Builder(activity)
                    .setTitle("Pick the rules")
                    .setMultiChoiceItems(names, checked, (d, which, isChecked) -> checked[which] = isChecked)
                    .setPositiveButton("OK", (d, w) -> {
                        StringBuilder ids = new StringBuilder();
                        for (int i = 0; i < checked.length; i++) {
                            if (!checked[i]) continue;
                            if (ids.length() > 0) ids.append(',');
                            ids.append(all.get(i).id);
                        }
                        shown.setTag(ids.toString());
                        showRules(activity, shown);
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
        container.addView(pick);
        return shown;
    }

    private static void showRules(Activity activity, TextView shown) {
        String ids = (String) shown.getTag();
        if (ids == null || ids.trim().isEmpty()) {
            shown.setText("None picked yet.");
            return;
        }
        RuleStore store = new RuleStore(activity);
        StringBuilder text = new StringBuilder();
        for (String id : ids.split(",")) {
            if (id.trim().isEmpty()) continue;
            app.carrules.core.Rule r = store.find(id.trim());
            if (text.length() > 0) text.append('\n');
            text.append("\u2022 ").append(r == null ? "(a deleted rule)" : r.name);
        }
        shown.setText(text.toString());
    }

    /** The rule's places, each removable, and a button that adds where the car is now. The text is in the tag. */
    private static View placesPicker(final Activity activity, final Palette p, LinearLayout container,
            String current) {
        final LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setTag(current);
        container.addView(list);
        final TextView status = Ui.text(activity, "", 12, p.muted, false);
        View add = Ui.button(activity, p, "+ ADD CURRENT LOCATION", Ui.PRIMARY, v -> {
            if (!PlaceWatcher.permitted(activity)) {
                activity.requestPermissions(new String[] {"android.permission.ACCESS_FINE_LOCATION",
                        "android.permission.ACCESS_COARSE_LOCATION"}, 2);
                status.setText("Allow location, then tap + again.");
                return;
            }
            status.setText("Finding the car\u2026");
            findPosition(activity, location -> {
                if (location == null) {
                    status.setText("No position yet. Try again out in the open.");
                    return;
                }
                List<double[]> places = Places.parse((String) list.getTag());
                List<String> names = Places.names((String) list.getTag());
                places.add(new double[] {location.getLatitude(), location.getLongitude()});
                list.setTag(Places.encode(places, names));
                showPlaces(activity, p, list);
                status.setText("Added. Tap its name box to name it, then SAVE.");
                askForAlways(activity, status);
            });
        });
        container.addView(add);
        container.addView(status);
        showPlaces(activity, p, list);
        return list;
    }

    /** Without "all the time" the position is not read after the head unit restarts. Asked once per tap. */
    private static void askForAlways(Activity activity, TextView status) {
        if (PlaceWatcher.permittedAlways(activity)) return;
        status.setText("Added. Also choose \"Allow all the time\" for location, then press SAVE.");
        activity.requestPermissions(new String[] {"android.permission.ACCESS_BACKGROUND_LOCATION"}, 3);
    }

    private static void showPlaces(final Activity activity, final Palette p, final LinearLayout list) {
        list.removeAllViews();
        final List<double[]> places = Places.parse((String) list.getTag());
        final List<String> names = Places.names((String) list.getTag());
        if (places.isEmpty()) list.addView(Ui.text(activity, "No places yet.", 13, p.muted, false));
        for (int i = 0; i < places.size(); i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            EditText name = Ui.field(activity, p);
            name.setSingleLine(true);
            name.setHint("Place " + (i + 1) + " (tap to name)");
            name.setText(names.get(i));
            name.setFilters(new InputFilter[] {new InputFilter.LengthFilter(30)});
            name.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence text, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence text, int start, int before, int count) {}

                @Override
                public void afterTextChanged(Editable text) {
                    List<String> all = Places.names((String) list.getTag());
                    if (index >= all.size()) return;
                    all.set(index, text.toString());
                    list.setTag(Places.encode(Places.parse((String) list.getTag()), all));
                }
            });
            row.addView(name, Ui.weight(1f));
            row.addView(Ui.button(activity, p, "REMOVE", Ui.OUTLINE, v -> {
                List<double[]> left = Places.parse((String) list.getTag());
                List<String> leftNames = Places.names((String) list.getTag());
                if (index < left.size()) {
                    left.remove(index);
                    leftNames.remove(index);
                }
                list.setTag(Places.encode(left, leftNames));
                showPlaces(activity, p, list);
            }));
            list.addView(row);
            list.addView(Ui.text(activity, String.format(Locale.ROOT, "%.4f, %.4f", places.get(i)[0],
                    places.get(i)[1]), 11, p.muted, false));
        }
    }

    private interface Found {
        void position(Location location);
    }

    /** Waits up to 20 seconds for a fresh position, then settles for one from the last two minutes. */
    private static void findPosition(final Activity activity, final Found found) {
        final LocationManager manager = (LocationManager) activity.getSystemService(Context.LOCATION_SERVICE);
        final Handler handler = new Handler(Looper.getMainLooper());
        final boolean[] done = {false};
        final LocationListener listener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                if (done[0] || (location.hasAccuracy() && location.getAccuracy() > 100f)) return;
                done[0] = true;
                manager.removeUpdates(this);
                found.position(location);
            }

            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) {}

            @Override
            public void onProviderEnabled(String provider) {}

            @Override
            public void onProviderDisabled(String provider) {}
        };
        for (String provider : new String[] {LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
            try {
                if (manager.getAllProviders().contains(provider)) {
                    manager.requestLocationUpdates(provider, 1000L, 0f, listener, Looper.getMainLooper());
                }
            } catch (RuntimeException ignored) {
                // The other one may work.
            }
        }
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (done[0]) return;
                done[0] = true;
                manager.removeUpdates(listener);
                Location last = PlaceWatcher.lastKnown(activity);
                boolean recent = last != null && System.currentTimeMillis() - last.getTime() < 120000L;
                found.position(recent ? last : null);
            }
        }, 20000L);
    }

    /** Shows the rule's climate settings with a button to take them from the car. The text is in the tag. */
    private static View climatePicker(final Activity activity, Palette p, LinearLayout container, String current,
            final PassengerClimate.Part part) {
        final TextView shown = Ui.text(activity, climateText(current, part), 13, p.text, false);
        shown.setTag(current);
        container.addView(shown);
        final TextView status = Ui.text(activity, "", 12, p.muted, false);
        final TextView warning = Ui.text(activity, "", 13, p.text, true);
        Map<PassengerClimate.Item, Number> saved = PassengerClimate.decode(current);
        boolean nothingSavedYet = !PassengerClimate.hasSettings(saved, part);
        String missing = PassengerClimate.missing(saved, part);
        if (PassengerClimate.hasSettings(saved, part) && !missing.isEmpty()) {
            warning.setText("NOT IN THIS LIST: " + missing + ". Tap SAVE CURRENT to add.");
            container.addView(warning);
        }
        View button = Ui.button(activity, p, "SAVE CURRENT", Ui.PRIMARY, v ->
                readCurrentClimate(activity, part, shown, status, warning));
        container.addView(button);
        container.addView(status);
        if (nothingSavedYet) {
            // Nothing is saved for this zone yet: read the car automatically so there is nothing to
            // tap. Once a rule has saved values, opening the editor never overwrites them on its own.
            readCurrentClimate(activity, part, shown, status, warning);
        }
        return shown;
    }

    private static void readCurrentClimate(final Activity activity, final PassengerClimate.Part part,
            final TextView shown, final TextView status, final TextView warning) {
        status.setText("Reading\u2026");
        CarLink.get(activity).readClimate(part, read -> {
            if (read == null || read.isEmpty()) {
                status.setText("The car did not answer.");
                return;
            }
            String encoded = PassengerClimate.encode(PassengerClimate.merge(
                    PassengerClimate.decode((String) shown.getTag()), read, part));
            shown.setTag(encoded);
            shown.setText(climateText(encoded, part));
            warning.setVisibility(View.GONE);
            status.setText("Read from the car. Press SAVE to keep it.");
            AppGraph.log(activity).log(part.label + " climate read: "
                    + PassengerClimate.describe(read, part).replace("\n", "; "));
        });
    }

    private static String climateText(String encoded, PassengerClimate.Part part) {
        Map<PassengerClimate.Item, Number> values =
                PassengerClimate.only(PassengerClimate.decode(encoded), part);
        return PassengerClimate.hasSettings(values, part)
                ? PassengerClimate.describe(values, part) : "Nothing saved yet.";
    }

    Map<String, String> read() {
        Map<String, String> out = new LinkedHashMap<String, String>();
        for (ParamDef def : defs) {
            View view = views.get(def.key);
            String value;
            if (def.kind == ParamDef.Kind.CLIMATE || def.kind == ParamDef.Kind.PLACES
                    || def.kind == ParamDef.Kind.RULE || def.kind == ParamDef.Kind.RULES) {
                value = (String) view.getTag();
            } else if (view instanceof Ui.Segmented) {
                int index = ((Ui.Segmented) view).selected();
                value = def.choices[index];
            } else {
                value = ((EditText) view).getText().toString().trim();
            }
            out.put(def.key, value);
        }
        return out;
    }
}
