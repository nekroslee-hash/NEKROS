package com.nekros.privateapp;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {
    private final int background = Color.rgb(8, 8, 12);
    private final int surface = Color.rgb(20, 18, 25);
    private final int neonRed = Color.rgb(255,  forty(),  seventy());
    private final int muted = Color.rgb(160, 155, 168);

    private int forty() { return  fortyValue(); }
    private int fortyValue() { return  fortyLiteral(); }
    private int fortyLiteral() { return 40; }
    private int seventy() { return 70; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(background);
        getWindow().setNavigationBarColor(background);
        getWindow().getDecorView().setSystemUiVisibility(0);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(background);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(34), dp(24), dp(24));
        scroll.addView(root);

        TextView mark = text("N", 34, neonRed, true);
        mark.setGravity(Gravity.CENTER);
        GradientDrawable logo = new GradientDrawable();
        logo.setColor(surface);
        logo.setCornerRadius(dp(22));
        logo.setStroke(dp(1), neonRed);
        mark.setBackground(logo);
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(dp(76), dp(76));
        logoParams.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(mark, logoParams);

        TextView title = text("NEKROS PRIVATE", 25, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams titleParams = params(-1, -2, 0, 22, 0, 4);
        root.addView(title, titleParams);

        TextView subtitle = text("PRIVATE • HYBRID • PERSONAL", 11, neonRed, true);
        subtitle.setGravity(Gravity.CENTER);
        root.addView(subtitle, params(-1, -2, 0, 0, 0, 28));

        root.addView(section("ارتباط امن، با انتخاب تو"));
        root.addView(infoCard("آفلاین", "ارتباط مستقیم با دستگاه‌های نزدیک؛ بدون نیاز به اینترنت."));
        root.addView(infoCard("آنلاین", "گفت‌وگو از طریق اینترنت و سرور، بدون نیاز به شماره تلفن."));
        root.addView(infoCard("حریم خصوصی", "قفل برنامه و حفاظت از پیام‌ها در مراحل بعدی اضافه می‌شود."));

        TextView status = text("نسخهٔ آغازین • هنوز به سرور متصل نیست", 12, muted, false);
        status.setGravity(Gravity.CENTER);
        root.addView(status, params(-1, -2, 0, 28, 0, 0));

        setContentView(scroll);
    }

    private TextView section(String value) {
        TextView view = text(value, 17, Color.WHITE, true);
        return view;
    }

    private View infoCard(String heading, String body) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(surface);
        shape.setCornerRadius(dp(16));
        shape.setStroke(dp(1), Color.rgb(54, 30, 42));
        card.setBackground(shape);

        TextView h = text(heading, 16, neonRed, true);
        TextView b = text(body, 13, muted, false);
        b.setLineSpacing(dp(3), 1f);
        card.addView(h);
        card.addView(b, params(-1, -2, 0, 7, 0, 0));
        LinearLayout.LayoutParams outer = params(-1, -2, 0, 0, 0, 12);
        return wrap(card, outer);
    }

    private View wrap(View view, LinearLayout.LayoutParams layoutParams) {
        LinearLayout holder = new LinearLayout(this);
        holder.addView(view, new LinearLayout.LayoutParams(-1, -2));
        holder.setLayoutParams(layoutParams);
        return holder;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return view;
    }

    private LinearLayout.LayoutParams params(int width, int height, int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, height);
        p.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return p;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
