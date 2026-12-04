package com.nekros.privateapp;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.ImageView;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.provider.MediaStore;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class MainActivity extends Activity implements LanTransport.Listener, BluetoothTransport.Listener {
    private final int bg=Color.rgb(8,8,12),panel=Color.rgb(24,20,28),red=Color.rgb(0,168,132),muted=Color.rgb(174,165,180);
    private LocalStore db; private LanTransport lan; private BluetoothTransport bt; private LinearLayout root,body; private long chatId=-1; private String chatTitle="";
    private static final int PICK_FILE=41, REQUEST_BT_CONNECT=42, REQUEST_BT_ENABLE=43, REQUEST_BT_RECEIVE=44, REQUEST_BT_ENABLE_SEND=45, PICK_LOGO=46, PICK_AVATAR=47, PICK_PROFILE=48; private long lastBackPress=0; private boolean inSettings=false; private String pendingPin=""; private MediaRecorder recorder; private File voiceFile; private android.media.MediaPlayer voicePlayer; private long pendingAvatarChatId=-1; private NearbyDiscovery nearby;
    @Override public void onCreate(Bundle b){super.onCreate(b);db=new LocalStore(this);getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);File receivedDir=new File(getFilesDir(),"received");lan=null;bt=new BluetoothTransport(receivedDir,this);nearby=null;ensureP2pPermissions();ensureNotificationPermission();OutboxWorker.schedule(this);if(db.getSetting("pin_hash","").isEmpty())home();else pinGate();}
    private static final int REQUEST_P2P_PERMISSIONS=49;
    private void ensureP2pPermissions(){
        String permission=Build.VERSION.SDK_INT>=33?"android.permission.NEARBY_WIFI_DEVICES":Manifest.permission.ACCESS_FINE_LOCATION;
        if(checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED){startReceiveService();return;}
        requestPermissions(new String[]{permission},REQUEST_P2P_PERMISSIONS);
    }
    private void ensureNotificationPermission(){
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},50);
    }
    private void startReceiveService(){
        Intent service=new Intent(this,LocalReceiveService.class);
        if(Build.VERSION.SDK_INT>=26)startForegroundService(service);else startService(service);
    }
    @Override protected void onResume(){super.onResume();IntentFilter f=new IntentFilter();f.addAction(LocalReceiveService.ACTION_PEERS);f.addAction(LocalReceiveService.ACTION_PEER_FOUND);f.addAction(LocalReceiveService.ACTION_STATUS);f.addAction(LocalReceiveService.ACTION_INCOMING);f.addAction(LocalReceiveService.ACTION_OUTBOX_UPDATED);try{if(Build.VERSION.SDK_INT>=33)registerReceiver(p2pEvents,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(p2pEvents,f);p2pEventsRegistered=true;}catch(Exception ignored){}}
    private boolean p2pEventsRegistered=false;
    private final BroadcastReceiver p2pEvents=new BroadcastReceiver(){@Override public void onReceive(Context context,Intent intent){
        String a=intent.getAction();
        if(LocalReceiveService.ACTION_PEERS.equals(a))showP2pPeers(intent.getStringArrayListExtra("names"),intent.getStringArrayListExtra("addresses"));
        else if(LocalReceiveService.ACTION_PEER_FOUND.equals(a))onP2pPeerFound(intent.getStringExtra(LocalReceiveService.EXTRA_NAME),intent.getStringExtra(LocalReceiveService.EXTRA_HOST));
        else if(LocalReceiveService.ACTION_STATUS.equals(a)){String s=intent.getStringExtra("status");if(s!=null)Toast.makeText(MainActivity.this,s,Toast.LENGTH_SHORT).show();}
        else if(LocalReceiveService.ACTION_INCOMING.equals(a)){if(chatId>=0)open(chatId,chatTitle);else if(!inSettings)home();}
        else if(LocalReceiveService.ACTION_OUTBOX_UPDATED.equals(a)){long updated=intent.getLongExtra("chat_id",-1);if(chatId==updated)open(chatId,chatTitle);else if(chatId<0&&!inSettings)home();}
    }};
    @Override protected void onPause(){if(p2pEventsRegistered){try{unregisterReceiver(p2pEvents);}catch(Exception ignored){}p2pEventsRegistered=false;}super.onPause();}
    private void onP2pPeerFound(String name,String host){
        if(host==null||host.trim().isEmpty())return;
        String alias=name==null||name.trim().isEmpty()?"گوشی نزدیک":name.trim();
        long id=db.ensureChat(alias);db.setPeerIp(id,host);
        // Refresh queued sends with the newest Wi-Fi Direct peer address.
        OutboxWorker.schedule(this);
        Toast.makeText(this,"اتصال مستقیم آماده است: "+alias,Toast.LENGTH_LONG).show();
        if(nearbyDialog!=null&&nearbyDialog.isShowing()){nearbyDialog.dismiss();nearbyDialog=null;}
        if(chatId<0)open(id,alias);
    }
    @Override public void onDestroy(){if(recorder!=null){try{recorder.stop();recorder.release();}catch(Exception ignored){}recorder=null;}if(lan!=null)lan.stop();if(bt!=null)bt.stop();if(voicePlayer!=null){try{voicePlayer.release();}catch(Exception ignored){}voicePlayer=null;}if(nearby!=null)nearby.stop();super.onDestroy();}
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable shape(int c,int s){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(14));d.setStroke(dp(1),s);return d;}
    private TextView text(String s,int z,int c,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(z);t.setTextColor(c);t.setTypeface(Typeface.create("sans-serif",bold?1:0));return t;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    private void frame(String sub){
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(12),dp(10),dp(12),dp(8));root.setBackgroundColor(Color.rgb(11,18,25));
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo=new ImageView(this);String logoPath=db.getSetting("app_logo_path","");
        applyAppLogo(logo);
        logo.setScaleType(ImageView.ScaleType.CENTER_CROP);logo.setBackground(shape(Color.rgb(34,46,56),Color.rgb(34,46,56)));top.addView(logo,lp(dp(42),dp(42)));
        LinearLayout brand=new LinearLayout(this);brand.setOrientation(1);brand.setPadding(dp(10),0,0,0);
        brand.addView(text(db.getSetting("app_title","NEKROS PRIVATE"),18,Color.WHITE,true));
        brand.addView(text(sub,11,Color.rgb(0,200,160),false));top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(top,lp(-1,dp(52)));
        View divider=new View(this);divider.setBackgroundColor(Color.rgb(38,52,61));LinearLayout.LayoutParams dl=lp(-1,dp(1));dl.topMargin=dp(8);dl.bottomMargin=dp(8);root.addView(divider,dl);
        body=new LinearLayout(this);body.setOrientation(1);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
    }
    private void button(LinearLayout p,String s,Runnable r){TextView b=text(s,14,Color.WHITE,true);b.setGravity(17);b.setPadding(dp(12),dp(13),dp(12),dp(13));b.setBackground(shape(Color.rgb(32,44,52),Color.rgb(32,44,52)));LinearLayout.LayoutParams q=lp(-1,-2);q.bottomMargin=dp(8);p.addView(b,q);b.setOnClickListener(v->r.run());}
    private EditText field(String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(Color.WHITE);e.setHintTextColor(muted);e.setHint(hint);e.setPadding(dp(12),0,dp(12),0);e.setBackground(shape(panel,Color.rgb(80,45,60)));return e;}
    private void home(){
        chatId=-1;inSettings=false;
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(0,0,0,0);root.setBackgroundColor(Color.rgb(29,30,34));
        LinearLayout appbar=new LinearLayout(this);appbar.setGravity(Gravity.CENTER_VERTICAL);appbar.setPadding(dp(16),dp(8),dp(12),dp(8));
        ImageView brandLogo=new ImageView(this);String brandPath=db.getSetting("app_logo_path","");applyAppLogo(brandLogo);brandLogo.setScaleType(ImageView.ScaleType.CENTER_CROP);appbar.addView(brandLogo,lp(dp(44),dp(44)));brandLogo.setOnClickListener(v->settings());
        TextView title=text(db.getSetting("app_title","NEKROS PRIVATE"),20,Color.WHITE,true);appbar.addView(title,new LinearLayout.LayoutParams(0,dp(48),1));title.setOnClickListener(v->settings());
        ImageView profileAvatar=new ImageView(this);profileAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);profileAvatar.setBackground(circleAvatar());profileAvatar.setClipToOutline(true);String ownPhotoPath=db.getSetting("profile_photo_path","");if(!ownPhotoPath.isEmpty()&&new File(ownPhotoPath).exists()){Bitmap own=BitmapFactory.decodeFile(ownPhotoPath);if(own!=null)profileAvatar.setImageBitmap(own);else profileAvatar.setImageResource(android.R.drawable.sym_def_app_icon);}else profileAvatar.setImageResource(android.R.drawable.sym_def_app_icon);appbar.addView(profileAvatar,lp(dp(36),dp(36)));profileAvatar.setOnClickListener(v->settings());
        TextView connect=text("⇄",30,Color.rgb(0,160,245),true);connect.setGravity(Gravity.CENTER);appbar.addView(connect,lp(dp(48),dp(48)));connect.setOnClickListener(v->connectNearby());
        TextView menu=text("⋮",30,Color.WHITE,true);menu.setGravity(Gravity.CENTER);appbar.addView(menu,lp(dp(40),dp(48)));menu.setOnClickListener(v->showMainMenu());
        root.addView(appbar);
        LinearLayout tabs=new LinearLayout(this);tabs.setGravity(Gravity.CENTER);tabs.setPadding(dp(6),0,dp(6),0);
        String[] tabNames={"مخاطبین","گفت‌وگوها","پروفایل"};String[] tabIcons={"☷","●","●"};
        for(int i=0;i<3;i++){final int tab=i;LinearLayout cell=new LinearLayout(this);cell.setGravity(Gravity.CENTER);cell.setOrientation(1);TextView icon=text(tabIcons[i],27,i==2?Color.rgb(0,160,245):Color.LTGRAY,true);icon.setGravity(Gravity.CENTER);cell.addView(icon,lp(-1,dp(42)));View underline=new View(this);underline.setBackgroundColor(i==2?Color.rgb(0,160,245):Color.TRANSPARENT);cell.addView(underline,lp(-1,dp(3)));tabs.addView(cell,new LinearLayout.LayoutParams(0,dp(50),1));cell.setOnClickListener(v->{if(tab==2)settings();else if(tab==0)showContacts();else home();});}
        root.addView(tabs);
        View line=new View(this);line.setBackgroundColor(Color.rgb(55,56,61));root.addView(line,lp(-1,dp(1)));
        body=new LinearLayout(this);body.setOrientation(1);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        HorizontalScrollView storiesScroll=new HorizontalScrollView(this);storiesScroll.setHorizontalScrollBarEnabled(false);LinearLayout stories=new LinearLayout(this);stories.setPadding(dp(8),dp(12),dp(8),dp(12));
        TextView addStory=text("＋\nاستوری",13,Color.WHITE,true);addStory.setGravity(Gravity.CENTER);addStory.setBackground(shape(Color.rgb(48,49,54),Color.rgb(65,66,72)));stories.addView(addStory,lp(dp(76),dp(92)));addStory.setOnClickListener(v->connectNearby());
        for(LocalStore.Chat c:db.getChats("")){ImageView avatar=avatarView(c.id,c.title,68);LinearLayout item=new LinearLayout(this);item.setOrientation(1);item.setGravity(Gravity.CENTER);item.addView(avatar,lp(dp(68),dp(68)));TextView name=text(c.title,12,Color.WHITE,false);name.setGravity(Gravity.CENTER);name.setMaxWidth(dp(82));name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);item.addView(name,lp(dp(82),dp(22)));stories.addView(item);item.setOnClickListener(v->open(c.id,c.title));}
        storiesScroll.addView(stories);body.addView(storiesScroll,lp(-1,dp(116)));
        View split=new View(this);split.setBackgroundColor(Color.rgb(55,56,61));body.addView(split,lp(-1,dp(1)));
        EditText search=field("جست‌وجو در گفت‌وگوها");search.setSingleLine(true);search.setBackground(shape(Color.rgb(38,39,44),Color.rgb(38,39,44)));LinearLayout.LayoutParams sp=lp(-1,dp(46));sp.setMargins(dp(14),dp(10),dp(14),dp(8));body.addView(search,sp);
        ScrollView scroll=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(1);scroll.addView(list);body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        Runnable refresh=()->{list.removeAllViews();for(LocalStore.Chat c:db.getChats(search.getText().toString())){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(14),dp(9),dp(14),dp(9));
            ImageView avatar=avatarView(c.id,c.title,58);row.addView(avatar,lp(dp(58),dp(58)));
            LinearLayout details=new LinearLayout(this);details.setOrientation(1);details.setGravity(Gravity.CENTER_VERTICAL);details.setPadding(dp(12),0,0,0);details.addView(text(c.title,17,Color.WHITE,true));TextView last=text(c.lastMessage==null?"گفت‌وگوی جدید":c.lastMessage,13,Color.LTGRAY,false);last.setMaxLines(1);last.setEllipsize(android.text.TextUtils.TruncateAt.END);details.addView(last);row.addView(details,new LinearLayout.LayoutParams(0,dp(64),1));
            list.addView(row,lp(-1,dp(78)));View divider=new View(this);divider.setBackgroundColor(Color.rgb(55,56,61));list.addView(divider,lp(-1,dp(1)));
            row.setOnClickListener(v->open(c.id,c.title));row.setOnLongClickListener(v->{new AlertDialog.Builder(this).setTitle(c.title).setItems(new String[]{"تغییر عکس مخاطب","حذف مخاطب و تمام پیام‌ها"},(d,w)->{if(w==0)chooseChatAvatar(c.id);else confirmDeleteChat(c.id,c.title);}).show();return true;});
        }};
        refresh.run();search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){refresh.run();}public void afterTextChanged(android.text.Editable e){}});
        LinearLayout bottom=new LinearLayout(this);bottom.setGravity(Gravity.CENTER_VERTICAL);bottom.setPadding(dp(14),dp(4),dp(14),dp(4));bottom.setBackgroundColor(Color.rgb(29,30,34));
        TextView find=text("⌕",34,Color.rgb(0,160,245),true);bottom.addView(find,new LinearLayout.LayoutParams(0,dp(48),1));find.setOnClickListener(v->{search.requestFocus();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(search,InputMethodManager.SHOW_IMPLICIT);});
        TextView plus=text("＋",38,Color.rgb(0,160,245),true);plus.setGravity(Gravity.CENTER);bottom.addView(plus,lp(dp(54),dp(48)));plus.setOnClickListener(v->newChat(false));
        body.addView(bottom);
        setContentView(root);
    }
    private GradientDrawable circleAvatar(){GradientDrawable d=new GradientDrawable();d.setShape(GradientDrawable.OVAL);d.setColor(Color.rgb(60,82,95));d.setStroke(dp(2),Color.rgb(0,160,245));return d;}
    private ImageView avatarView(long id,String name,int size){
        ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setBackground(circleAvatar());image.setClipToOutline(true);
        String path=db.getSetting("chat_avatar_"+id,"");if(!path.isEmpty()&&new File(path).exists()){image.setImageBitmap(BitmapFactory.decodeFile(path));}
        else image.setImageResource(android.R.drawable.sym_def_app_icon);
        return image;
    }
    private String initial(String s){return s==null||s.trim().isEmpty()?"?":s.trim().substring(0,1);}
    private void showMainMenu(){String[] items={"اتصال نزدیک با Zapya","گفت‌وگوی جدید","ساخت گروه محلی","تنظیمات و امنیت","فعال‌سازی دریافت Bluetooth"};new AlertDialog.Builder(this).setItems(items,(d,w)->{if(w==0)connectNearby();else if(w==1)newChat(false);else if(w==2)newChat(true);else if(w==3)settings();else enableBluetoothReceive();}).show();}
    private void showContacts(){new AlertDialog.Builder(this).setTitle("مخاطبین").setMessage("مخاطبین محلی از دستگاه‌های شناسایی‌شده ساخته می‌شوند. برای یافتن گوشی نزدیک، دکمهٔ اتصال را بزن.").setPositiveButton("اتصال نزدیک",(d,w)->connectNearby()).setNegativeButton("بستن",null).show();}
    private void chooseChatAvatar(long id){pendingAvatarChatId=id;Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT);pick.setType("image/*");pick.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(pick,PICK_AVATAR);}
    private void connectNearby(){
        nearbyPeers.clear();
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(1);
        TextView status=text("در حال جست‌وجوی گوشی‌های نزدیک با Wi-Fi Direct…",14,Color.WHITE,false);status.setPadding(dp(12),dp(12),dp(12),dp(12));panel.addView(status);
        nearbyList=new LinearLayout(this);nearbyList.setOrientation(1);panel.addView(nearbyList);
        nearbyDialog=new AlertDialog.Builder(this).setTitle("اتصال مستقیم • NEKROS").setView(panel).setNegativeButton("بستن",null).create();nearbyDialog.setOnDismissListener(d->{nearbyList=null;});
        nearbyDialog.show();
        Intent i=new Intent(this,LocalReceiveService.class);i.setAction(LocalReceiveService.ACTION_DISCOVER);if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);
    }
    private final java.util.ArrayList<String> nearbyPeers=new java.util.ArrayList<>();
    private LinearLayout nearbyList; private AlertDialog nearbyDialog;
    private void showP2pPeers(java.util.ArrayList<String> names,java.util.ArrayList<String> addresses){
        if(nearbyList==null||names==null||addresses==null)return;
        nearbyList.removeAllViews();
        if(names.isEmpty()){TextView empty=text("فعلاً گوشی‌ای پیدا نشد. Wi-Fi Direct و Wi-Fi هر دو گوشی را روشن نگه دار.",13,Color.LTGRAY,false);empty.setPadding(dp(12),dp(12),dp(12),dp(12));nearbyList.addView(empty);return;}
        for(int n=0;n<Math.min(names.size(),addresses.size());n++){
            final String address=addresses.get(n);String name=names.get(n);
            TextView item=text("●  "+name+"\n     برای اتصال لمس کن",16,Color.WHITE,true);
            item.setPadding(dp(14),dp(12),dp(14),dp(12));item.setBackground(shape(Color.rgb(38,39,44),Color.rgb(0,150,220)));
            LinearLayout.LayoutParams p=lp(-1,-2);p.bottomMargin=dp(7);nearbyList.addView(item,p);
            item.setOnClickListener(v->{item.setText("در حال اتصال به "+name+"…");Intent i=new Intent(this,LocalReceiveService.class);i.setAction(LocalReceiveService.ACTION_CONNECT);i.putExtra(LocalReceiveService.EXTRA_ADDRESS,address);if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);});
        }
    }
    private void newChat(boolean group){
        EditText e=field(group?"نام گروه":"نام مخاطب (مثلاً فرشته یا مصطفی)");
        new AlertDialog.Builder(this).setTitle(group?"گروه جدید":"گفت‌وگوی جدید").setMessage("نامی که اینجا می‌نویسی فقط در گوشی خودت نمایش داده می‌شود. برای مخاطب، نام تو از تنظیمات نام نمایشی ارسال می‌شود.").setView(e).setNegativeButton("لغو",null).setPositiveButton("ساخت",(d,w)->{
            String n=e.getText().toString().trim();if(n.isEmpty())n=group?"گروه جدید":"مخاطب";
            long id=db.createChat(n,group);open(id,n);
        }).show();
    }
    private void open(long id,String title){
        try{
        chatId=id;chatTitle=title;
        String notificationPeer=db.getPeerAlias(id);if(notificationPeer==null||notificationPeer.isEmpty())notificationPeer=title;((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(notificationPeer.hashCode() ^ 0x4e4b0000);
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(0,0,0,0);root.setBackgroundColor(Color.rgb(29,30,34));
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(8),dp(5),dp(12),dp(5));header.setBackgroundColor(Color.rgb(35,36,41));
        TextView back=text("‹",34,Color.WHITE,true);back.setGravity(Gravity.CENTER);header.addView(back,lp(dp(42),dp(52)));back.setOnClickListener(v->home());
        header.addView(avatarView(id,title,44),lp(dp(44),dp(44)));
        LinearLayout identity=new LinearLayout(this);identity.setOrientation(1);identity.setPadding(dp(10),0,0,0);identity.addView(text(title,17,Color.WHITE,true));identity.addView(text("اتصال محلی",11,Color.LTGRAY,false));header.addView(identity,new LinearLayout.LayoutParams(0,-2,1));
        TextView more=text("⋮",28,Color.WHITE,true);more.setGravity(Gravity.CENTER);header.addView(more,lp(dp(38),dp(48)));more.setOnClickListener(v->new AlertDialog.Builder(this).setItems(new String[]{"تغییر نام مخاطب","تغییر عکس مخاطب","اتصال نزدیک / تغییر دستگاه","حذف مخاطب و تمام پیام‌ها"},(d,w)->{if(w==0)renameChat(id,title);else if(w==1)chooseChatAvatar(id);else if(w==2)connectNearby();else confirmDeleteChat(id,title);}).show());
        root.addView(header);
        body=new LinearLayout(this);body.setOrientation(1);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        ScrollView sv=new ScrollView(this);sv.setFillViewport(true);LinearLayout msgs=new LinearLayout(this);msgs.setOrientation(1);msgs.setPadding(dp(10),dp(12),dp(10),dp(12));sv.addView(msgs);body.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
        for(LocalStore.Message m:db.getMessages(id)){
            TextView bubble=text((m.body==null||m.body.isEmpty()?"پیوست":m.body)+(m.attachment==null?"":"\n📎 "+new File(m.attachment).getName()),15,Color.WHITE,false);
            bubble.setMaxWidth(dp(280));bubble.setPadding(dp(14),dp(10),dp(14),dp(10));bubble.setBackground(shape(m.outgoing?Color.rgb(0,104,82):Color.rgb(49,50,56),m.outgoing?Color.rgb(0,145,112):Color.rgb(65,66,72)));
            if(m.attachment!=null){String attachmentPath=m.attachment;if(isAudioFile(attachmentPath)){bubble.setText("▶  پخش پیام صوتی  •  "+new File(attachmentPath).getName());bubble.setOnClickListener(v->playVoice(attachmentPath,bubble));}else bubble.setOnClickListener(v->openAttachment(attachmentPath));}
            if(m.outgoing&&db.isMessagePending(id,m.body,m.attachment)){bubble.setText(bubble.getText()+"\n◷ در انتظار ارسال");}
            bubble.setOnLongClickListener(v->{
                if(m.attachment!=null){
                    String[] actions={"باز کردن فایل","ذخیره در گالری / دانلودها","حذف پیام"};
                    new AlertDialog.Builder(this).setTitle("فایل پیوست").setItems(actions,(d,w)->{if(w==0)openAttachment(m.attachment);else if(w==1)saveAttachmentToPublic(new File(m.attachment));else confirmDeleteMessage(m.id);}).show();
                }else confirmDeleteMessage(m.id);
                return true;
            });
            LinearLayout line=new LinearLayout(this);line.setGravity(m.outgoing?Gravity.RIGHT:Gravity.LEFT);line.addView(bubble);LinearLayout.LayoutParams p=lp(-1,-2);p.bottomMargin=dp(8);msgs.addView(line,p);
        }
        sv.post(()->sv.fullScroll(View.FOCUS_DOWN));
        LinearLayout compose=new LinearLayout(this);compose.setGravity(Gravity.CENTER_VERTICAL);compose.setPadding(dp(8),dp(7),dp(8),dp(7));compose.setBackgroundColor(Color.rgb(35,36,41));
        TextView attach=text("＋",27,Color.rgb(0,160,245),true);attach.setGravity(Gravity.CENTER);compose.addView(attach,lp(dp(42),dp(46)));attach.setOnClickListener(v->pickFile());
        EditText input=field("پیام...");input.setSingleLine(true);input.setBackground(shape(Color.rgb(49,50,56),Color.rgb(65,66,72)));compose.addView(input,new LinearLayout.LayoutParams(0,dp(46),1));
        TextView voice=text("🎙",21,Color.WHITE,true);voice.setGravity(Gravity.CENTER);compose.addView(voice,lp(dp(44),dp(46)));voice.setOnClickListener(v->recordVoice());
        TextView send=text("➤",24,Color.WHITE,true);send.setGravity(Gravity.CENTER);send.setBackground(shape(Color.rgb(0,150,220),Color.rgb(0,150,220)));compose.addView(send,lp(dp(46),dp(46)));send.setOnClickListener(v->{String message=input.getText().toString().trim();if(!message.isEmpty())sendInChat(message);});
        body.addView(compose);
        setContentView(root);
        }catch(RuntimeException e){
            android.util.Log.e("NEKROS","Failed to open conversation id="+id,e);
            Toast.makeText(this,"باز کردن گفت‌وگو با خطا روبه‌رو شد؛ برنامه بسته نمی‌شود",Toast.LENGTH_LONG).show();
            home();
        }
    }
    private void renameChat(long id,String old){
        EditText name=field("نام مخاطب");name.setText(old);
        new AlertDialog.Builder(this).setTitle("تغییر نام محلی مخاطب").setView(name).setNegativeButton("لغو",null).setPositiveButton("ذخیره",(d,w)->{String n=name.getText().toString().trim();if(!n.isEmpty()){db.renameChat(id,n);open(id,n);}}).show();
    }
    private String localIpAddress(){
        try{
            java.util.Enumeration<java.net.NetworkInterface> interfaces=java.net.NetworkInterface.getNetworkInterfaces();
            while(interfaces.hasMoreElements()){
                java.net.NetworkInterface ni=interfaces.nextElement();
                java.util.Enumeration<java.net.InetAddress> addresses=ni.getInetAddresses();
                while(addresses.hasMoreElements()){
                    java.net.InetAddress address=addresses.nextElement();
                    if(!address.isLoopbackAddress()&&address instanceof java.net.Inet4Address)return address.getHostAddress();
                }
            }
        }catch(Exception ignored){}
        return "نامشخص";
    }
    private void configurePeer(long id,String title){
        String[] methods={"Wi‑Fi / نقطه اتصال","Bluetooth"};
        new AlertDialog.Builder(this).setTitle("اتصال یک‌باره به "+title).setItems(methods,(d,which)->{
            if(which==0){
                EditText ip=field("IP گوشی مخاطب");
                new AlertDialog.Builder(this).setTitle("ثبت اتصال Wi‑Fi").setMessage("این IP ذخیره می‌شود و برای پیام‌های بعدی دوباره پرسیده نمی‌شود.").setView(ip).setNegativeButton("بعداً",null).setPositiveButton("ذخیره",(x,w)->{String host=ip.getText().toString().trim();if(!host.isEmpty())db.setPeerIp(id,host);}).show();
            }else chooseBluetoothPeer(id);
        }).setNegativeButton("بعداً",null).show();
    }
    private void chooseBluetoothPeer(long id){
        try{
            if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQUEST_BT_CONNECT);return;}
            BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();if(a==null||!a.isEnabled()){Toast.makeText(this,"Bluetooth را روشن کن",Toast.LENGTH_SHORT).show();return;}
            java.util.ArrayList<BluetoothDevice> devices=new java.util.ArrayList<>(a.getBondedDevices());if(devices.isEmpty()){Toast.makeText(this,"ابتدا گوشی‌ها را از تنظیمات Android جفت کن",Toast.LENGTH_LONG).show();return;}
            String[] names=new String[devices.size()];for(int i=0;i<devices.size();i++){String n=devices.get(i).getName();names[i]=(n==null?"دستگاه":n)+" • "+devices.get(i).getAddress();}
            new AlertDialog.Builder(this).setTitle("ذخیره مخاطب Bluetooth").setItems(names,(d,w)->db.setPeerBluetooth(id,devices.get(w).getAddress())).setNegativeButton("لغو",null).show();
        }catch(Exception e){Toast.makeText(this,"دسترسی به Bluetooth ممکن نشد",Toast.LENGTH_SHORT).show();}
    }
    private void sendInChat(String message){
        try{
            String ip=db.getPeerIp(chatId),mac=db.getPeerBluetooth(chatId);
            if(!ip.isEmpty()){
                db.addMessage(chatId,message,true,null);
                db.enqueueOutgoing(chatId,ip,chatTitle,db.getSetting("display_name","مصطفی"),message,null,null);
                try{OutboxWorker.schedule(this);}catch(RuntimeException workerError){android.util.Log.e("NEKROS","Could not schedule outgoing message",workerError);}
                open(chatId,chatTitle);return;
            }
            if(!mac.isEmpty()){sendBluetoothToSaved(message);return;}
            configurePeer(chatId,chatTitle);
            Toast.makeText(this,"اتصال مخاطب را یک‌بار ذخیره کن؛ سپس پیام را دوباره بفرست",Toast.LENGTH_LONG).show();
        }catch(RuntimeException e){
            android.util.Log.e("NEKROS","Failed to send message",e);
            Toast.makeText(this,"ارسال پیام با خطا روبه‌رو شد؛ برنامه بسته نمی‌شود",Toast.LENGTH_LONG).show();
            if(chatId>0)open(chatId,chatTitle);
        }
    }
    private void sendBluetoothToSaved(String message){
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQUEST_BT_CONNECT);return;}
        try{BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();BluetoothDevice d=a.getRemoteDevice(db.getPeerBluetooth(chatId));db.addMessage(chatId,message,true,null);bt.sendMessage(d,db.getSetting("display_name","مصطفی"),message);open(chatId,chatTitle);}
        catch(Exception e){Toast.makeText(this,"اتصال Bluetooth ذخیره‌شده در دسترس نیست",Toast.LENGTH_LONG).show();}
    }
    private void sendFileToSavedPeer(File file,String name){
        String ip=db.getPeerIp(chatId),mac=db.getPeerBluetooth(chatId);
        if(!ip.isEmpty()){File permanent=new File(new File(getFilesDir(),"outbox"),file.getName());try{File dir=permanent.getParentFile();if(!dir.exists())dir.mkdirs();try(InputStream in=new FileInputStream(file);OutputStream out=new FileOutputStream(permanent)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}}catch(Exception e){Toast.makeText(this,"ذخیره فایل برای ارسال پس‌زمینه ناموفق بود",Toast.LENGTH_LONG).show();return;}db.addMessage(chatId,"فایل: "+name,true,permanent.getAbsolutePath());db.enqueueOutgoing(chatId,ip,chatTitle,db.getSetting("display_name","مصطفی"),null,permanent.getAbsolutePath(),name);OutboxWorker.schedule(this);open(chatId,chatTitle);return;}
        if(!mac.isEmpty()){
            try{if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQUEST_BT_CONNECT);return;}
                BluetoothDevice d=BluetoothAdapter.getDefaultAdapter().getRemoteDevice(mac);bt.sendFile(d,db.getSetting("display_name","مصطفی"),file,name);db.addMessage(chatId,"فایل: "+name,true,file.getAbsolutePath());open(chatId,chatTitle);return;
            }catch(Exception ignored){}
        }
        configurePeer(chatId,chatTitle);Toast.makeText(this,"اتصال مخاطب را ذخیره کن و دوباره فایل را انتخاب کن",Toast.LENGTH_LONG).show();
    }
    private void confirmDeleteChat(long id,String title){new AlertDialog.Builder(this).setTitle("حذف مخاطب").setMessage("مخاطب «"+title+"» و تمام پیام‌های ذخیره‌شدهٔ او از این گوشی حذف شوند؟ این کار قابل بازگشت نیست.").setNegativeButton("لغو",null).setPositiveButton("حذف",(d,w)->{db.deleteChat(id);if(chatId==id)home();else home();}).show();}
    @Override public void onBackPressed(){
        if(chatId>0){home();return;}
        long now=System.currentTimeMillis();
        if(now-lastBackPress<2000){super.onBackPressed();return;}
        lastBackPress=now;Toast.makeText(this,"برای خروج، دوباره دکمه بازگشت را بزن",Toast.LENGTH_SHORT).show();
    }
    private void sendTextDialog(String message){
        String[] choices={"Wi‑Fi / نقطه اتصال","Bluetooth"};
        new AlertDialog.Builder(this).setTitle("روش ارسال پیام").setItems(choices,(d,which)->{
            if(which==0){
                EditText ip=field("IP گوشی مقصد");
                new AlertDialog.Builder(this).setTitle("ارسال با Wi‑Fi").setView(ip).setNegativeButton("لغو",null).setPositiveButton("ارسال",(x,w)->{
                    String host=ip.getText().toString().trim();if(host.isEmpty())return;
                    db.addMessage(chatId,message,true,null);lan.sendMessage(host,db.getSetting("display_name","NEKROS"),message);open(chatId,chatTitle);
                }).show();
            }else sendTextBluetooth(message);
        }).setNegativeButton("لغو",null).show();
    }
    private void sendTextBluetooth(String message){
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQUEST_BT_CONNECT);return;
        }
        try{
            BluetoothAdapter adapter=BluetoothAdapter.getDefaultAdapter();
            if(adapter==null||!adapter.isEnabled()){Toast.makeText(this,"ابتدا Bluetooth را روشن کن",Toast.LENGTH_LONG).show();return;}
            java.util.Set<BluetoothDevice> paired=adapter.getBondedDevices();
            if(paired==null||paired.isEmpty()){Toast.makeText(this,"ابتدا گوشی‌ها را در تنظیمات Android جفت کن",Toast.LENGTH_LONG).show();return;}
            java.util.ArrayList<BluetoothDevice> devices=new java.util.ArrayList<>(paired);
            String[] labels=new String[devices.size()];
            for(int i=0;i<devices.size();i++){BluetoothDevice d=devices.get(i);String n=d.getName();labels[i]=(n==null?"دستگاه":n)+" • "+d.getAddress();}
            new AlertDialog.Builder(this).setTitle("انتخاب گوشی مقصد").setItems(labels,(d,which)->{
                BluetoothDevice target=devices.get(which);db.addMessage(chatId,message,true,null);
                bt.sendMessage(target,db.getSetting("display_name","NEKROS"),message);open(chatId,chatTitle);
            }).setNegativeButton("لغو",null).show();
        }catch(SecurityException e){Toast.makeText(this,"مجوز Bluetooth لازم است",Toast.LENGTH_LONG).show();}
    }
    private void connectDialog(){LinearLayout form=new LinearLayout(this);form.setOrientation(1);EditText ip=field("IP گوشی مقصد؛ مثال 192.168.43.25");EditText msg=field("متن پیام");form.addView(ip,lp(-1,dp(48)));form.addView(msg,lp(-1,dp(48)));new AlertDialog.Builder(this).setTitle("ارسال پیام در شبکهٔ محلی").setMessage("هر دو گوشی باید به یک Wi‑Fi یا نقطهٔ اتصال وصل باشند و NEKROS در هر دو باز باشد.").setView(form).setNegativeButton("لغو",null).setPositiveButton("ارسال",(d,w)->{String host=ip.getText().toString().trim(),bodyText=msg.getText().toString().trim();if(host.isEmpty()||bodyText.isEmpty()){Toast.makeText(this,"IP و متن پیام لازم است",0).show();return;}long id=db.ensureChat("گوشی "+host);db.addMessage(id,bodyText,true,null);lan.sendMessage(host,db.getSetting("display_name","NEKROS"),bodyText);home();}).show();}
    private void bluetoothConnect(){
        BluetoothAdapter adapter=BluetoothAdapter.getDefaultAdapter();
        if(adapter==null){Toast.makeText(this,"این گوشی بلوتوث ندارد",Toast.LENGTH_LONG).show();return;}
        if(Build.VERSION.SDK_INT>=31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQUEST_BT_CONNECT);return;
        }
        showPairedBluetoothDevices(adapter);
    }
    private void showPairedBluetoothDevices(BluetoothAdapter adapter){
        try{
            if(!adapter.isEnabled()){startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),REQUEST_BT_ENABLE_SEND);return;}
            bt.start();
            java.util.Set<BluetoothDevice> paired=adapter.getBondedDevices();
            if(paired==null||paired.isEmpty()){new AlertDialog.Builder(this).setTitle("دستگاه جفت‌شده‌ای نیست").setMessage("ابتدا از تنظیمات بلوتوث اندروید، دو گوشی را Pair کن؛ سپس دوباره اینجا بیا.").setPositiveButton("باشه",null).show();return;}
            java.util.ArrayList<BluetoothDevice> devices=new java.util.ArrayList<>(paired);
            String[] labels=new String[devices.size()];
            for(int i=0;i<devices.size();i++){BluetoothDevice d=devices.get(i);String n=d.getName();labels[i]=(n==null?"دستگاه بلوتوث":n)+" • "+d.getAddress();}
            new AlertDialog.Builder(this).setTitle("انتخاب گوشی جفت‌شده").setItems(labels,(dialog,which)->composeBluetoothMessage(devices.get(which))).setNegativeButton("لغو",null).show();
        }catch(SecurityException e){Toast.makeText(this,"مجوز بلوتوث داده نشده است",Toast.LENGTH_LONG).show();}
    }
    private void composeBluetoothMessage(BluetoothDevice device){
        EditText message=field("متن پیام");
        String title;
        try{title=device.getName();}catch(SecurityException e){title="گوشی بلوتوث";}
        final String peerName=title==null?"گوشی بلوتوث":title;
        new AlertDialog.Builder(this).setTitle("ارسال با Bluetooth به "+peerName).setView(message).setNegativeButton("لغو",null).setPositiveButton("ارسال",(d,w)->{
            String bodyText=message.getText().toString().trim();if(bodyText.isEmpty())return;
            long id=db.ensureChat(peerName);db.addMessage(id,bodyText,true,null);bt.sendMessage(device,db.getSetting("display_name","NEKROS"),bodyText);home();
        }).show();
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if(requestCode==50){if(grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED)Toast.makeText(this,"اعلان پیام‌های دریافتی فعال شد",Toast.LENGTH_SHORT).show();return;}
        if(requestCode==REQUEST_P2P_PERMISSIONS){if(grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED)startReceiveService();else Toast.makeText(this,"برای اتصال مستقیم، مجوز دستگاه‌های نزدیک لازم است",Toast.LENGTH_LONG).show();return;}
        if(requestCode==REQUEST_BT_CONNECT){
            if(grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED)bluetoothConnect();
            else Toast.makeText(this,"برای اتصال بلوتوث، مجوز اتصال لازم است",Toast.LENGTH_LONG).show();
        }
        if(requestCode==REQUEST_BT_RECEIVE){
            if(grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED)enableBluetoothReceive();
            else Toast.makeText(this,"برای دریافت Bluetooth مجوز اتصال لازم است",Toast.LENGTH_LONG).show();
        }
        if(requestCode==7&&grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED)recordVoice();
    }
    private void pickFile(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK_FILE);}
    @Override protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data);
        if(req==REQUEST_BT_ENABLE&&res==RESULT_OK){enableBluetoothReceive();return;}
        if(req==REQUEST_BT_ENABLE_SEND&&res==RESULT_OK){bluetoothConnect();return;}
        if(req==PICK_PROFILE&&res==RESULT_OK&&data!=null&&data.getData()!=null){
            try{File dest=new File(getFilesDir(),"my_profile.png");try(InputStream in=getContentResolver().openInputStream(data.getData());OutputStream out=new FileOutputStream(dest)){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}db.setSetting("profile_photo_path",dest.getAbsolutePath());home();Toast.makeText(this,"عکس پروفایل ذخیره و اعمال شد",Toast.LENGTH_SHORT).show();}
            catch(Exception e){Toast.makeText(this,"ذخیره عکس پروفایل ناموفق بود",Toast.LENGTH_LONG).show();}return;
        }
        if(req==PICK_AVATAR&&res==RESULT_OK&&data!=null&&data.getData()!=null){
            try{File dest=new File(getFilesDir(),"chat_avatar_"+pendingAvatarChatId+".png");try(InputStream in=getContentResolver().openInputStream(data.getData());OutputStream out=new FileOutputStream(dest)){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}db.setSetting("chat_avatar_"+pendingAvatarChatId,dest.getAbsolutePath());home();}
            catch(Exception e){Toast.makeText(this,"ذخیره عکس مخاطب ناموفق بود",Toast.LENGTH_LONG).show();}return;
        }
        if(req==PICK_LOGO&&res==RESULT_OK&&data!=null&&data.getData()!=null){
            try{File dest=new File(getFilesDir(),"custom_app_logo.png");try(InputStream in=getContentResolver().openInputStream(data.getData());OutputStream out=new FileOutputStream(dest)){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}db.setSetting("app_logo_path",dest.getAbsolutePath());settings();}
            catch(Exception e){Toast.makeText(this,"ذخیره لوگو ناموفق بود",Toast.LENGTH_LONG).show();}
            return;
        }
        if(req==PICK_FILE&&res==RESULT_OK&&data!=null&&data.getData()!=null&&chatId>0){
            Uri uri=data.getData();
            String name="attachment_"+System.currentTimeMillis();
            try(Cursor c=getContentResolver().query(uri,null,null,null,null)){
                if(c!=null&&c.moveToFirst()){int col=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(col>=0)name=c.getString(col);}
            }catch(Exception ignored){}
            try{
                File dir=new File(getFilesDir(),"outgoing");if(!dir.exists())dir.mkdirs();
                File copy=new File(dir,System.currentTimeMillis()+"_"+name.replaceAll("[\\\\/:*?\"<>|]","_"));
                try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(copy)){
                    if(in==null)throw new IOException("Cannot open selected file");
                    byte[] buffer=new byte[32768];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
                }
                sendFileDialog(copy,name);
            }catch(Exception e){Toast.makeText(this,"خواندن فایل انتخاب‌شده ناموفق بود",Toast.LENGTH_LONG).show();}
        }
    }
    private void enableBluetoothReceive(){
        BluetoothAdapter adapter=BluetoothAdapter.getDefaultAdapter();
        if(adapter==null){Toast.makeText(this,"این گوشی Bluetooth ندارد",Toast.LENGTH_LONG).show();return;}
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQUEST_BT_RECEIVE);return;
        }
        try{
            if(!adapter.isEnabled()){startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),REQUEST_BT_ENABLE);return;}
            bt.start();
        }catch(SecurityException e){Toast.makeText(this,"مجوز Bluetooth لازم است",Toast.LENGTH_LONG).show();}
        catch(Exception e){Toast.makeText(this,"فعال‌سازی دریافت Bluetooth ناموفق بود",Toast.LENGTH_LONG).show();}
    }
    private void sendFileDialog(File file,String displayName){sendFileToSavedPeer(file,displayName);}
    private void sendFileBluetooth(File file,String displayName){
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQUEST_BT_CONNECT);return;
        }
        try{
            BluetoothAdapter adapter=BluetoothAdapter.getDefaultAdapter();
            if(adapter==null||!adapter.isEnabled()){Toast.makeText(this,"ابتدا Bluetooth را روشن کن",Toast.LENGTH_LONG).show();return;}
            java.util.Set<BluetoothDevice> paired=adapter.getBondedDevices();
            if(paired==null||paired.isEmpty()){Toast.makeText(this,"ابتدا دو گوشی را در تنظیمات Android جفت کن",Toast.LENGTH_LONG).show();return;}
            java.util.ArrayList<BluetoothDevice> devices=new java.util.ArrayList<>(paired);
            String[] labels=new String[devices.size()];
            for(int i=0;i<devices.size();i++){BluetoothDevice d=devices.get(i);String n=d.getName();labels[i]=(n==null?"دستگاه":n)+" • "+d.getAddress();}
            new AlertDialog.Builder(this).setTitle("انتخاب دستگاه مقصد").setItems(labels,(d,which)->{
                BluetoothDevice target=devices.get(which);
                bt.sendFile(target,db.getSetting("display_name","NEKROS"),file,displayName);
                db.addMessage(chatId,"فایل برای ارسال انتخاب شد",true,file.getAbsolutePath());
                open(chatId,chatTitle);
            }).setNegativeButton("لغو",null).show();
        }catch(SecurityException e){Toast.makeText(this,"مجوز Bluetooth لازم است",Toast.LENGTH_LONG).show();}
    }
    private void confirmDeleteMessage(long id){
        new AlertDialog.Builder(this).setTitle("حذف پیام").setMessage("این پیام فقط از گوشی خودت حذف شود؟")
            .setNegativeButton("لغو",null).setPositiveButton("حذف",(d,w)->{db.deleteMessage(id);open(chatId,chatTitle);}).show();
    }
    private void openAttachment(String path){
        try{
            File file=new File(path);if(!file.exists()){Toast.makeText(this,"فایل در این گوشی پیدا نشد",Toast.LENGTH_LONG).show();return;}
            android.net.Uri uri=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".fileprovider",file);
            String type=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(android.webkit.MimeTypeMap.getFileExtensionFromUrl(file.getName()));
            Intent view=new Intent(Intent.ACTION_VIEW);view.setDataAndType(uri,type==null?"application/octet-stream":type);view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(view,"باز کردن فایل"));
        }catch(Exception e){Toast.makeText(this,"برنامه‌ای برای بازکردن این فایل پیدا نشد",Toast.LENGTH_LONG).show();}
    }
    private void saveAttachmentToPublic(File source){
        if(source==null||!source.isFile()){Toast.makeText(this,"فایل پیدا نشد",Toast.LENGTH_LONG).show();return;}
        android.net.Uri target=null;
        try{
            String ext=android.webkit.MimeTypeMap.getFileExtensionFromUrl(source.getName());
            String mime=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext==null?"":ext.toLowerCase(Locale.ROOT));
            if(mime==null)mime="application/octet-stream";
            boolean image=mime.startsWith("image/"),video=mime.startsWith("video/");
            android.net.Uri collection=image?MediaStore.Images.Media.EXTERNAL_CONTENT_URI:(video?MediaStore.Video.Media.EXTERNAL_CONTENT_URI:MediaStore.Downloads.EXTERNAL_CONTENT_URI);
            ContentValues values=new ContentValues();values.put(MediaStore.MediaColumns.DISPLAY_NAME,source.getName());values.put(MediaStore.MediaColumns.MIME_TYPE,mime);
            values.put(MediaStore.MediaColumns.RELATIVE_PATH,image?Environment.DIRECTORY_PICTURES+"/NEKROS":(video?Environment.DIRECTORY_MOVIES+"/NEKROS":Environment.DIRECTORY_DOWNLOADS+"/NEKROS"));
            values.put(MediaStore.MediaColumns.IS_PENDING,1);
            target=getContentResolver().insert(collection,values);if(target==null)throw new IOException("ایجاد فایل مقصد ناموفق بود");
            try(InputStream in=new FileInputStream(source);OutputStream out=getContentResolver().openOutputStream(target,"w")){
                if(out==null)throw new IOException("مسیر ذخیره باز نشد");byte[] buffer=new byte[32768];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);out.flush();
            }
            ContentValues ready=new ContentValues();ready.put(MediaStore.MediaColumns.IS_PENDING,0);getContentResolver().update(target,ready,null,null);
            Toast.makeText(this,image?"تصویر در گالری ذخیره شد":"فایل در پوشه دانلودها ذخیره شد",Toast.LENGTH_LONG).show();
        }catch(Exception e){if(target!=null)getContentResolver().delete(target,null,null);Toast.makeText(this,"ذخیره فایل ناموفق بود: "+e.getMessage(),Toast.LENGTH_LONG).show();}
    }

    private boolean isAudioFile(String path){String p=path==null?"":path.toLowerCase(java.util.Locale.ROOT);return p.endsWith(".m4a")||p.endsWith(".mp3")||p.endsWith(".aac")||p.endsWith(".wav")||p.endsWith(".ogg");}
    private void playVoice(String path,TextView button){
        try{
            if(voicePlayer!=null){voicePlayer.stop();voicePlayer.release();voicePlayer=null;}
            voicePlayer=new android.media.MediaPlayer();voicePlayer.setDataSource(path);
            voicePlayer.setOnPreparedListener(mp->{button.setText("❚❚  در حال پخش پیام صوتی");mp.start();});
            voicePlayer.setOnCompletionListener(mp->{button.setText("▶  پخش پیام صوتی");mp.release();voicePlayer=null;});
            voicePlayer.setOnErrorListener((mp,what,extra)->{button.setText("▶  پخش پیام صوتی");mp.release();voicePlayer=null;Toast.makeText(this,"پخش پیام صوتی ناموفق بود",Toast.LENGTH_SHORT).show();return true;});
            voicePlayer.prepareAsync();
        }catch(Exception e){Toast.makeText(this,"فایل صوتی قابل پخش نیست",Toast.LENGTH_SHORT).show();}
    }
    private void recordVoice(){
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},7);return;}
        if(recorder!=null){try{recorder.stop();recorder.release();}catch(Exception ignored){}recorder=null;if(voiceFile!=null&&voiceFile.exists()){sendFileToSavedPeer(voiceFile,voiceFile.getName());}return;}
        try{File voiceDir=new File(getFilesDir(),"outgoing_voice");if(!voiceDir.exists())voiceDir.mkdirs();voiceFile=new File(voiceDir,"voice_"+System.currentTimeMillis()+".m4a");recorder=new MediaRecorder();recorder.setAudioSource(MediaRecorder.AudioSource.MIC);recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);recorder.setOutputFile(voiceFile.getAbsolutePath());recorder.prepare();recorder.start();Toast.makeText(this,"ضبط فعال است؛ دوباره دکمه را بزن تا ذخیره شود.",Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(this,"ضبط صدا شروع نشد.",0).show();recorder=null;}
    }

    private void applyAppLogo(ImageView view){
        String path=db.getSetting("app_logo_path","");
        if(!path.isEmpty()&&new File(path).exists()){view.setImageBitmap(BitmapFactory.decodeFile(path));return;}
        String icon=db.getSetting("app_logo_builtin","ic_logo_flower");
        int res=getResources().getIdentifier(icon,"drawable",getPackageName());
        view.setImageResource(res==0?R.drawable.ic_logo_flower:res);
    }
    private void chooseBuiltInLogo(){
        String[] labels={"گل صورتی (لوگوی اصلی)","ماشین‌حساب","رادیو","قطب‌نما","دوربین","ابزارها","تقویم","جستجو","پوشه"};
        String[] icons={"ic_logo_flower","ic_camouflage_calculator","ic_camouflage_radio","ic_camouflage_compass","ic_camouflage_camera","ic_camouflage_tools","ic_camouflage_calendar","ic_camouflage_search","ic_camouflage_folder"};
        new AlertDialog.Builder(this).setTitle("انتخاب ظاهر آیکون برنامه").setItems(labels,(d,which)->{
            db.setSetting("app_logo_builtin",icons[which]);db.setSetting("app_logo_path","");
            settings();
        }).show();
    }
    private void settings(){inSettings=true;frame("تنظیمات و شخصی‌سازی");EditText title=field("نام برنامه");title.setText(db.getSetting("app_title","NEKROS PRIVATE"));body.addView(title,lp(-1,dp(48)));button(body,"ذخیره نام برنامه",()->{db.setSetting("app_title",title.getText().toString().trim().isEmpty()?"NEKROS PRIVATE":title.getText().toString().trim());settings();});
        EditText name=field("نامی که مخاطبان از تو می‌بینند");name.setText(db.getSetting("display_name","مصطفی"));body.addView(name,lp(-1,dp(48)));button(body,"ذخیره نام نمایشی",()->{db.setSetting("display_name",name.getText().toString());Toast.makeText(this,"نام نمایشی ذخیره شد",0).show();});
        button(body,"انتخاب لوگو از آیکون‌های آماده",()->chooseBuiltInLogo());
        button(body,"انتخاب عکس پروفایل من",()->{Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT);pick.setType("image/*");pick.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(pick,PICK_PROFILE);});
        button(body,"انتخاب لوگو از گالری گوشی",()->{Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT);pick.setType("image/*");pick.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(pick,PICK_LOGO);});
        button(body,"اعمال نام و لوگو روی صفحه اصلی گوشی",()->createBrandedShortcut());
        String ownPhoto=db.getSetting("profile_photo_path","");if(!ownPhoto.isEmpty()&&new File(ownPhoto).exists()){ImageView profile=new ImageView(this);profile.setImageBitmap(BitmapFactory.decodeFile(ownPhoto));profile.setScaleType(ImageView.ScaleType.CENTER_CROP);body.addView(profile,lp(dp(88),dp(88)));}
        button(body,"تغییر PIN قفل برنامه",()->setPin());button(body,"تغییر رنگ تم",()->{db.setSetting("theme_red",db.getSetting("theme_red","1").equals("1")?"0":"1");Toast.makeText(this,"رنگ ذخیره شد؛ در بازکردن بعدی اعمال می‌شود.",0).show();});button(body,"بازگشت",()->home());
        body.addView(text("پیام‌ها و فایل‌های Wi‑Fi رمزگذاری سرتاسری ندارند؛ فقط در شبکه مطمئن استفاده کن و اطلاعات حساس نفرست. گروه‌ها هنوز بین گوشی‌ها همگام‌سازی نمی‌شوند.",12,muted,false));
    }
    private void createBrandedShortcut(){
        if(Build.VERSION.SDK_INT<26){Toast.makeText(this,"ساخت میانبر سفارشی در این نسخه Android پشتیبانی نمی‌شود",Toast.LENGTH_LONG).show();return;}
        try{
            android.content.pm.ShortcutManager manager=getSystemService(android.content.pm.ShortcutManager.class);
            if(manager==null||!manager.isRequestPinShortcutSupported()){Toast.makeText(this,"لانچر گوشی ساخت میانبر را پشتیبانی نمی‌کند",Toast.LENGTH_LONG).show();return;}
            String title=db.getSetting("app_title","NEKROS PRIVATE");
            Intent launch=new Intent(this,MainActivity.class);launch.setAction(Intent.ACTION_VIEW);
            android.graphics.Bitmap bitmap=null;String path=db.getSetting("app_logo_path","");
            if(!path.isEmpty()&&new File(path).exists())bitmap=BitmapFactory.decodeFile(path);
            android.graphics.drawable.Icon icon;
            if(bitmap!=null){icon=android.graphics.drawable.Icon.createWithBitmap(bitmap);}
            else{
                String selected=db.getSetting("app_logo_builtin","ic_logo_flower");
                int iconRes=getResources().getIdentifier(selected,"drawable",getPackageName());
                if(iconRes==0)iconRes=R.drawable.ic_logo_flower;
                icon=android.graphics.drawable.Icon.createWithResource(this,iconRes);
            }
            android.content.pm.ShortcutInfo shortcut=new android.content.pm.ShortcutInfo.Builder(this,"nekros_private_custom_"+System.currentTimeMillis()).setShortLabel(title.length()>12?title.substring(0,12):title).setLongLabel(title).setIcon(icon).setIntent(launch).build();
            manager.requestPinShortcut(shortcut,null);
            Toast.makeText(this,"درخواست ساخت میانبر با لوگوی انتخابی ارسال شد؛ آن را در صفحه اصلی تأیید کن",Toast.LENGTH_LONG).show();
        }catch(Exception e){Toast.makeText(this,"ساخت میانبر ناموفق بود",Toast.LENGTH_LONG).show();}
    }
    private void setPin(){EditText p=field("PIN حداقل 6 رقم");new AlertDialog.Builder(this).setTitle("تنظیم PIN").setView(p).setNegativeButton("لغو",null).setPositiveButton("ذخیره",(d,w)->{String v=p.getText().toString();if(v.length()<6){Toast.makeText(this,"PIN باید حداقل ۶ رقم باشد",0).show();return;}db.setSetting("pin_hash",hash(v));home();}).show();}
    private String hash(String pin){try{byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);PBEKeySpec spec=new PBEKeySpec(pin.toCharArray(),salt,120000,256);byte[] key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();return Base64.getEncoder().encodeToString(salt)+":"+Base64.getEncoder().encodeToString(key);}catch(Exception e){return "";}}
    private boolean verify(String pin,String saved){try{String[] a=saved.split(":");byte[] salt=Base64.getDecoder().decode(a[0]);PBEKeySpec spec=new PBEKeySpec(pin.toCharArray(),salt,120000,256);byte[] key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();return MessageDigest.isEqual(key,Base64.getDecoder().decode(a[1]));}catch(Exception e){return false;}}
    private void pinGate(){frame("قفل محلی");EditText p=field("PIN");body.addView(p,lp(-1,dp(50)));button(body,"باز کردن",()->{if(verify(p.getText().toString(),db.getSetting("pin_hash",""))){home();}else Toast.makeText(this,"PIN اشتباه است",0).show();});}
    @Override public void onMessage(String peer,String message){long id=db.ensureChat(peer);db.addMessage(id,message,false,null);if(chatId==id)open(id,peer);Toast.makeText(this,"پیام محلی از "+peer+" دریافت شد",0).show();}
    @Override public void onFile(String peer,File file){long id=db.ensureChat(peer);db.addMessage(id,"فایل دریافت شد",false,file.getAbsolutePath());if(chatId==id)open(id,peer);Toast.makeText(this,"فایل دریافت شد: "+file.getName(),Toast.LENGTH_LONG).show();}
    @Override public void onState(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
}
// Build validation: branded chat UI, saved peer connections, and double-back exit.

// Rebuild marker: include latest peer discovery outbox retry scheduling.

// Rebuild marker: local WebRTC call UI and signaling integration.
