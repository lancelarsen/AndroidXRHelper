package com.lancelarsen.xrhelper;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.*;

final class DashboardDialog extends Dialog {
    private final LinearLayout content;
    private final TextView heading;

    DashboardDialog(Activity owner, String title) {
        super(owner);
        setOwnerActivity(owner);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));
        setTitle(title);
        setCanceledOnTouchOutside(true);
        LinearLayout layout = new LinearLayout(getContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        FrameLayout header = new FrameLayout(getContext());
        header.setPadding(dp(12), dp(12), dp(12), 0);
        layout.addView(header, -1, -2);

        ScrollView scroll = new ScrollView(getContext());
        content = new LinearLayout(getContext());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(2), dp(20), dp(20));
        scroll.addView(content);
        layout.addView(scroll, -1, -2);
        heading = text(title, 24);
        heading.setFontVariationSettings("'wght' 650");
        heading.setAccessibilityHeading(true);
        heading.setGravity(Gravity.CENTER);
        heading.setPadding(dp(52), 0, dp(52), 0);
        heading.setMaxLines(2);
        heading.setEllipsize(android.text.TextUtils.TruncateAt.END);
        heading.setAutoSizeTextTypeUniformWithConfiguration(16, 24, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        header.addView(heading, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL));

        ImageButton close = new ImageButton(getContext());
        close.setContentDescription("Close");
        close.setImageResource(R.drawable.ic_close);
        close.setBackgroundTintList(null);
        close.setBackground(DashboardLayout.buttonBackground(false));
        close.setPadding(dp(12), dp(12), dp(12), dp(12));
        close.setOnClickListener(v -> cancel());
        header.addView(close, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP | Gravity.RIGHT));
        setContentView(layout);
    }

    private int dp(int value) {
        return Math.round(value * getContext().getResources().getDisplayMetrics().density);
    }

    private TextView text(String value, int size) {
        TextView view = new TextView(getContext());
        view.setTypeface(getContext().getResources().getFont(R.font.outfit));
        view.setFontVariationSettings("'wght' 400");
        view.setTextSize(size);
        view.setTextColor(DashboardLayout.WHITE);
        view.setText(value);
        return view;
    }

    DashboardDialog icon(Drawable icon) {
        if (icon != null && icon.getConstantState() != null) {
            Drawable copy = icon.getConstantState().newDrawable(getContext().getResources()).mutate();
            copy.setBounds(0, 0, dp(42), dp(42));
            heading.setCompoundDrawables(null, copy, null, null);
            heading.setCompoundDrawablePadding(dp(8));
        }
        return this;
    }

    DashboardDialog message(String value) {
        TextView body = text(value, 17);
        body.setPadding(dp(6), dp(10), dp(6), dp(10));
        body.setLineSpacing(0, 1.12f);
        content.addView(body);
        return this;
    }

    void resetSteps() { content.removeAllViews(); }

    DashboardDialog section(String title) {
        TextView label = text(title, 18);
        label.setAccessibilityHeading(true);
        label.setFontVariationSettings("'wght' 650");
        label.setTextColor(DashboardLayout.CYAN);
        label.setPadding(dp(6), dp(16), dp(6), 0);
        content.addView(label);
        return this;
    }

    DashboardDialog status(String value) {
        TextView row = text(value, 16);
        row.setBackground(DashboardLayout.panel(0xff293552, 0xff131933, dp(18)));
        row.setPadding(dp(16), dp(12), dp(16), dp(12));
        row.setLineSpacing(dp(4), 1);
        content.addView(row, -1, -2);
        return this;
    }

    DashboardDialog command(String value) {
        TextView command=text(value,16);
        command.setTypeface(android.graphics.Typeface.MONOSPACE);
        command.setTextColor(DashboardLayout.CYAN);
        command.setTextIsSelectable(true);
        command.setBackground(DashboardLayout.panel(0xff17243b,0xff10192c,dp(12)));
        command.setPadding(dp(8),dp(8),dp(8),dp(8));
        content.addView(command,-1,-2);
        return this;
    }

    DashboardDialog action(String label, Runnable callback) {
        Button button = new Button(getContext());
        button.setAllCaps(false);
        button.setText(label);
        button.setTypeface(getContext().getResources().getFont(R.font.outfit));
        button.setTextColor(DashboardLayout.WHITE);
        button.setFontVariationSettings("'wght' 600");
        button.setTextSize(18);
        button.setBackgroundTintList(null);
        button.setBackground(DashboardLayout.buttonBackground(false));
        button.setMinHeight(dp(52));
        button.setPadding(dp(16), dp(10), dp(16), dp(10));
        button.setOnClickListener(v -> {
            dismiss();
            callback.run();
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(9);
        content.addView(button, params);
        return this;
    }

    DashboardDialog present() {
        show();
        int width = getOwnerActivity().getWindowManager().getCurrentWindowMetrics().getBounds().width();
        getWindow().setLayout(Math.min(dp(460), Math.max(dp(200), width - dp(32))),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        return this;
    }
}
