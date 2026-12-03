package com.nekros.privateapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class MainActivity extends Activity {
    private final int bg = Color.rgb(8, 8, 12);
    private final int panel = Color.rgb(22, 19, 27);
    private final int red = Color.rgb(255, 45, 75);
    private final int muted = Color.rgb(166, 160, 174);
    private LocalStore store;
    private LinearLayout root;
    private LinearLayout content;
    private EditText search;
    private long openedChat = -1;
    private String openedTitle = "";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        store = new LocalStore(this);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(0);
        showHome();
    }

    private void base(String title, String subtitle) {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(22), dp(18), dp(12));
        root.setBackgroundColor(bg);
        TextView brand = label("N  NEKROS PRIVATE", 20, Color.WHITE, true);
        root.addView(brand);
        TextView sub = label(subtitle, 12, red, true);
        root.addView(sub, lp(-1,-2,0,5,0,18));
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        root.addView(content, new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
    }

    private void showHome() {
        openedChat = -1;
        base("","کاملاً آفلاین • اطلاعات فقط روی این دستگاه");
        TextView heading = label("گفت‌وگوها", 23, Color.WHITE, true);
        content.addView(heading, lp(-1,-2,0,0,0,12));
        search = new EditText(this);
        search.setSingleLine(true);
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(muted);
        search.setHint("جست‌وجوی گفت‌وگو...");
        search.setTextSize(14);
        styleField(search);
        content.addView(search, lp(-1,dp(48),0,0,0,12));
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        content.addView(scroll, new LinearLayout.LayoutParams(-1,0,1));
        Runnable refresh = () -> {
            list.removeAllViews();
            List<LocalStore.Chat> chats = store.getChats(search.getText().toString());
            if (chats.isEmpty()) {
                list.addView(card("هنوز گفت‌وگویی نداری","با دکمهٔ پایین یک گفت‌وگوی محلی یا گروه بساز."));
            }
            for (LocalStore.Chat c : chats) {
                TextView item = label((c.group ? "▣  " : "●  ") + c.title + "\n" + c.lastMessage, 15, Color.WHITE, true);
                item.setPadding(dp(16),dp(15),dp(16),dp(15));
                item.setBackground(shape(panel,14,Color.rgb(55,34,45)));
                list.addView(item, lp(-1,-2,0,0,0,9));
                item.setOnClickListener(v -> openChat(c.id,c.title));
            }
        };
        refresh.run();
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int st,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) { refresh.run(); }
            public void afterTextChanged(Editable e) {}
        });
        addAction(content,"＋  گفت‌وگوی جدید",v -> createChat(false));
        addAction(content,"＋  ساخت گروه",v -> createChat(true));
        addAction(content,"⚙  تنظیمات و نمایه",v -> showSettings());
    }

    private void createChat(boolean group) {
        EditText name = new EditText(this);
        name.setHint(group ? "نام گروه" : "نام مخاطب");
        new AlertDialog.Builder(this).setTitle(group ? "ساخت گروه محلی" : "گفت‌وگوی محلی جدید")
                .setView(name).setNegativeButton("لغو",null)
                .setPositiveButton("ساخت", (d,w) -> {
                    String value = name.getText().toString().trim();
                    if (value.isEmpty()) value = group ? "گروه جدید" : "مخاطب جدید";
                    long id = store.createChat(value,group);
                    openChat(id,value);
                }).show();
    }

    private void openChat(long id,String title) {
        openedChat=id; openedTitle=title;
        base("","گفت‌وگوی محلی • " + title);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = label("‹",32,red,true);
        top.addView(back,lp(dp(40),dp(45),0,0,0,0));
        back.setOnClickListener(v -> showHome());
        top.addView(label(title,19,Color.WHITE,true));
        content.addView(top);
        ScrollView scroll = new ScrollView(this);
        LinearLayout messages = new LinearLayout(this);
        messages.setOrientation(LinearLayout.VERTICAL);
        messages.setPadding(0,dp(10),0,dp(10));
        scroll.addView(messages);
        content.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        for (LocalStore.Message m : store.getMessages(id)) {
            TextView bubble = label(m.body.isEmpty() ? "📎 فایل پیوست" : m.body,15,Color.WHITE,false);
            bubble.setPadding(dp(14),dp(11),dp(14),dp(11));
            bubble.setBackground(shape(m.outgoing ? Color.rgb(83,22,39) : panel,16,m.outgoing ? red : Color.rgb(65,60,70)));
            LinearLayout row = new LinearLayout(this);
            row.setGravity(m.outgoing ? Gravity.RIGHT : Gravity.LEFT);
            row.addView(bubble);
            messages.addView(row,lp(-1,-2,0,0,0,8));
        }
        LinearLayout composer = new LinearLayout(this);
        composer.setGravity(Gravity.CENTER_VERTICAL);
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("پیام...");
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(muted);
        styleField(input);
        composer.addView(input,new LinearLayout.LayoutParams(0,dp(48),1));
        TextView send = label("ارسال",14,Color.WHITE,true);
        send.setGravity(Gravity.CENTER);
        send.setBackground(shape(red,12,red));
        composer.addView(send,lp(dp(68),dp(46),dp(7),0,0,0));
        send.setOnClickListener(v -> {
            String value=input.getText().toString().trim();
            if(value.isEmpty()) return;
            store.addMessage(id,value,true,null);
            openChat(id,title);
        });
        content.addView(composer,lp(-1,-2,0,8,0,0));
        TextView attach = label("＋ پیوست فایل (در حال آماده‌سازی)",12,muted,false);
        content.addView(attach,lp(-1,-2,0,8,0,0));
    }

    private void showSettings() {
        base("","تنظیمات محلی");
        content.addView(label("نمایهٔ این دستگاه",20,Color.WHITE,true));
        EditText display = new EditText(this);
        display.setText(store.getSetting("display_name","کاربر NEKROS"));
        display.setHint("نام نمایشی");
        styleField(display);
        content.addView(display,lp(-1,dp(50),0,12,0,10));
        addAction(content,"ذخیرهٔ نام نمایشی",v -> {
            store.setSetting("display_name",display.getText().toString().trim());
            Toast.makeText(this,"نام روی همین دستگاه ذخیره شد.",Toast.LENGTH_SHORT).show();
        });
        content.addView(card("حالت برنامه","این نسخه کاملاً آفلاین است. حساب اینترنتی، شماره تلفن و Gmail ندارد."));
        content.addView(card("حریم خصوصی","قفل PIN/اثر انگشت و رمزگذاری پایگاه داده باید پیش از انتشار نهایی اضافه و آزمایش شوند."));
        content.addView(card("اتصال به دستگاه دیگر","مرحلهٔ بعد: کشف دستگاه نزدیک و انتقال مستقیم از طریق Wi‑Fi محلی و بلوتوث."));
        addAction(content,"بازگشت",v -> showHome());
    }

    private View card(String title,String body) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(15),dp(14),dp(15),dp(14));
        box.setBackground(shape(panel,14,Color.rgb(55,34,45)));
        box.addView(label(title,15,red,true));
        box.addView(label(body,13,muted,false),lp(-1,-2,0,6,0,0));
        return wrap(box,lp(-1,-2,0,0,0,10));
    }

    private void addAction(LinearLayout parent,String title,View.OnClickListener click) {
        TextView button=label(title,14,Color.WHITE,true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(12),dp(13),dp(12),dp(13));
        button.setBackground(shape(Color.rgb(48,20,32),13,red));
        parent.addView(button,lp(-1,-2,0,0,0,9));
        button.setOnClickListener(click);
    }

    private TextView label(String value,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL)); return t;
    }
    private void styleField(EditText e) {
        e.setPadding(dp(12),0,dp(12),0);
        e.setBackground(shape(panel,12,Color.rgb(75,45,58)));
    }
    private GradientDrawable shape(int color,int radius,int stroke) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); d.setStroke(dp(1),stroke); return d;
    }
    private View wrap(View v,LinearLayout.LayoutParams p) {
        LinearLayout holder=new LinearLayout(this); holder.addView(v,new LinearLayout.LayoutParams(-1,-2)); holder.setLayoutParams(p); return holder;
    }
    private LinearLayout.LayoutParams lp(int w,int h,int l,int t,int r,int b) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h); p.setMargins(dp(l),dp(t),dp(r),dp(b)); return p;
    }
    private int dp(int v) { return (int)(v*getResources().getDisplayMetrics().density+0.5f); }
}
