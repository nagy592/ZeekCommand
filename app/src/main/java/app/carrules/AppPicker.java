package app.carrules;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Lists the apps installed on the device so "Open app" does not need a package name typed in. */
final class AppPicker {
    static final String CAR_LAUNCHER = "android.intent.category.CAR_LAUNCHER";

    interface OnPick {
        void picked(String packageName);
    }

    static final class Entry {
        final String label;
        final String packageName;

        Entry(String label, String packageName) {
            this.label = label;
            this.packageName = packageName;
        }
    }

    private AppPicker() {}

    /** Apps that have a launcher entry (phone style or car style), sorted by name, without this app. */
    static List<Entry> launchable(Context context) {
        PackageManager pm = context.getPackageManager();
        Map<String, Entry> byPackage = new LinkedHashMap<String, Entry>();
        for (String category : new String[] {Intent.CATEGORY_LAUNCHER, CAR_LAUNCHER}) {
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(category);
            List<ResolveInfo> found;
            try {
                found = pm.queryIntentActivities(query, 0);
            } catch (RuntimeException e) {
                continue;
            }
            for (ResolveInfo info : found) {
                String pkg = info.activityInfo.packageName;
                if (pkg.equals(context.getPackageName()) || byPackage.containsKey(pkg)) continue;
                CharSequence label = info.loadLabel(pm);
                byPackage.put(pkg, new Entry(label == null ? pkg : label.toString(), pkg));
            }
        }
        List<Entry> list = new ArrayList<Entry>(byPackage.values());
        Collections.sort(list, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                return a.label.toLowerCase(Locale.ROOT).compareTo(b.label.toLowerCase(Locale.ROOT));
            }
        });
        return list;
    }

    static void show(final Activity activity, final Palette p, final OnPick onPick) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Entry> apps = launchable(activity);
                activity.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (activity.isFinishing() || activity.isDestroyed()) return;
                        if (apps.isEmpty()) {
                            Toast.makeText(activity,
                                    "No apps were found. You can type the package name instead.",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        String[] items = new String[apps.size()];
                        for (int i = 0; i < items.length; i++) {
                            items[i] = apps.get(i).label + "  ·  " + apps.get(i).packageName;
                        }
                        new AlertDialog.Builder(activity, dialogTheme(p))
                                .setTitle("Pick an app")
                                .setItems(items, (dialog, which) -> onPick.picked(apps.get(which).packageName))
                                .setNegativeButton("Cancel", null)
                                .show();
                    }
                });
            }
        }).start();
    }

    static int dialogTheme(Palette p) {
        return p.dark ? android.R.style.Theme_Material_Dialog_Alert : android.R.style.Theme_Material_Light_Dialog_Alert;
    }
}
