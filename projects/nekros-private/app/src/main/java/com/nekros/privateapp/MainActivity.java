package com.nekros.privateapp;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.BitmapFactory;\nimport android.widget.ImageView;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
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
    private static final int PICK_FILE=41, REQUEST_BT_CONNECT=42, REQUEST_BT_ENABLE=43, REQUEST_BT_RECEIVE=44, REQUEST_BT_ENABLE_SEND=45, PICK_LOGO=46; private long lastBackPress=0; private boolean inSettings=false; private String pendingPin=""; private MediaRecorder recorder; private File voiceFile;
    @Override public void onCreate(Bundle b){super.onCreate(b);db=new LocalStore(this);getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);File receivedDir=new File(getFilesDir(),"received");lan=new LanTransport(receivedDir,this);lan.start();bt=new BluetoothTransport(receivedDir,this);if(db.getSetting("pin_hash","").isEmpty())home();else pinGate();}
    @Override public void onDestroy(){if(recorder!=null){try{recorder.stop();recorder.release();}catch(Exception ignored){}recorder=null;}if(lan!=null)lan.stop();if(bt!=null)bt.stop();super.onDestroy();}
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable shape(int c,int s){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(14));d.setStroke(dp(1),s);return d;}
    private TextView text(String s,int z,int c,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(z);t.setTextColor(c);t.setTypeface(Typeface.create("sans-serif",bold?1:0));return t;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    private void frame(String sub){
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(12),dp(10),dp(12),dp(8));root.setBackgroundColor(Color.rgb(11,18,25));
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo=new ImageView(this);String logoPath=db.getSetting("app_logo_path","");
        if(!logoPath.isEmpty()&&new File(logoPath).exists())logo.setImageBitmap(BitmapFactory.decodeFile(logoPath));else logo.setImageResource(android.R.drawable.sym_def_app_icon);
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
        chatId=-1;frame("آفلاین • اتصال فقط در شبکهٔ محلی");
        EditText q=field("جست‌وجوی گفت‌وگو");body.addView(q,lp(-1,dp(48)));
        ScrollView sv=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(1);sv.addView(list);body.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
        Runnable refresh=()->{list.removeAllViews();for(LocalStore.Chat c:db.getChats(q.getText().toString())){TextView row=text((c.group?"▣  ":"●  ")+c.title+"\n"+c.lastMessage,15,Color.WHITE,true);row.setPadding(dp(14),dp(14),dp(14),dp(14));row.setBackground(shape(panel,panel));LinearLayout.LayoutParams p=lp(-1,-2);p.bottomMargin=dp(8);list.addView(row,p);row.setOnClickListener(v->open(c.id,c.title));}};
        refresh.run();q.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){refresh.run();}public void afterTextChanged(android.text.Editable e){}});
        button(body,"＋ گفت‌وگوی جدید",()->newChat(false));button(body,"＋ ساخت گروه محلی",()->newChat(true));button(body,"⇄ ارسال با Wi‑Fi / نقطهٔ اتصال",()->connectDialog());button(body,"ᛒ اتصال با Bluetooth",()->bluetoothConnect());button(body,"فعال‌سازی دریافت Bluetooth",()->enableBluetoothReceive());button(body,"⚙ تنظیمات و امنیت",()->settings());
        body.addView(text("IP این گوشی در شبکه محلی: "+localIpAddress(),12,Color.WHITE,true));body.addView(text("برای ارتباط، هر دو گوشی باید روی یک Wi‑Fi یا نقطهٔ اتصال باشند. در گوشی مقصد نیز NEKROS PRIVATE باید باز باشد.",12,muted,false));
    }
    private void newChat(boolean group){
        EditText e=field(group?"نام گروه":"نام مخاطب (مثلاً فرشته یا مصطفی)");
        new AlertDialog.Builder(this).setTitle(group?"گروه جدید":"گفت‌وگوی جدید").setMessage("نامی که اینجا می‌نویسی فقط در گوشی خودت نمایش داده می‌شود. برای مخاطب، نام تو از تنظیمات نام نمایشی ارسال می‌شود.").setView(e).setNegativeButton("لغو",null).setPositiveButton("ساخت",(d,w)->{
            String n=e.getText().toString().trim();if(n.isEmpty())n=group?"گروه جدید":"مخاطب";
            long id=db.createChat(n,group);if(!group)configurePeer(id,n);open(id,n);
        }).show();
    }
    private void open(long id,String title){
        chatId=id;chatTitle=title;frame("گفت‌وگوی محلی • "+title);
        LinearLayout head=new LinearLayout(this);TextView back=text("‹",30,red,true);head.addView(back,lp(dp(38),dp(44)));back.setOnClickListener(v->home());head.addView(text(title,18,Color.WHITE,true));body.addView(head);
        ScrollView sv=new ScrollView(this);LinearLayout msgs=new LinearLayout(this);msgs.setOrientation(1);sv.addView(msgs);body.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
        for(LocalStore.Message m:db.getMessages(id)){TextView bubble=text((m.body.isEmpty()?"پیوست":m.body)+(m.attachment==null?"":"\n📎 "+new File(m.attachment).getName()),14,Color.WHITE,false);bubble.setPadding(dp(13),dp(10),dp(13),dp(10));bubble.setBackground(shape(m.outgoing?Color.rgb(0,92,75):panel,m.outgoing?red:Color.rgb(38,52,61)));if(m.attachment!=null){String attachmentPath=m.attachment;bubble.setOnClickListener(v->openAttachment(attachmentPath));}LinearLayout line=new LinearLayout(this);line.setGravity(m.outgoing?Gravity.RIGHT:Gravity.LEFT);line.addView(bubble);LinearLayout.LayoutParams p=lp(-1,-2);p.bottomMargin=dp(7);msgs.addView(line,p);}
        LinearLayout compose=new LinearLayout(this);EditText input=field("پیام...");compose.addView(input,new LinearLayout.LayoutParams(0,dp(48),1));TextView send=text("ارسال",14,Color.WHITE,true);send.setGravity(17);send.setBackground(shape(red,red));compose.addView(send,lp(dp(65),dp(48)));send.setOnClickListener(v->{String message=input.getText().toString().trim();if(!message.isEmpty())sendInChat(message);});
        body.addView(compose);button(body,"＋ انتخاب و ذخیرهٔ پیوست روی این گوشی",()->pickFile());button(body,"🎙 ضبط یادداشت صوتی",()->recordVoice());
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
        String ip=db.getPeerIp(chatId),mac=db.getPeerBluetooth(chatId);
        if(!ip.isEmpty()){db.addMessage(chatId,message,true,null);lan.sendMessage(ip,db.getSetting("display_name","مصطفی"),message);open(chatId,chatTitle);return;}
        if(!mac.isEmpty()){sendBluetoothToSaved(message);return;}
        configurePeer(chatId,chatTitle);
        Toast.makeText(this,"اتصال مخاطب را یک‌بار ذخیره کن؛ سپس پیام را دوباره بفرست",Toast.LENGTH_LONG).show();
    }
    private void sendBluetoothToSaved(String message){
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQUEST_BT_CONNECT);return;}
        try{BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();BluetoothDevice d=a.getRemoteDevice(db.getPeerBluetooth(chatId));db.addMessage(chatId,message,true,null);bt.sendMessage(d,db.getSetting("display_name","مصطفی"),message);open(chatId,chatTitle);}
        catch(Exception e){Toast.makeText(this,"اتصال Bluetooth ذخیره‌شده در دسترس نیست",Toast.LENGTH_LONG).show();}
    }
    private void sendFileToSavedPeer(File file,String name){
        String ip=db.getPeerIp(chatId),mac=db.getPeerBluetooth(chatId);
        if(!ip.isEmpty()){lan.sendFile(ip,db.getSetting("display_name","مصطفی"),file,name);db.addMessage(chatId,"فایل: "+name,true,file.getAbsolutePath());open(chatId,chatTitle);return;}
        if(!mac.isEmpty()){
            try{if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQUEST_BT_CONNECT);return;}
                BluetoothDevice d=BluetoothAdapter.getDefaultAdapter().getRemoteDevice(mac);bt.sendFile(d,db.getSetting("display_name","مصطفی"),file,name);db.addMessage(chatId,"فایل: "+name,true,file.getAbsolutePath());open(chatId,chatTitle);return;
            }catch(Exception ignored){}
        }
        configurePeer(chatId,chatTitle);Toast.makeText(this,"اتصال مخاطب را ذخیره کن و دوباره فایل را انتخاب کن",Toast.LENGTH_LONG).show();
    }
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
                File dir=new File(getCacheDir(),"outgoing");if(!dir.exists())dir.mkdirs();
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
    private void openAttachment(String path){
        try{
            File file=new File(path);if(!file.exists()){Toast.makeText(this,"فایل در این گوشی پیدا نشد",Toast.LENGTH_LONG).show();return;}
            android.net.Uri uri=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".fileprovider",file);
            String type=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(android.webkit.MimeTypeMap.getFileExtensionFromUrl(file.getName()));
            Intent view=new Intent(Intent.ACTION_VIEW);view.setDataAndType(uri,type==null?"application/octet-stream":type);view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(view,"باز کردن فایل"));
        }catch(Exception e){Toast.makeText(this,"برنامه‌ای برای بازکردن این فایل پیدا نشد",Toast.LENGTH_LONG).show();}
    }
    private void recordVoice(){
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},7);return;}
        if(recorder!=null){try{recorder.stop();recorder.release();}catch(Exception ignored){}recorder=null;if(voiceFile!=null&&voiceFile.exists()){db.addMessage(chatId,"یادداشت صوتی ذخیره شد",true,voiceFile.getAbsolutePath());open(chatId,chatTitle);sendFileDialog(voiceFile,voiceFile.getName());}return;}
        try{File voiceDir=new File(getFilesDir(),"received");if(!voiceDir.exists())voiceDir.mkdirs();voiceFile=new File(voiceDir,"voice_"+System.currentTimeMillis()+".m4a");recorder=new MediaRecorder();recorder.setAudioSource(MediaRecorder.AudioSource.MIC);recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);recorder.setOutputFile(voiceFile.getAbsolutePath());recorder.prepare();recorder.start();Toast.makeText(this,"ضبط فعال است؛ دوباره دکمه را بزن تا ذخیره شود.",Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(this,"ضبط صدا شروع نشد.",0).show();recorder=null;}
    }
    private void settings(){inSettings=true;frame("تنظیمات و شخصی‌سازی");EditText title=field("نام برنامه");title.setText(db.getSetting("app_title","NEKROS PRIVATE"));body.addView(title,lp(-1,dp(48)));button(body,"ذخیره نام برنامه",()->{db.setSetting("app_title",title.getText().toString().trim().isEmpty()?"NEKROS PRIVATE":title.getText().toString().trim());settings();});
        EditText name=field("نامی که مخاطبان از تو می‌بینند");name.setText(db.getSetting("display_name","مصطفی"));body.addView(name,lp(-1,dp(48)));button(body,"ذخیره نام نمایشی",()->{db.setSetting("display_name",name.getText().toString());Toast.makeText(this,"نام نمایشی ذخیره شد",0).show();});
        button(body,"انتخاب لوگو از گالری گوشی",()->{Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT);pick.setType("image/*");pick.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(pick,PICK_LOGO);});\n        button(body,"ساخت میانبر با نام و لوگوی انتخابی روی صفحه گوشی",()->createBrandedShortcut());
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
            android.graphics.drawable.Icon icon=bitmap==null?android.graphics.drawable.Icon.createWithResource(this,android.R.drawable.sym_def_app_icon):android.graphics.drawable.Icon.createWithBitmap(bitmap);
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
