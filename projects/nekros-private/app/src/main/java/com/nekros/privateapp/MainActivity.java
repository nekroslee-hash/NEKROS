package com.nekros.privateapp;

import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.view.*;
import android.view.animation.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity implements BluetoothTransport.Listener {
    private LocalStore db;
    private BluetoothTransport bluetooth;
    private LinearLayout page, content;
    private FrameLayout rootFrame;
    private long activeChat=-1;
    private String activeTitle="";
    private static final int PICK_AVATAR=81, PICK_FILE=82, PICK_PROFILE=83, REQ_BT=84, REQ_WIFI=85, REQ_NOTIFICATIONS=86;
    private long avatarTarget=-1;
    private boolean receivers=false;
    private android.animation.ValueAnimator backgroundAnimator;
    private final int ink=Color.rgb(43,34,55), muted=Color.rgb(130,116,143), pink=Color.rgb(242,126,183), purple=Color.rgb(139,112,205), paper=Color.rgb(255,248,253);

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        db=new LocalStore(this);
        if("NEKROS".equals(db.getSetting("app_title","NEKROS"))||"NEKROS PRIVATE".equals(db.getSetting("app_title","NEKROS")))db.setSetting("app_title","SHARE GAP");
        getWindow().setStatusBarColor(Color.rgb(45,34,57));
        getWindow().setNavigationBarColor(Color.rgb(45,34,57));
        getWindow().getDecorView().setSystemUiVisibility(0);
        bluetooth=new BluetoothTransport(new File(getFilesDir(),"received"),this);
        askPermissionsAndStart();
        home();
    }
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable rounded(int color,int stroke,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));
        if(stroke!=0)d.setStroke(dp(1),stroke);return d;
    }
    private TextView label(String value,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        t.setTypeface(android.graphics.Typeface.create("sans-serif",bold?1:0));return t;
    }
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(0);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    private void animateFloat(View v){v.animate().translationY(-dp(7)).setDuration(1500).setInterpolator(new AccelerateDecelerateInterpolator()).withEndAction(()->v.animate().translationY(0).setDuration(1500).setInterpolator(new AccelerateDecelerateInterpolator()).withEndAction(()->animateFloat(v)).start()).start();}
    private int blend(int a,int b,float f){int r=(int)(Color.red(a)*(1f-f)+Color.red(b)*f),g=(int)(Color.green(a)*(1f-f)+Color.green(b)*f),bl=(int)(Color.blue(a)*(1f-f)+Color.blue(b)*f);return Color.rgb(r,g,bl);}
    private void shell(String subtitle){
        page=vertical();page.setPadding(dp(16),dp(12),dp(16),dp(12));
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.rgb(255,239,249),Color.rgb(246,239,255),Color.rgb(239,247,255)});
        page.setBackground(bg);
        if(backgroundAnimator!=null)backgroundAnimator.cancel();
        backgroundAnimator=android.animation.ValueAnimator.ofFloat(0f,1f);backgroundAnimator.setDuration(5200);backgroundAnimator.setRepeatCount(android.animation.ValueAnimator.INFINITE);backgroundAnimator.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        backgroundAnimator.addUpdateListener(a->{float v=(Float)a.getAnimatedValue();int c1=blend(Color.rgb(255,239,249),Color.rgb(239,247,255),v),c2=blend(Color.rgb(246,239,255),Color.rgb(255,239,249),v);bg.setColors(new int[]{c1,c2,Color.rgb(239,247,255)});});backgroundAnimator.start();
        LinearLayout header=horizontal();
        ImageView logo=new ImageView(this);logo.setImageResource(com.nekros.privateapp.R.drawable.rose_logo);
        logo.setScaleType(ImageView.ScaleType.CENTER_CROP);logo.setBackground(rounded(Color.WHITE,Color.rgb(244,205,229),18));logo.setClipToOutline(true);
        header.addView(logo,lp(dp(48),dp(48)));
        LinearLayout names=vertical();names.setPadding(dp(10),0,0,0);
        names.addView(label("SHARE GAP",19,ink,true));
        names.addView(label(subtitle,11,purple,false));
        header.addView(names,new LinearLayout.LayoutParams(0,-2,1));
        ImageView profile=new ImageView(this);profile.setScaleType(ImageView.ScaleType.CENTER_CROP);profile.setBackground(rounded(Color.WHITE,Color.rgb(244,205,229),30));profile.setClipToOutline(true);String profilePath=db.getSetting("profile_photo_path","");if(!profilePath.isEmpty()&&new File(profilePath).exists())profile.setImageURI(Uri.fromFile(new File(profilePath)));else profile.setImageResource(android.R.drawable.sym_def_app_icon);header.addView(profile,lp(dp(44),dp(44)));
        profile.setOnClickListener(v->profileScreen());
        page.addView(header,lp(-1,dp(54)));
        View line=new View(this);line.setBackgroundColor(Color.rgb(239,215,234));LinearLayout.LayoutParams lineLp=lp(-1,dp(1));lineLp.topMargin=dp(10);lineLp.bottomMargin=dp(10);page.addView(line,lineLp);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        content=vertical();content.setPadding(0,0,0,dp(14));scroll.addView(content);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        rootFrame=new FrameLayout(this);rootFrame.addView(page,new FrameLayout.LayoutParams(-1,-1));
        setContentView(rootFrame);
    }
    private TextView action(String text,Runnable run){
        TextView b=label(text,14,ink,true);b.setGravity(Gravity.CENTER);b.setPadding(dp(14),dp(13),dp(14),dp(13));
        b.setBackground(rounded(Color.WHITE,Color.rgb(242,218,237),18));
        b.setElevation(dp(2));b.setOnClickListener(v->run.run());return b;
    }
    private void gap(LinearLayout target,int h){View v=new View(this);target.addView(v,lp(1,dp(h)));}
    private void heading(String text){TextView t=label(text,17,ink,true);LinearLayout.LayoutParams p=lp(-1,-2);p.topMargin=dp(14);p.bottomMargin=dp(8);content.addView(t,p);}
    private void askPermissionsAndStart(){
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},REQ_NOTIFICATIONS);
        String nearby=Build.VERSION.SDK_INT>=33?"android.permission.NEARBY_WIFI_DEVICES":Manifest.permission.ACCESS_FINE_LOCATION;
        if(checkSelfPermission(nearby)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{nearby},REQ_WIFI);
        else startReceiverService();
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQ_BT);
        else startBluetooth();
    }
    private void startReceiverService(){
        try{Intent i=new Intent(this,LocalReceiveService.class);if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);}catch(Exception e){toast("راه‌اندازی دریافت محلی ناموفق بود");}
    }
    private void startBluetooth(){try{if(BluetoothAdapter.getDefaultAdapter()!=null)bluetooth.start();}catch(Exception e){toast("فعال‌سازی دریافت بلوتوث ناموفق بود");}}
    @Override protected void onResume(){
        super.onResume();IntentFilter f=new IntentFilter();
        f.addAction(LocalReceiveService.ACTION_PEERS);f.addAction(LocalReceiveService.ACTION_PEER_FOUND);
        f.addAction(LocalReceiveService.ACTION_STATUS);f.addAction(LocalReceiveService.ACTION_INCOMING);
        f.addAction(LocalReceiveService.ACTION_OUTBOX_UPDATED);
        try{if(Build.VERSION.SDK_INT>=33)registerReceiver(events,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(events,f);receivers=true;}catch(Exception ignored){}
    }
    @Override protected void onPause(){if(receivers){try{unregisterReceiver(events);}catch(Exception ignored){}receivers=false;}super.onPause();}
    private final BroadcastReceiver events=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){
        String a=i.getAction();
        if(LocalReceiveService.ACTION_PEERS.equals(a))showP2pPeers(i.getStringArrayListExtra("names"),i.getStringArrayListExtra("addresses"));
        else if(LocalReceiveService.ACTION_PEER_FOUND.equals(a)){String n=i.getStringExtra(LocalReceiveService.EXTRA_NAME),h=i.getStringExtra(LocalReceiveService.EXTRA_HOST);if(h!=null){long id=db.ensureChat(n==null?"گوشی نزدیک":n);db.setPeerIp(id,h);db.setPeerAlias(id,n);toast("اتصال آماده شد");if(activeChat>=0)openChat(activeChat,activeTitle);else home();}}
        else if(LocalReceiveService.ACTION_INCOMING.equals(a)){if(activeChat>=0)openChat(activeChat,activeTitle);else home();}
        else if(LocalReceiveService.ACTION_OUTBOX_UPDATED.equals(a)){if(activeChat==i.getLongExtra("chat_id",-1))openChat(activeChat,activeTitle);else if(activeChat<0)home();}
        else if(LocalReceiveService.ACTION_STATUS.equals(a)){String s=i.getStringExtra("status");if(s!=null)toast(s);}
    }};
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}

    private void home(){
        activeChat=-1;shell("پیام‌رسان خصوصی • آفلاین");
        LinearLayout hero=vertical();hero.setGravity(Gravity.CENTER);hero.setPadding(dp(12),dp(12),dp(12),dp(16));
        hero.setBackground(rounded(Color.rgb(255,255,255),Color.rgb(245,218,238),26));
        ImageView heroLogo=new ImageView(this);heroLogo.setImageResource(R.drawable.rose_logo);heroLogo.setScaleType(ImageView.ScaleType.CENTER_CROP);heroLogo.setBackground(rounded(Color.WHITE,Color.rgb(244,205,229),24));heroLogo.setClipToOutline(true);heroLogo.setElevation(dp(4));
        LinearLayout.LayoutParams logoLp=lp(dp(88),dp(88));logoLp.gravity=Gravity.CENTER;logoLp.bottomMargin=dp(8);hero.addView(heroLogo,logoLp);
        TextView sparkle=label("✦   ✿   ✦",18,pink,true);sparkle.setGravity(Gravity.CENTER);hero.addView(sparkle,lp(-1,dp(24)));
        TextView welcome=label("دنیای کوچک SHARE GAP",21,ink,true);welcome.setGravity(Gravity.CENTER);hero.addView(welcome,lp(-1,dp(34)));
        TextView desc=label("با دوستانت، حتی بدون اینترنت حرف بزن",12,muted,false);desc.setGravity(Gravity.CENTER);hero.addView(desc,lp(-1,dp(25)));
        TextView connect=action("⌁   اتصال به گوشی نزدیک",this::connectNearby);LinearLayout.LayoutParams cp=lp(-1,dp(48));cp.topMargin=dp(4);hero.addView(connect,cp);
        content.addView(hero,lp(-1,-2));
        LinearLayout buttons=horizontal();LinearLayout.LayoutParams bp=lp(-1,dp(54));bp.topMargin=dp(12);
        TextView add=action("＋  مخاطب جدید",this::addContact);TextView chats=action("▤  گفت‌وگوها",this::chatList);
        buttons.addView(add,new LinearLayout.LayoutParams(0,-1,1));View spacer=new View(this);buttons.addView(spacer,lp(dp(10),1));buttons.addView(chats,new LinearLayout.LayoutParams(0,-1,1));content.addView(buttons,bp);
        heading("گفت‌وگوهای اخیر");
        List<LocalStore.Chat> all=db.getChats("");
        if(all.isEmpty()){emptyState("هنوز مخاطبی نداری","یک مخاطب اضافه کن یا گوشی نزدیک را پیدا کن.");}
        else for(LocalStore.Chat c:all){contactRow(c,()->openChat(c.id,c.title));}
        addFloatingDoll();
    }
    private void addFloatingDoll(){
        if(rootFrame==null)return;
        boolean girl="girl".equals(db.getSetting("profile_character","girl"));
        CharacterView doll=new CharacterView(this,girl);
        String photo=db.getSetting("profile_photo_path","");
        if(!photo.isEmpty()&&new File(photo).exists())doll.setPhoto(photo);
        doll.setElevation(dp(12));doll.setContentDescription("عروسک متحرک؛ برای جابه‌جایی نگه دار و بکش");
        FrameLayout.LayoutParams params=new FrameLayout.LayoutParams(dp(76),dp(94),Gravity.TOP|Gravity.LEFT);
        params.leftMargin=dp(12);params.topMargin=dp(190);
        rootFrame.addView(doll,params);
        final float[] last={0,0};final float[] origin={0,0};
        doll.setOnTouchListener((v,event)->{
            if(event.getAction()==android.view.MotionEvent.ACTION_DOWN){last[0]=event.getRawX();last[1]=event.getRawY();origin[0]=v.getX();origin[1]=v.getY();return true;}
            if(event.getAction()==android.view.MotionEvent.ACTION_MOVE){
                float nx=origin[0]+event.getRawX()-last[0],ny=origin[1]+event.getRawY()-last[1];
                float maxX=Math.max(0,rootFrame.getWidth()-v.getWidth()),maxY=Math.max(0,rootFrame.getHeight()-v.getHeight());
                v.setX(Math.max(0,Math.min(maxX,nx)));v.setY(Math.max(0,Math.min(maxY,ny)));return true;
            }
            return event.getAction()==android.view.MotionEvent.ACTION_UP||event.getAction()==android.view.MotionEvent.ACTION_CANCEL;
        });
    }
    private void emptyState(String title,String subtitle){
        LinearLayout box=vertical();box.setGravity(Gravity.CENTER);box.setPadding(dp(14),dp(22),dp(14),dp(22));box.setBackground(rounded(Color.rgb(255,255,255),Color.rgb(246,223,239),20));
        TextView t=label("♡",34,pink,true);t.setGravity(Gravity.CENTER);box.addView(t,lp(-1,dp(42)));
        TextView h=label(title,15,ink,true);h.setGravity(Gravity.CENTER);box.addView(h,lp(-1,dp(28)));
        TextView s=label(subtitle,12,muted,false);s.setGravity(Gravity.CENTER);box.addView(s,lp(-1,dp(25)));content.addView(box,lp(-1,-2));
    }
    private void contactRow(LocalStore.Chat c,Runnable click){
        LinearLayout row=horizontal();row.setPadding(dp(10),dp(8),dp(10),dp(8));row.setBackground(rounded(Color.WHITE,Color.rgb(246,225,240),18));
        CharacterView avatar=new CharacterView(this,(c.id%2)==0);String photo=db.getSetting("chat_avatar_"+c.id,"");
        if(photo.length()>0&&new File(photo).exists())avatar.setPhoto(photo);
        row.addView(avatar,lp(dp(54),dp(58)));
        LinearLayout texts=vertical();texts.setPadding(dp(10),0,0,0);
        texts.addView(label(c.title,15,ink,true));texts.addView(label(c.lastMessage==null?"گفت‌وگوی جدید":c.lastMessage,12,muted,false));
        row.addView(texts,new LinearLayout.LayoutParams(0,-2,1));TextView del=label("🗑",18,Color.rgb(205,83,125),true);del.setGravity(Gravity.CENTER);del.setContentDescription("حذف مخاطب");row.addView(del,lp(dp(38),dp(44)));del.setOnClickListener(v->new AlertDialog.Builder(this).setMessage("این مخاطب و تمام پیام‌هایش حذف شوند؟").setNegativeButton("لغو",null).setPositiveButton("حذف",(x,y)->{db.deleteChat(c.id);home();}).show());TextView arrow=label("‹",28,pink,true);row.addView(arrow);
        LinearLayout.LayoutParams p=lp(-1,dp(76));p.bottomMargin=dp(8);content.addView(row,p);row.setOnClickListener(v->click.run());
        row.setOnLongClickListener(v->{new AlertDialog.Builder(this).setItems(new String[]{"تغییر نام","تغییر عکس","حذف مخاطب"},(d,w)->{if(w==0)renameContact(c);else if(w==1){avatarTarget=c.id;pickImage(PICK_AVATAR);}else new AlertDialog.Builder(this).setMessage("این مخاطب و پیام‌هایش حذف شوند؟").setNegativeButton("لغو",null).setPositiveButton("حذف",(x,y)->{db.deleteChat(c.id);home();}).show();}).show();return true;});
    }
    private void chatList(){shell("گفت‌وگوها");heading("همهٔ گفت‌وگوها");List<LocalStore.Chat> all=db.getChats("");if(all.isEmpty())emptyState("گفت‌وگویی نیست","اول یک مخاطب اضافه کن.");else for(LocalStore.Chat c:all)contactRow(c,()->openChat(c.id,c.title));}
    private void profileScreen(){
        shell("پروفایل");
        LinearLayout card=vertical();card.setGravity(Gravity.CENTER);card.setPadding(dp(18),dp(18),dp(18),dp(18));card.setBackground(rounded(Color.WHITE,Color.rgb(245,218,238),24));
        String photo=db.getSetting("profile_photo_path","");ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setBackground(rounded(Color.rgb(255,225,242),0,70));image.setClipToOutline(true);
        if(!photo.isEmpty()&&new File(photo).exists())image.setImageURI(Uri.fromFile(new File(photo)));else image.setImageResource(android.R.drawable.sym_def_app_icon);
        card.addView(image,lp(dp(112),dp(112)));
        EditText name=edit(db.getSetting("display_name","NEKROS"),"نام نمایشی");LinearLayout.LayoutParams np=lp(-1,dp(52));np.topMargin=dp(16);card.addView(name,np);
        TextView save=action("ذخیره نام",()->{String n=name.getText().toString().trim();if(n.isEmpty()){toast("نام را وارد کن");return;}db.setSetting("display_name",n);toast("نام ذخیره شد");home();});
        LinearLayout.LayoutParams sp=lp(-1,dp(48));sp.topMargin=dp(10);card.addView(save,sp);
        TextView change=action("تغییر عکس پروفایل",()->pickImage(PICK_PROFILE));LinearLayout.LayoutParams ch=lp(-1,dp(48));ch.topMargin=dp(8);card.addView(change,ch);
        TextView reset=action("انتخاب شخصیت کارتونی",()->new AlertDialog.Builder(this).setTitle("شخصیت پروفایل").setItems(new String[]{"پسر","دختر"},(d,w)->{db.setSetting("profile_character",w==0?"boy":"girl");home();}).show());
        LinearLayout.LayoutParams rp=lp(-1,dp(48));rp.topMargin=dp(8);card.addView(reset,rp);
        content.addView(card,lp(-1,-2));
    }
    private EditText edit(String value,String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setText(value);e.setHint(hint);e.setTextColor(ink);e.setHintTextColor(muted);e.setPadding(dp(14),0,dp(14),0);e.setBackground(rounded(paper,Color.rgb(239,214,233),16));return e;}
    private void addContact(){
        EditText name=edit("","نام مخاطب");EditText ip=edit("","IP گوشی (اختیاری)");
        LinearLayout form=vertical();form.setPadding(dp(8),dp(8),dp(8),0);form.addView(name,lp(-1,dp(50)));gap(form,8);form.addView(ip,lp(-1,dp(50)));
        new AlertDialog.Builder(this).setTitle("مخاطب جدید").setView(form).setNegativeButton("لغو",null).setPositiveButton("افزودن",(d,w)->{
            String n=name.getText().toString().trim(),host=ip.getText().toString().trim();if(n.isEmpty()){toast("نام مخاطب لازم است");return;}
            long id=db.ensureChat(n);if(!host.isEmpty())db.setPeerIp(id,host);db.setPeerAlias(id,n);openChat(id,n);
        }).setNeutralButton("انتخاب بلوتوث",(d,w)->addBluetoothContact()).show();
    }
    private void renameContact(LocalStore.Chat c){EditText e=edit(c.title,"نام جدید");new AlertDialog.Builder(this).setTitle("تغییر نام مخاطب").setView(e).setNegativeButton("لغو",null).setPositiveButton("ذخیره",(d,w)->{String n=e.getText().toString().trim();if(!n.isEmpty())db.renameChat(c.id,n);home();}).show();}
    private void connectNearby(){
        Intent i=new Intent(this,LocalReceiveService.class);i.setAction(LocalReceiveService.ACTION_DISCOVER);
        try{if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);toast("در حال جست‌وجوی گوشی‌های نزدیک…");}catch(Exception e){toast("جست‌وجوی گوشی نزدیک شروع نشد");}
    }
    private void showP2pPeers(ArrayList<String> names,ArrayList<String> addresses){
        if(names==null||addresses==null||names.isEmpty()){toast("گوشی سازگار پیدا نشد؛ هر دو گوشی باید NEKROS داشته باشند");return;}
        String[] items=new String[names.size()];for(int x=0;x<items.length;x++)items[x]=names.get(x);
        new AlertDialog.Builder(this).setTitle("گوشی‌های نزدیک").setItems(items,(d,w)->{
            Intent i=new Intent(this,LocalReceiveService.class);i.setAction(LocalReceiveService.ACTION_CONNECT);i.putExtra(LocalReceiveService.EXTRA_ADDRESS,addresses.get(w));
            if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);toast("درخواست اتصال فرستاده شد");
        }).setNegativeButton("بستن",null).show();
    }
    private void addBluetoothContact(){
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQ_BT);return;}
        try{
            BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();if(a==null){toast("بلوتوث در این گوشی موجود نیست");return;}
            if(!a.isEnabled()){startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),REQ_BT);return;}
            Set<BluetoothDevice> paired=a.getBondedDevices();if(paired==null||paired.isEmpty()){toast("اول دو گوشی را از تنظیمات بلوتوث جفت کن");return;}
            ArrayList<BluetoothDevice> list=new ArrayList<>(paired);String[] labels=new String[list.size()];
            for(int i=0;i<list.size();i++){BluetoothDevice x=list.get(i);labels[i]=(x.getName()==null?"گوشی بلوتوث":x.getName());}
            new AlertDialog.Builder(this).setTitle("انتخاب گوشی جفت‌شده").setItems(labels,(d,w)->{
                BluetoothDevice x=list.get(w);String n=x.getName()==null?"گوشی بلوتوث":x.getName();long id=db.ensureChat(n);db.setPeerBluetooth(id,x.getAddress());db.setPeerAlias(id,n);openChat(id,n);
            }).setNegativeButton("لغو",null).show();
        }catch(SecurityException e){toast("مجوز بلوتوث لازم است");}
    }
    private void openChat(long id,String title){
        activeChat=id;activeTitle=title;shell(title);
        LinearLayout top=horizontal();TextView back=action("‹",this::home);top.addView(back,lp(dp(48),dp(42)));
        TextView name=label(title,17,ink,true);name.setPadding(dp(10),0,0,0);top.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        TextView add=action("⋮",()->chatMenu(id,title));top.addView(add,lp(dp(48),dp(42)));content.addView(top,lp(-1,dp(48)));
        TextView connection=label(connectionLabel(id),11,purple,false);connection.setPadding(dp(8),dp(6),dp(8),dp(6));connection.setBackground(rounded(Color.rgb(255,255,255),Color.rgb(243,220,238),14));LinearLayout.LayoutParams cpl=lp(-1,-2);cpl.topMargin=dp(8);content.addView(connection,cpl);
        List<LocalStore.Message> messages=db.getMessages(id);
        for(LocalStore.Message m:messages){
            boolean out=m.outgoing;LinearLayout row=horizontal();row.setGravity(out?Gravity.RIGHT:Gravity.LEFT);
            TextView bubble=label(m.body==null?"":m.body,14,ink,false);bubble.setPadding(dp(13),dp(10),dp(13),dp(10));bubble.setMaxWidth((int)(getResources().getDisplayMetrics().widthPixels*.78));
            bubble.setBackground(rounded(out?Color.rgb(255,222,240):Color.WHITE,Color.rgb(242,218,237),18));
            if(m.attachment!=null&&!m.attachment.isEmpty()){
                bubble.setText("▧  "+new File(m.attachment).getName()+"\n"+(out?"ارسال‌شده/در صف":"دریافت‌شده"));
                bubble.setOnClickListener(v->openAttachment(m.attachment));
                bubble.setOnLongClickListener(v->{new AlertDialog.Builder(this).setItems(new String[]{"باز کردن فایل","ذخیره در دانلودها","حذف پیام"},(d,w)->{if(w==0)openAttachment(m.attachment);else if(w==1)saveDownload(new File(m.attachment));else{db.deleteMessage(m.id);openChat(id,title);}}).show();return true;});
            }else bubble.setOnLongClickListener(v->{new AlertDialog.Builder(this).setMessage("این پیام حذف شود؟").setNegativeButton("لغو",null).setPositiveButton("حذف",(d,w)->{db.deleteMessage(m.id);openChat(id,title);}).show();return true;});
            row.addView(bubble);LinearLayout.LayoutParams rlp=lp(-1,-2);rlp.topMargin=dp(5);content.addView(row,rlp);
        }
        LinearLayout composer=horizontal();composer.setPadding(dp(7),dp(5),dp(7),dp(5));composer.setBackground(rounded(Color.WHITE,Color.rgb(239,214,233),22));
        TextView file=label("＋",24,pink,true);file.setGravity(Gravity.CENTER);composer.addView(file,lp(dp(38),dp(44)));file.setOnClickListener(v->pickFile());
        EditText input=edit("پیام بنویس…","پیام بنویس…");composer.addView(input,new LinearLayout.LayoutParams(0,dp(44),1));
        TextView send=label("➤",22,purple,true);send.setGravity(Gravity.CENTER);composer.addView(send,lp(dp(42),dp(44)));send.setOnClickListener(v->{String body=input.getText().toString().trim();if(!body.isEmpty()){input.setText("");sendMessage(id,title,body);}});
        LinearLayout.LayoutParams clp=lp(-1,dp(56));clp.topMargin=dp(10);content.addView(composer,clp);
    }
    private String connectionLabel(long id){if(!db.getPeerIp(id).isEmpty())return "● اتصال محلی Wi‑Fi";if(!db.getPeerBluetooth(id).isEmpty())return "● گوشی جفت‌شده با Bluetooth";return "○ هنوز روش اتصال تنظیم نشده";}
    private void chatMenu(long id,String title){new AlertDialog.Builder(this).setItems(new String[]{"تنظیم اتصال Wi‑Fi","اتصال Bluetooth","ارسال فایل","تغییر نام","حذف گفت‌وگو"},(d,w)->{if(w==0)configureWifi(id,title);else if(w==1)configureBluetooth(id,title);else if(w==2){activeChat=id;activeTitle=title;pickFile();}else if(w==3){LocalStore.Chat c=new LocalStore.Chat();c.id=id;c.title=title;renameContact(c);}else new AlertDialog.Builder(this).setMessage("گفت‌وگو حذف شود؟").setNegativeButton("لغو",null).setPositiveButton("حذف",(x,y)->{db.deleteChat(id);home();}).show();}).show();}
    private void configureWifi(long id,String title){EditText e=edit(db.getPeerIp(id),"IP گوشی مقصد");new AlertDialog.Builder(this).setTitle("اتصال Wi‑Fi").setMessage("هر دو گوشی باید به یک شبکهٔ Wi‑Fi یا نقطهٔ اتصال وصل باشند. اینترنت لازم نیست.").setView(e).setNegativeButton("لغو",null).setPositiveButton("ذخیره",(d,w)->{String ip=e.getText().toString().trim();if(ip.isEmpty()){toast("IP را وارد کن");return;}db.setPeerIp(id,ip);db.setPeerAlias(id,title);openChat(id,title);}).show();}
    private void configureBluetooth(long id,String title){if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQ_BT);return;}try{BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();if(a==null||!a.isEnabled()){toast("بلوتوث را روشن کن");return;}Set<BluetoothDevice> paired=a.getBondedDevices();ArrayList<BluetoothDevice> list=new ArrayList<>(paired);String[] names=new String[list.size()];for(int i=0;i<list.size();i++)names[i]=list.get(i).getName();new AlertDialog.Builder(this).setTitle("انتخاب گوشی بلوتوث").setItems(names,(d,w)->{db.setPeerBluetooth(id,list.get(w).getAddress());db.setPeerIp(id,"");openChat(id,title);}).show();}catch(Exception e){toast("دسترسی بلوتوث ناموفق بود");}}
    private void sendMessage(long id,String title,String body){
        String ip=db.getPeerIp(id),mac=db.getPeerBluetooth(id);
        if(!ip.isEmpty()){
            db.addMessage(id,body,true,null);
            db.enqueueOutgoing(id,ip,db.getPeerAlias(id).isEmpty()?title:db.getPeerAlias(id),db.getSetting("display_name","NEKROS"),body,null,null);
            OutboxWorker.schedule(this);openChat(id,title);return;
        }
        if(!mac.isEmpty()){db.addMessage(id,body,true,null);sendBluetoothMessage(id,title,mac,body);return;}
        new AlertDialog.Builder(this).setTitle("روش اتصال").setItems(new String[]{"تنظیم Wi‑Fi","انتخاب Bluetooth","جست‌وجوی گوشی نزدیک"},(d,w)->{if(w==0)configureWifi(id,title);else if(w==1)configureBluetooth(id,title);else connectNearby();}).show();
    }
    private void sendBluetoothMessage(long id,String title,String mac,String body){
        try{if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQ_BT);return;}
            BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();BluetoothDevice device=a.getRemoteDevice(mac);bluetooth.sendMessage(device,db.getSetting("display_name","NEKROS"),body);openChat(id,title);
        }catch(Exception e){toast("ارسال بلوتوث ناموفق بود؛ اتصال جفت‌شده را بررسی کن");}
    }
    private void pickFile(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK_FILE);}
    private void pickImage(int request){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,request);}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(request==REQ_BT&&result==RESULT_OK){startBluetooth();return;}if(result!=RESULT_OK||data==null||data.getData()==null)return;
        if(request==PICK_PROFILE||request==PICK_AVATAR){try{String target=request==PICK_PROFILE?"profile_photo.jpg":"avatar_"+avatarTarget+".jpg";File f=new File(getFilesDir(),target);copyUri(data.getData(),f);if(request==PICK_PROFILE)db.setSetting("profile_photo_path",f.getAbsolutePath());else db.setSetting("chat_avatar_"+avatarTarget,f.getAbsolutePath());if(activeChat>=0)openChat(activeChat,activeTitle);else home();}catch(Exception e){toast("ذخیره تصویر ناموفق بود");}return;}
        if(request==PICK_FILE&&activeChat>=0){try{String name="file_"+System.currentTimeMillis();Cursor c=getContentResolver().query(data.getData(),null,null,null,null);if(c!=null){if(c.moveToFirst()){int k=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(k>=0)name=c.getString(k);}c.close();}File dir=new File(getFilesDir(),"outgoing");dir.mkdirs();File f=new File(dir,System.currentTimeMillis()+"_"+name.replaceAll("[\\\\/:*?\"<>|]","_"));copyUri(data.getData(),f);sendFile(activeChat,activeTitle,f,name);}catch(Exception e){toast("خواندن فایل انتخاب‌شده ناموفق بود");}}
    }
    private void copyUri(Uri uri,File target)throws Exception{try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(target)){if(in==null)throw new IOException("open failed");byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}}
    private void sendFile(long id,String title,File file,String name){
        String ip=db.getPeerIp(id),mac=db.getPeerBluetooth(id);
        if(!ip.isEmpty()){db.addMessage(id,"فایل: "+name,true,file.getAbsolutePath());db.enqueueOutgoing(id,ip,db.getPeerAlias(id).isEmpty()?title:db.getPeerAlias(id),db.getSetting("display_name","NEKROS"),null,file.getAbsolutePath(),name);OutboxWorker.schedule(this);openChat(id,title);return;}
        if(!mac.isEmpty()){try{if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQ_BT);return;}BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();bluetooth.sendFile(a.getRemoteDevice(mac),db.getSetting("display_name","NEKROS"),file,name);db.addMessage(id,"فایل: "+name,true,file.getAbsolutePath());openChat(id,title);}catch(Exception e){toast("ارسال فایل با بلوتوث ناموفق بود");}return;}
        new AlertDialog.Builder(this).setTitle("ارسال فایل").setItems(new String[]{"ارسال با Wi‑Fi","ارسال با Bluetooth"},(d,w)->{if(w==0)configureWifi(id,title);else configureBluetooth(id,title);}).show();
    }
    private void openAttachment(String path){try{File f=new File(path);Uri uri=FileProvider.getUriForFile(this,getPackageName()+".fileprovider",f);String ext=android.webkit.MimeTypeMap.getFileExtensionFromUrl(f.getName());String mime=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(uri,mime==null?"application/octet-stream":mime);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(i,"باز کردن فایل"));}catch(Exception e){toast("برنامه‌ای برای بازکردن فایل پیدا نشد");}}
    private void saveDownload(File source){
        if(source==null||!source.exists()){toast("فایل پیدا نشد");return;}Uri uri=null;
        try{ContentValues values=new ContentValues();values.put(MediaStore.MediaColumns.DISPLAY_NAME,source.getName());values.put(MediaStore.MediaColumns.MIME_TYPE,"application/octet-stream");if(Build.VERSION.SDK_INT>=29)values.put(MediaStore.MediaColumns.RELATIVE_PATH,android.os.Environment.DIRECTORY_DOWNLOADS+"/NEKROS");uri=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);if(uri==null)throw new IOException("create failed");try(InputStream in=new FileInputStream(source);OutputStream out=getContentResolver().openOutputStream(uri)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}toast("فایل در پوشهٔ دانلودها ذخیره شد");}catch(Exception e){if(uri!=null)getContentResolver().delete(uri,null,null);toast("ذخیره فایل ناموفق بود");}}
    private void showP2pPeersRefresh(){connectNearby();}
    @Override public void onMessage(String peer,String body){runOnUiThread(()->{long id=db.ensureChat(peer);db.setPeerAlias(id,peer);db.addMessage(id,body,false,null);if(activeChat==id)openChat(id,peer);else home();});}
    @Override public void onFile(String peer,File file){runOnUiThread(()->{long id=db.ensureChat(peer);db.setPeerAlias(id,peer);db.addMessage(id,"فایل دریافت شد",false,file.getAbsolutePath());if(activeChat==id)openChat(id,peer);else home();});}
    @Override public void onState(String state){runOnUiThread(()->toast(state));}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);boolean granted=results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED;if(request==REQ_WIFI){if(granted)startReceiverService();else toast("برای Wi‑Fi Direct مجوز دستگاه‌های نزدیک لازم است");}else if(request==REQ_BT){if(granted)startBluetooth();else toast("برای Bluetooth مجوز اتصال لازم است");}}
    @Override public void onBackPressed(){if(activeChat>=0){home();return;}super.onBackPressed();}
    @Override protected void onDestroy(){if(bluetooth!=null)bluetooth.stop();if(db!=null)db.close();super.onDestroy();}
}
