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
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity implements BluetoothTransport.Listener {
    private LocalStore db;
    private BluetoothTransport bluetooth;
    private FrameLayout root;
    private LinearLayout page,body;
    private long activeChat=-1;
    private String activeTitle="";
    private boolean receiverRegistered=false;
    private static final int PICK_PROFILE=81,PICK_FILE=82,REQ_BT=84,REQ_WIFI=85,REQ_NOTIFICATIONS=86;
    private final int white=Color.WHITE,ink=Color.rgb(248,244,255),muted=Color.rgb(190,178,218),violet=Color.rgb(174,126,255),deep=Color.rgb(17,9,39);
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private LinearLayout vertical(){LinearLayout x=new LinearLayout(this);x.setOrientation(1);return x;}
    private LinearLayout horizontal(){LinearLayout x=new LinearLayout(this);x.setOrientation(0);x.setGravity(Gravity.CENTER_VERTICAL);return x;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    private GradientDrawable shape(int color,int stroke,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
    private TextView text(String value,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setTypeface(android.graphics.Typeface.create("sans-serif",bold?1:0));return t;}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);db=new LocalStore(this);
        if(db.getSetting("display_name","").equals("کاربر NEKROS")||db.getSetting("display_name","").equals("NEKROS"))db.setSetting("display_name","ALL SHARE");
        getWindow().setStatusBarColor(Color.rgb(22,10,49));getWindow().setNavigationBarColor(Color.rgb(22,10,49));
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        bluetooth=new BluetoothTransport(new File(getFilesDir(),"received"),this);
        permissions();home();
    }
    private void permissions(){
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},REQ_NOTIFICATIONS);
        String p=Build.VERSION.SDK_INT>=33?"android.permission.NEARBY_WIFI_DEVICES":Manifest.permission.ACCESS_FINE_LOCATION;
        if(checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{p},REQ_WIFI);else startReceiver();
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQ_BT);else startBluetooth();
    }
    private void startReceiver(){try{Intent i=new Intent(this,LocalReceiveService.class);if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);}catch(Exception e){toast("راه‌اندازی دریافت محلی ناموفق بود");}}
    private void startBluetooth(){try{if(BluetoothAdapter.getDefaultAdapter()!=null)bluetooth.start();}catch(Exception e){toast("راه‌اندازی بلوتوث ناموفق بود");}}
    @Override protected void onResume(){super.onResume();IntentFilter f=new IntentFilter();f.addAction(LocalReceiveService.ACTION_PEERS);f.addAction(LocalReceiveService.ACTION_PEER_FOUND);f.addAction(LocalReceiveService.ACTION_STATUS);f.addAction(LocalReceiveService.ACTION_INCOMING);f.addAction(LocalReceiveService.ACTION_OUTBOX_UPDATED);try{if(Build.VERSION.SDK_INT>=33)registerReceiver(events,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(events,f);receiverRegistered=true;}catch(Exception ignored){}}
    @Override protected void onPause(){if(receiverRegistered){try{unregisterReceiver(events);}catch(Exception ignored){}receiverRegistered=false;}super.onPause();}
    private final BroadcastReceiver events=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){String a=i.getAction();if(LocalReceiveService.ACTION_PEERS.equals(a))showPeers(i.getStringArrayListExtra("names"),i.getStringArrayListExtra("addresses"));else if(LocalReceiveService.ACTION_PEER_FOUND.equals(a)){String n=i.getStringExtra(LocalReceiveService.EXTRA_NAME),h=i.getStringExtra(LocalReceiveService.EXTRA_HOST);if(h!=null){long id=db.ensureChat(n==null?"دستگاه نزدیک":n);db.setPeerIp(id,h);db.setPeerAlias(id,n);toast("اتصال محلی آماده شد");if(activeChat>=0)openChat(activeChat,activeTitle);else home();}}else if(LocalReceiveService.ACTION_INCOMING.equals(a)){if(activeChat>=0)openChat(activeChat,activeTitle);else home();}else if(LocalReceiveService.ACTION_OUTBOX_UPDATED.equals(a)){if(activeChat==i.getLongExtra("chat_id",-1))openChat(activeChat,activeTitle);else if(activeChat<0)home();}else if(LocalReceiveService.ACTION_STATUS.equals(a)){String s=i.getStringExtra("status");if(s!=null)toast(s);}}};
    private void shell(String title,boolean isChat){
        root=new FrameLayout(this);root.addView(new Galaxy(this),new FrameLayout.LayoutParams(-1,-1));
        page=vertical();page.setPadding(dp(16),dp(12),dp(16),dp(10));root.addView(page,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout bar=horizontal();bar.setPadding(dp(2),dp(2),dp(2),dp(10));
        if(!title.equals("ALL SHARE")){TextView back=text("‹",36,white,true);back.setGravity(Gravity.CENTER);bar.addView(back,lp(dp(42),dp(46)));back.setOnClickListener(v->{if(isChat)home();else home();});}
        ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.all_share_icon);icon.setScaleType(ImageView.ScaleType.CENTER_CROP);icon.setBackground(shape(Color.WHITE,Color.rgb(155,111,255),14));icon.setClipToOutline(true);bar.addView(icon,lp(dp(42),dp(42)));
        LinearLayout brand=vertical();brand.setPadding(dp(10),0,0,0);brand.addView(text(title.equals("ALL SHARE")?"ALL SHARE":title,17,white,true));brand.addView(text(title.equals("ALL SHARE")?"PRIVATE • OFFLINE MESSENGER":"END-TO-END LOCAL CHAT",9,muted,true));bar.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        if(!isChat){ImageView profile=new ImageView(this);profile.setImageResource(android.R.drawable.sym_def_app_icon);String p=db.getSetting("profile_photo_path","");if(!p.isEmpty()&&new File(p).exists())profile.setImageURI(Uri.fromFile(new File(p)));profile.setScaleType(ImageView.ScaleType.CENTER_CROP);profile.setBackground(shape(Color.WHITE,Color.rgb(155,111,255),30));profile.setClipToOutline(true);bar.addView(profile,lp(dp(42),dp(42)));profile.setOnClickListener(v->profile());}
        else {TextView menu=text("⋮",28,white,true);menu.setGravity(Gravity.CENTER);bar.addView(menu,lp(dp(40),dp(42)));menu.setOnClickListener(v->chatMenu(activeChat,activeTitle));}
        page.addView(bar,lp(-1,dp(52)));
        body=vertical();ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.addView(body);page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        addFloatingMascot();
    }
    private void addFloatingMascot(){
        Bitmap bitmap=BitmapFactory.decodeResource(getResources(),R.drawable.all_share_mascot);
        if(bitmap==null){android.util.Log.e("ALL_SHARE","Mascot drawable missing");return;}
        ImageView mascot=new ImageView(this);
        mascot.setImageBitmap(bitmap);
        mascot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mascot.setContentDescription("شخصیت شناور");
        mascot.setBackgroundColor(Color.TRANSPARENT);
        mascot.setElevation(dp(10));
        FrameLayout.LayoutParams params=new FrameLayout.LayoutParams(dp(50),dp(75),Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        params.rightMargin=dp(5);
        root.addView(mascot,params);
        mascot.setOnTouchListener(new View.OnTouchListener(){
            private float downX,downY;
            private int originLeft,originTop;
            @Override public boolean onTouch(View view,MotionEvent event){
                if(event.getAction()==MotionEvent.ACTION_DOWN){
                    downX=event.getRawX();downY=event.getRawY();
                    originLeft=view.getLeft();originTop=view.getTop();
                    return true;
                }
                if(event.getAction()==MotionEvent.ACTION_MOVE){
                    FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)view.getLayoutParams();
                    lp.gravity=Gravity.TOP|Gravity.LEFT;
                    lp.leftMargin=Math.max(0,Math.min(root.getWidth()-view.getWidth(),originLeft+(int)(event.getRawX()-downX)));
                    lp.topMargin=Math.max(0,Math.min(root.getHeight()-view.getHeight(),originTop+(int)(event.getRawY()-downY)));
                    view.setLayoutParams(lp);
                    return true;
                }
                return event.getAction()==MotionEvent.ACTION_UP||event.getAction()==MotionEvent.ACTION_CANCEL;
            }
        });
    }
    private TextView button(String value,Runnable r){TextView t=text(value,14,white,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(12),dp(12),dp(12),dp(12));t.setBackground(shape(Color.rgb(75,43,127),Color.rgb(135,91,212),18));t.setElevation(dp(3));t.setOnClickListener(v->r.run());return t;}
    private void heading(String s){TextView t=text(s,17,white,true);LinearLayout.LayoutParams p=lp(-1,-2);p.topMargin=dp(18);p.bottomMargin=dp(10);body.addView(t,p);}
    private void gap(LinearLayout l,int h){View v=new View(this);l.addView(v,lp(1,dp(h)));}
    private void home(){
        activeChat=-1;shell("ALL SHARE",false);
        LinearLayout welcome=vertical();welcome.setPadding(dp(18),dp(18),dp(18),dp(18));welcome.setBackground(shape(Color.argb(185,40,22,78),Color.rgb(111,73,174),24));
        welcome.addView(text("Your galaxy. Your conversations.",19,white,true));gap(welcome,5);welcome.addView(text("پیام، عکس و فایل؛ بدون نیاز به اینترنت",13,muted,false));
        LinearLayout actions=horizontal();LinearLayout.LayoutParams ap=lp(-1,dp(52));ap.topMargin=dp(15);
        TextView nearby=button("⌁  اتصال به گوشی نزدیک",this::discover);TextView add=button("＋  مخاطب جدید",this::addContact);
        actions.addView(nearby,new LinearLayout.LayoutParams(0,-1,1));View spacer=new View(this);actions.addView(spacer,lp(dp(8),1));actions.addView(add,new LinearLayout.LayoutParams(0,-1,1));welcome.addView(actions,ap);body.addView(welcome,lp(-1,-2));
        heading("گفت‌وگوها");List<LocalStore.Chat> chats=db.getChats("");
        if(chats.isEmpty())empty("هنوز گفت‌وگویی نداری","برای شروع، گوشی نزدیک را پیدا کن یا مخاطب جدید بساز.");
        else for(LocalStore.Chat c:chats)chatRow(c);
    }
    private void empty(String a,String b){LinearLayout card=vertical();card.setGravity(Gravity.CENTER);card.setPadding(dp(18),dp(28),dp(18),dp(28));card.setBackground(shape(Color.argb(140,45,27,81),Color.rgb(94,66,145),20));TextView icon=text("✦",30,violet,true);icon.setGravity(Gravity.CENTER);card.addView(icon,lp(-1,dp(44)));TextView h=text(a,16,white,true);h.setGravity(Gravity.CENTER);card.addView(h,lp(-1,dp(32)));TextView sub=text(b,12,muted,false);sub.setGravity(Gravity.CENTER);card.addView(sub,lp(-1,-2));body.addView(card,lp(-1,-2));}
    private void chatRow(LocalStore.Chat c){
        LinearLayout row=horizontal();row.setPadding(dp(12),dp(10),dp(12),dp(10));row.setBackground(shape(Color.argb(175,44,28,79),Color.rgb(86,61,130),20));
        ImageView avatar=new ImageView(this);avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);avatar.setBackground(shape(Color.rgb(91,58,145),0,40));avatar.setClipToOutline(true);String p=db.getSetting("chat_avatar_"+c.id,"");if(!p.isEmpty()&&new File(p).exists())avatar.setImageURI(Uri.fromFile(new File(p)));else avatar.setImageResource(android.R.drawable.sym_def_app_icon);row.addView(avatar,lp(dp(54),dp(54)));
        LinearLayout info=vertical();info.setPadding(dp(12),0,0,0);info.addView(text(c.title,15,white,true));info.addView(text(c.lastMessage==null?"گفت‌وگوی جدید":c.lastMessage,12,muted,false));row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        TextView del=text("⌫",22,Color.rgb(255,145,190),true);del.setGravity(Gravity.CENTER);row.addView(del,lp(dp(40),dp(44)));del.setOnClickListener(v->confirmDeleteChat(c.id));
        LinearLayout.LayoutParams rowParams=lp(-1,dp(76));rowParams.bottomMargin=dp(8);body.addView(row,rowParams);row.setOnClickListener(v->openChat(c.id,c.title));row.setOnLongClickListener(v->{new AlertDialog.Builder(this).setItems(new String[]{"تغییر نام","تغییر عکس مخاطب","حذف چت"},(d,w)->{if(w==0)rename(c);else if(w==1){avatarTarget=c.id;pickImage();}else confirmDeleteChat(c.id);}).show();return true;});
    }
    private long avatarTarget=-1;
    private void addContact(){
        EditText name=edit("","نام مخاطب"),ip=edit("","IP گوشی (اختیاری)");LinearLayout box=vertical();box.setPadding(dp(8),dp(8),dp(8),0);box.addView(name,lp(-1,dp(50)));gap(box,8);box.addView(ip,lp(-1,dp(50)));
        new AlertDialog.Builder(this).setTitle("مخاطب جدید").setView(box).setNegativeButton("لغو",null).setPositiveButton("ساخت چت",(d,w)->{String n=name.getText().toString().trim(),h=ip.getText().toString().trim();if(n.isEmpty()){toast("نام مخاطب را وارد کن");return;}long id=db.ensureChat(n);if(!h.isEmpty())db.setPeerIp(id,h);db.setPeerAlias(id,n);openChat(id,n);}).setNeutralButton("انتخاب Bluetooth",(d,w)->addBluetooth()).show();
    }
    private void rename(LocalStore.Chat c){EditText e=edit(c.title,"نام جدید");new AlertDialog.Builder(this).setTitle("تغییر نام").setView(e).setNegativeButton("لغو",null).setPositiveButton("ذخیره",(d,w)->{String n=e.getText().toString().trim();if(!n.isEmpty())db.renameChat(c.id,n);home();}).show();}
    private void confirmDeleteChat(long id){new AlertDialog.Builder(this).setTitle("حذف گفت‌وگو").setMessage("این چت و تمام پیام‌های آن از این گوشی حذف شود؟").setNegativeButton("لغو",null).setPositiveButton("حذف",(d,w)->{db.deleteChat(id);home();}).show();}
    private void profile(){
        shell("PROFILE",false);LinearLayout card=vertical();card.setPadding(dp(18),dp(18),dp(18),dp(18));card.setGravity(Gravity.CENTER_HORIZONTAL);card.setBackground(shape(Color.argb(175,44,28,79),Color.rgb(94,66,145),22));
        ImageView avatar=new ImageView(this);avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);avatar.setBackground(shape(Color.rgb(90,57,140),0,70));avatar.setClipToOutline(true);String p=db.getSetting("profile_photo_path","");if(!p.isEmpty()&&new File(p).exists())avatar.setImageURI(Uri.fromFile(new File(p)));else avatar.setImageResource(android.R.drawable.sym_def_app_icon);card.addView(avatar,lp(dp(112),dp(112)));
        EditText name=edit(db.getSetting("display_name","ALL SHARE"),"نام نمایشی");LinearLayout.LayoutParams np=lp(-1,dp(52));np.topMargin=dp(18);card.addView(name,np);
        TextView save=button("ذخیره نام",()->{String n=name.getText().toString().trim();if(n.isEmpty()){toast("نام را وارد کن");return;}db.setSetting("display_name",n);toast("پروفایل ذخیره شد");home();});LinearLayout.LayoutParams sp=lp(-1,dp(48));sp.topMargin=dp(10);card.addView(save,sp);
        TextView change=button("تغییر عکس پروفایل",this::pickImage);LinearLayout.LayoutParams cp=lp(-1,dp(48));cp.topMargin=dp(8);card.addView(change,cp);body.addView(card,lp(-1,-2));
    }
    private EditText edit(String v,String hint){EditText e=new EditText(this);e.setText(v);e.setHint(hint);e.setTextColor(white);e.setHintTextColor(muted);e.setSingleLine(true);e.setPadding(dp(14),0,dp(14),0);e.setBackground(shape(Color.rgb(43,27,75),Color.rgb(106,76,153),15));return e;}
    private void openChat(long id,String title){
        activeChat=id;activeTitle=title;shell(title,true);
        TextView state=text(connectionLabel(id),11,muted,false);state.setPadding(dp(10),dp(8),dp(10),dp(8));state.setBackground(shape(Color.argb(140,42,25,73),Color.rgb(86,62,132),12));body.addView(state,lp(-1,-2));
        List<LocalStore.Message> messages=db.getMessages(id);
        for(LocalStore.Message m:messages){
            LinearLayout row=horizontal();row.setGravity(m.outgoing?Gravity.RIGHT:Gravity.LEFT);
            LinearLayout bubble=vertical();bubble.setPadding(dp(13),dp(9),dp(13),dp(9));bubble.setBackground(shape(m.outgoing?Color.rgb(92,58,147):Color.rgb(47,34,75),Color.rgb(121,87,177),18));
            if(m.attachment!=null&&!m.attachment.isEmpty()){
                File attachment=new File(m.attachment);
                if(isImageFile(attachment)){
                    ImageView preview=new ImageView(this);preview.setImageBitmap(decodeImagePreview(attachment));preview.setAdjustViewBounds(true);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    LinearLayout.LayoutParams imageParams=lp(dp(250),dp(190));bubble.addView(preview,imageParams);
                    TextView file=text("▧  "+attachment.getName(),12,white,true);bubble.addView(file);
                }else{
                    TextView file=text("▧  "+attachment.getName(),14,white,true);bubble.addView(file);
                }
                bubble.addView(text(m.outgoing?"ارسال‌شده":"دریافت‌شده",10,muted,false));
                bubble.setOnClickListener(v->openAttachment(m.attachment));
            }
            else bubble.addView(text(m.body==null?"":m.body,14,white,false));
            bubble.setOnLongClickListener(v->{String[] opts=m.attachment!=null&&!m.attachment.isEmpty()?new String[]{"باز کردن فایل","ذخیره در دانلودها","حذف پیام"}:new String[]{"حذف پیام"};new AlertDialog.Builder(this).setItems(opts,(d,w)->{if(m.attachment!=null&&!m.attachment.isEmpty()){if(w==0)openAttachment(m.attachment);else if(w==1)saveDownload(new File(m.attachment));else deleteMessage(m.id,id,title);}else deleteMessage(m.id,id,title);}).show();return true;});
            row.addView(bubble);LinearLayout.LayoutParams rp=lp(-1,-2);rp.topMargin=dp(7);body.addView(row,rp);
        }
        LinearLayout composer=horizontal();composer.setPadding(dp(8),dp(5),dp(8),dp(5));composer.setBackground(shape(Color.rgb(43,27,75),Color.rgb(121,87,177),24));
        TextView attach=text("＋",26,violet,true);attach.setGravity(Gravity.CENTER);composer.addView(attach,lp(dp(42),dp(46)));attach.setOnClickListener(v->pickFile());
        EditText input=edit("","پیام بنویسید…");input.setSingleLine(false);input.setMaxLines(4);composer.addView(input,new LinearLayout.LayoutParams(0,dp(48),1));
        TextView send=text("➤",23,white,true);send.setGravity(Gravity.CENTER);composer.addView(send,lp(dp(44),dp(46)));send.setOnClickListener(v->{String msg=input.getText().toString().trim();if(!msg.isEmpty()){input.setText("");sendMessage(id,title,msg);}});
        LinearLayout.LayoutParams cl=lp(-1,dp(58));cl.topMargin=dp(8);page.addView(composer,cl);
    }
    private void deleteMessage(long messageId,long chatId,String title){new AlertDialog.Builder(this).setMessage("این پیام از چت این گوشی حذف شود؟").setNegativeButton("لغو",null).setPositiveButton("حذف",(d,w)->{db.deleteMessage(messageId);openChat(chatId,title);}).show();}
    private String connectionLabel(long id){if(!db.getPeerIp(id).isEmpty())return "● Wi‑Fi / Wi‑Fi Direct";if(!db.getPeerBluetooth(id).isEmpty())return "● Bluetooth جفت‌شده";return "○ روش اتصال را از منوی بالا انتخاب کن";}
    private void chatMenu(long id,String title){new AlertDialog.Builder(this).setItems(new String[]{"جست‌وجوی گوشی نزدیک (Wi‑Fi Direct)","تنظیم IP از طریق Wi‑Fi","اتصال Bluetooth","ارسال فایل","تغییر نام چت","حذف کامل چت"},(d,w)->{if(w==0)discover();else if(w==1)configureWifi(id,title);else if(w==2)configureBluetooth(id,title);else if(w==3)pickFile();else if(w==4){LocalStore.Chat c=new LocalStore.Chat();c.id=id;c.title=title;rename(c);}else confirmDeleteChat(id);}).show();}
    private void discover(){Intent i=new Intent(this,LocalReceiveService.class);i.setAction(LocalReceiveService.ACTION_DISCOVER);try{if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);toast("در حال جست‌وجوی دستگاه‌های نزدیک…");}catch(Exception e){toast("شروع جست‌وجو ناموفق بود");}}
    private void showPeers(ArrayList<String> names,ArrayList<String> addresses){if(names==null||addresses==null||names.isEmpty()){toast("دستگاه سازگار پیدا نشد؛ هر دو گوشی باید برنامه را داشته باشند");return;}String[] a=names.toArray(new String[0]);new AlertDialog.Builder(this).setTitle("دستگاه‌های نزدیک").setItems(a,(d,w)->{Intent i=new Intent(this,LocalReceiveService.class);i.setAction(LocalReceiveService.ACTION_CONNECT);i.putExtra(LocalReceiveService.EXTRA_ADDRESS,addresses.get(w));if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);}).show();}
    private void configureWifi(long id,String title){EditText e=edit(db.getPeerIp(id),"IP گوشی مقصد");new AlertDialog.Builder(this).setTitle("اتصال Wi‑Fi").setMessage("هر دو گوشی باید به یک Wi‑Fi یا نقطه اتصال متصل باشند؛ اینترنت لازم نیست. برای اتصال خودکار، از جست‌وجوی گوشی نزدیک استفاده کن.").setView(e).setNegativeButton("لغو",null).setPositiveButton("ذخیره",(d,w)->{String ip=e.getText().toString().trim();if(ip.isEmpty()){toast("IP را وارد کن");return;}db.setPeerIp(id,ip);openChat(id,title);}).show();}
    private void addBluetooth(){if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQ_BT);return;}try{BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();if(a==null){toast("بلوتوث پشتیبانی نمی‌شود");return;}if(!a.isEnabled()){startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),REQ_BT);return;}ArrayList<BluetoothDevice> list=new ArrayList<>(a.getBondedDevices());if(list.isEmpty()){toast("ابتدا گوشی‌ها را در تنظیمات بلوتوث جفت کن");return;}String[] labels=new String[list.size()];for(int i=0;i<list.size();i++)labels[i]=list.get(i).getName()==null?"Bluetooth device":list.get(i).getName();new AlertDialog.Builder(this).setTitle("دستگاه جفت‌شده").setItems(labels,(d,w)->{BluetoothDevice x=list.get(w);String n=labels[w];long id=db.ensureChat(n);db.setPeerBluetooth(id,x.getAddress());db.setPeerIp(id,"");openChat(id,n);}).show();}catch(Exception e){toast("دسترسی Bluetooth ناموفق بود");}}
    private void configureBluetooth(long id,String title){if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQ_BT);return;}try{BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();if(a==null||!a.isEnabled()){toast("بلوتوث را روشن کن");return;}ArrayList<BluetoothDevice> list=new ArrayList<>(a.getBondedDevices());String[] labels=new String[list.size()];for(int i=0;i<list.size();i++)labels[i]=list.get(i).getName()==null?"Bluetooth device":list.get(i).getName();new AlertDialog.Builder(this).setTitle("اتصال Bluetooth").setItems(labels,(d,w)->{db.setPeerBluetooth(id,list.get(w).getAddress());db.setPeerIp(id,"");openChat(id,title);}).show();}catch(Exception e){toast("خطای Bluetooth");}}
    private void sendMessage(long id,String title,String message){String ip=db.getPeerIp(id),mac=db.getPeerBluetooth(id);if(!ip.isEmpty()){db.addMessage(id,message,true,null);db.enqueueOutgoing(id,ip,db.getPeerAlias(id).isEmpty()?title:db.getPeerAlias(id),db.getSetting("display_name","ALL SHARE"),message,null,null);OutboxWorker.schedule(this);openChat(id,title);}else if(!mac.isEmpty()){db.addMessage(id,message,true,null);try{bluetooth.sendMessage(BluetoothAdapter.getDefaultAdapter().getRemoteDevice(mac),db.getSetting("display_name","ALL SHARE"),message);openChat(id,title);}catch(Exception e){toast("ارسال Bluetooth ناموفق بود");}}else new AlertDialog.Builder(this).setItems(new String[]{"جست‌وجوی گوشی نزدیک","تنظیم Wi‑Fi","اتصال Bluetooth"},(d,w)->{if(w==0)discover();else if(w==1)configureWifi(id,title);else configureBluetooth(id,title);}).show();}
    private void pickFile(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK_FILE);}
    private void pickImage(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK_PROFILE);}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==REQ_BT&&result==RESULT_OK){startBluetooth();return;}if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();if(req==PICK_PROFILE){try{File target=new File(getFilesDir(),avatarTarget>=0?"chat_avatar_"+avatarTarget+".jpg":"profile_avatar.jpg");copy(uri,target);if(avatarTarget>=0){db.setSetting("chat_avatar_"+avatarTarget,target.getAbsolutePath());avatarTarget=-1;home();}else{db.setSetting("profile_photo_path",target.getAbsolutePath());profile();}}catch(Exception e){toast("ذخیره عکس ناموفق بود");}}else if(req==PICK_FILE&&activeChat>=0){try{String name="file";Cursor c=getContentResolver().query(uri,null,null,null,null);if(c!=null){if(c.moveToFirst()){int col=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(col>=0)name=c.getString(col);}c.close();}File dir=new File(getFilesDir(),"outgoing");dir.mkdirs();File file=new File(dir,System.currentTimeMillis()+"_"+name.replaceAll("[\\\\/:*?\"<>|]","_"));copy(uri,file);sendFile(activeChat,activeTitle,file,name);}catch(Exception e){toast("خواندن فایل ناموفق بود");}}}
    private void copy(Uri uri,File f)throws Exception{try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(f)){if(in==null)throw new IOException();byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}}
    private void sendFile(long id,String title,File f,String name){String ip=db.getPeerIp(id),mac=db.getPeerBluetooth(id);if(!ip.isEmpty()){db.addMessage(id,"فایل: "+name,true,f.getAbsolutePath());db.enqueueOutgoing(id,ip,title,db.getSetting("display_name","ALL SHARE"),null,f.getAbsolutePath(),name);OutboxWorker.schedule(this);openChat(id,title);}else if(!mac.isEmpty()){try{bluetooth.sendFile(BluetoothAdapter.getDefaultAdapter().getRemoteDevice(mac),db.getSetting("display_name","ALL SHARE"),f,name);db.addMessage(id,"فایل: "+name,true,f.getAbsolutePath());openChat(id,title);}catch(Exception e){toast("ارسال فایل با Bluetooth ناموفق بود");}}else new AlertDialog.Builder(this).setItems(new String[]{"جست‌وجوی گوشی نزدیک","تنظیم Wi‑Fi","اتصال Bluetooth"},(d,w)->{if(w==0)discover();else if(w==1)configureWifi(id,title);else configureBluetooth(id,title);}).show();}
    private boolean isImageFile(File f){String mime=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(android.webkit.MimeTypeMap.getFileExtensionFromUrl(f.getName()).toLowerCase(Locale.ROOT));return mime!=null&&mime.startsWith("image/");}
    private Bitmap decodeImagePreview(File f){BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getAbsolutePath(),bounds);int sample=1;while(bounds.outWidth/sample>700||bounds.outHeight/sample>700)sample*=2;BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=sample;opts.inPreferredConfig=Bitmap.Config.ARGB_8888;return BitmapFactory.decodeFile(f.getAbsolutePath(),opts);}
    private void openAttachment(String path){try{File f=new File(path);if(!f.exists()){toast("فایل پیدا نشد");return;}Uri uri=FileProvider.getUriForFile(this,getPackageName()+".fileprovider",f);String ext=android.webkit.MimeTypeMap.getFileExtensionFromUrl(f.getName());String mime=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext==null?"":ext.toLowerCase(Locale.ROOT));Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(uri,mime==null?"*/*":mime);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(i,"باز کردن فایل"));}catch(Exception e){toast("برنامه‌ای برای باز کردن این نوع فایل پیدا نشد");}}
    private void saveDownload(File source){if(source==null||!source.exists()){toast("فایل پیدا نشد");return;}Uri uri=null;try{ContentValues v=new ContentValues();v.put(MediaStore.MediaColumns.DISPLAY_NAME,source.getName());v.put(MediaStore.MediaColumns.MIME_TYPE,"application/octet-stream");if(Build.VERSION.SDK_INT>=29)v.put(MediaStore.MediaColumns.RELATIVE_PATH,android.os.Environment.DIRECTORY_DOWNLOADS+"/ALL SHARE");uri=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);if(uri==null)throw new IOException();try(InputStream in=new FileInputStream(source);OutputStream out=getContentResolver().openOutputStream(uri)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}toast("در پوشه Downloads ذخیره شد");}catch(Exception e){if(uri!=null)getContentResolver().delete(uri,null,null);toast("ذخیره فایل ناموفق بود");}}
    @Override public void onMessage(String peer,String message){runOnUiThread(()->{long id=db.ensureChat(peer);db.setPeerAlias(id,peer);db.addMessage(id,message,false,null);if(activeChat==id)openChat(id,peer);else home();});}
    @Override public void onFile(String peer,File file){runOnUiThread(()->{boolean saved=ReceivedFileStore.saveToDownloads(this,file);long id=db.ensureChat(peer);db.setPeerAlias(id,peer);db.addMessage(id,"فایل دریافت شد",false,file.getAbsolutePath());toast(saved?"فایل دریافت و در Downloads/ALL SHARE ذخیره شد":"فایل دریافت شد؛ ذخیره در Downloads ناموفق بود");if(activeChat==id)openChat(id,peer);else home();});}
    @Override public void onState(String state){runOnUiThread(()->toast(state));}
    @Override public void onRequestPermissionsResult(int req,String[] p,int[] g){super.onRequestPermissionsResult(req,p,g);boolean ok=g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED;if(req==REQ_WIFI){if(ok)startReceiver();else toast("مجوز دستگاه‌های نزدیک لازم است");}else if(req==REQ_BT){if(ok)startBluetooth();else toast("مجوز Bluetooth لازم است");}}
    private long lastBackPress=0;
    @Override public void onBackPressed(){long now=System.currentTimeMillis();if(activeChat>=0){home();return;}if(now-lastBackPress<2000){finish();return;}lastBackPress=now;toast("برای خروج، دوباره دکمه بازگشت را بزنید");}
    @Override protected void onDestroy(){if(bluetooth!=null)bluetooth.stop();if(db!=null)db.close();super.onDestroy();}
    private class Galaxy extends View{
        private final Paint p=new Paint(3);private final Random random=new Random(17);
        Galaxy(android.content.Context c){super(c);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight();p.setShader(new LinearGradient(0,0,w,h,new int[]{Color.rgb(13,7,34),Color.rgb(43,17,82),Color.rgb(18,10,49)},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);p.setShader(null);
            p.setShader(new RadialGradient(w*.78f,h*.2f,w*.62f,new int[]{Color.argb(115,137,54,205),Color.argb(0,74,27,120)},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);p.setShader(null);
            random.setSeed(17);for(int i=0;i<105;i++){float x=random.nextFloat()*w,y=random.nextFloat()*h;float r=1+random.nextFloat()*dp(1.4f);p.setColor(i%5==0?Color.rgb(206,163,255):Color.argb(180,235,225,255));c.drawCircle(x,y,r,p);}
            p.setColor(Color.argb(28,205,161,255));p.setStrokeWidth(dp(1));c.drawArc(w*.48f,-h*.08f,w*1.22f,h*.45f,20,250,false,p);
        }
    }
}
