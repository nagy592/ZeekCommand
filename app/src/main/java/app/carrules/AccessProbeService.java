package app.carrules;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * ACCESS PROBE: a plain Android accessibility service, used only to find out whether this app can read the
 * label/id of a button on screen after you tap it. It is off by default; the system only ever asks it
 * about clicks and screen changes, and it never performs a click, a gesture, or any other action itself.
 * Everything it sees is written to {@link AccessProbe}, in memory only, and only while a probe test on the
 * CAR PROBE screen has capturing turned on.
 *
 * Enable it from the car's own Settings > Accessibility (or Settings > Apps > ZeekCommand > Accessibility);
 * this app cannot turn it on for itself. Turning it off there stops it completely.
 */
public final class AccessProbeService extends AccessibilityService {

    @Override
    protected void onServiceConnected() {
        AccessibilityServiceInfo info = new AccessibilityServiceInfo();
        info.eventTypes = AccessibilityEvent.TYPE_VIEW_CLICKED | AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC;
        info.flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
                | AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
                | AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS;
        info.notificationTimeout = 50;
        try {
            setServiceInfo(info);
        } catch (Throwable ignored) {
            // A head unit that refuses part of this config still gets the rest; onAccessibilityEvent below
            // simply sees less (e.g. no view ids) if some flags did not take.
        }
        AccessProbe.serviceConnected(true);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        try {
            int type = event.getEventType();
            if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                AccessProbe.windowChanged(stringOf(event.getPackageName()), event.getClassName());
            } else if (type == AccessibilityEvent.TYPE_VIEW_CLICKED) {
                reportClick(event);
            }
        } catch (Throwable ignored) {
            // A probe tool must never crash the system's accessibility dispatch.
        }
    }

    private void reportClick(AccessibilityEvent event) {
        AccessibilityNodeInfo node = event.getSource();
        try {
            String pkg = stringOf(event.getPackageName());
            CharSequence cls = event.getClassName();
            String viewId = null;
            CharSequence text = null;
            CharSequence desc = null;
            boolean clickable = false;
            Boolean checkable = null;
            Boolean checked = null;
            Rect bounds = null;
            if (node != null) {
                viewId = node.getViewIdResourceName();
                text = node.getText();
                desc = node.getContentDescription();
                clickable = node.isClickable();
                if (node.isCheckable()) {
                    checkable = Boolean.TRUE;
                    checked = node.isChecked() ? Boolean.TRUE : Boolean.FALSE;
                }
                bounds = new Rect();
                node.getBoundsInScreen(bounds);
            } else if (!event.getText().isEmpty()) {
                text = event.getText().get(0);
                desc = event.getContentDescription();
            }
            AccessProbe.clicked(pkg, cls, viewId, text, desc, bounds, clickable, checkable, checked);
        } finally {
            if (node != null) node.recycle();
        }
    }

    private static String stringOf(CharSequence s) {
        return s == null ? null : s.toString();
    }

    @Override
    public void onInterrupt() {
        // Nothing is held open that needs releasing here.
    }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        AccessProbe.serviceConnected(false);
        return super.onUnbind(intent);
    }
}
