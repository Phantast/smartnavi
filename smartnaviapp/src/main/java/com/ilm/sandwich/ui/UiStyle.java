package com.ilm.sandwich.ui;

import android.app.Dialog;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.ilm.sandwich.R;

/**
 * SmartNavi 2.6 look for the menu pages: dialogs as rounded cards, and padding for the
 * edge-to-edge system bars (Android 15+ draws every app edge to edge).
 */
public final class UiStyle {

    private UiStyle() {
    }

    /** Dialog with the 2.6 card look. The layout must contain a TextView with id dialogTitle. */
    public static Dialog dialog(Context context, int layoutRes, CharSequence title) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(layoutRes);
        TextView titleView = dialog.findViewById(R.id.dialogTitle);
        if (titleView != null && title != null && title.length() > 0) {
            titleView.setText(title);
            titleView.setVisibility(View.VISIBLE);
        }
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(ContextCompat.getDrawable(context, R.drawable.ui_dialog_bg));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return dialog;
    }

    /** Top bar: push its content below the status bar. */
    public static void padTop(View view) {
        final int base = view.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(v.getPaddingLeft(), base + bars.top, v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });
    }

    /** Bottom bar or last scroll content: keep it above the navigation bar (and the keyboard). */
    public static void padBottom(View view) {
        final int base = view.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.navigationBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), base + bars.bottom);
            return insets;
        });
    }

    /** Full screen overlay: keep its content clear of status bar, cut-out, navigation bar. */
    public static void padSystemBars(View view) {
        final int top = view.getPaddingTop();
        final int bottom = view.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            v.setPadding(v.getPaddingLeft(), top + bars.top, v.getPaddingRight(), bottom + bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(view);
    }
}
