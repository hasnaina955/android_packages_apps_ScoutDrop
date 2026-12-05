package local.scout.drop;

import android.app.Activity;
import android.view.View;
import android.view.WindowInsets;

/**
 * Keeps a root view clear of the status bar, action bar and navigation bar under enforced
 * edge-to-edge. Measures where the bars really end rather than assuming how far the framework
 * already moved the content.
 */
final class Insets {
    private Insets() {}

    static void fit(Activity activity, View root, int pad) {
        final android.graphics.Insets[] bars = {android.graphics.Insets.NONE};
        root.setOnApplyWindowInsetsListener((v, in) -> {
            bars[0] = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            update(activity, v, pad, bars[0]);
            return in;
        });
        root.getViewTreeObserver().addOnGlobalLayoutListener(() -> update(activity, root, pad, bars[0]));
        root.requestApplyInsets();
    }

    private static void update(Activity activity, View v, int pad, android.graphics.Insets bars) {
        int[] loc = new int[2];
        v.getLocationInWindow(loc);
        int covered = bars.top;
        int id = activity.getResources().getIdentifier("action_bar_container", "id", "android");
        View bar = id == 0 ? null : activity.getWindow().getDecorView().findViewById(id);
        if (bar != null && bar.getVisibility() == View.VISIBLE && bar.getHeight() > 0) {
            int[] b = new int[2];
            bar.getLocationInWindow(b);
            covered = Math.max(covered, b[1] + bar.getHeight());
        }
        int top = pad + Math.max(0, covered - loc[1]);
        int left = pad + bars.left, right = pad + bars.right, bottom = pad + bars.bottom;
        if (v.getPaddingTop() != top || v.getPaddingLeft() != left || v.getPaddingRight() != right || v.getPaddingBottom() != bottom) {
            v.setPadding(left, top, right, bottom);
        }
    }
}
