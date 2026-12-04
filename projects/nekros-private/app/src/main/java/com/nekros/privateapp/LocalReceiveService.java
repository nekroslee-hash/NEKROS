package com.nekros.privateapp;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.wifi.p2p.*;
import android.os.*;
import java.io.File;
import java.util.*;

public final class LocalReceiveService extends Service implements LanTransport.Listener {
    public static final String ACTION_INCOMING="com.nekros.privateapp.INCOMING";
    public static final String ACTION_OUTBOX_UPDATED="com.nekros.privateapp.OUTBOX_UPDATED";
    public static final String ACTION_DISCOVER="com.nekros.privateapp.P2P_DISCOVER";
    public static final String ACTION_CONNECT="com.nekros.privateapp.P2P_CONNECT";
    public static final String ACTION_PEERS="com.nekros.privateapp.P2P_PEERS";
    public static final String ACTION_PEER_FOUND="com.nekros.privateapp.P2P_PEER_FOUND";
    public static final String ACTION_STATUS="com.nekros.privateapp.P2P_STATUS";
    public static final String EXTRA_ADDRESS="device_address";
    public static final String EXTRA_HOST="peer_host";
    public static final String EXTRA_NAME="peer_name";
    private static final String CHANNEL="nekros_local_receive";
    private static final String MESSAGE_CHANNEL="nekros_messages";
    private LanTransport lan;
    private LocalStore db;
    private WifiP2pManager p2p;
    private WifiP2pManager.Channel channel;
    private BroadcastReceiver p2pReceiver;
    private P2pUdpDiscovery udp;
    private boolean receiverRegistered=false;

    @Override public void onCreate(){
        super.onCreate();db=new LocalStore(this);createChannel();
        Notification notification;
        if(Build.VERSION.SDK_INT>=26)notification=new Notification.Builder(this,CHANNEL)
            .setContentTitle("NEKROS PRIVATE").setContentText("دریافت و اتصال مستقیم آماده است")
            .setSmallIcon(android.R.drawable.stat_notify_sync_noanim).setOngoing(true).build();
        else notification=new Notification.Builder(this).setContentTitle("NEKROS PRIVATE")
            .setContentText("دریافت محلی فعال است").setSmallIcon(android.R.drawable.stat_notify_sync_noanim).setOngoing(true).build();
        startForeground(47822,notification);
        lan=new LanTransport(new File(getFilesDir(),"received"),this);lan.start();
        p2p=(WifiP2pManager)getSystemService(Context.WIFI_P2P_SERVICE);
        if(p2p!=null)channel=p2p.initialize(this,getMainLooper(),null);
        registerP2pReceiver();
        createReceiverGroup();
    }
    private void createChannel(){
        if(Build.VERSION.SDK_INT>=26){NotificationManager manager=getSystemService(NotificationManager.class);if(manager!=null){manager.createNotificationChannel(new NotificationChannel(CHANNEL,"دریافت محلی NEKROS",NotificationManager.IMPORTANCE_LOW));manager.createNotificationChannel(new NotificationChannel(MESSAGE_CHANNEL,"پیام‌های NEKROS",NotificationManager.IMPORTANCE_DEFAULT));}}
    }
    private void showIncomingNotification(String peer,String body,boolean file){
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED)return;
        Intent open=new Intent(this,MainActivity.class);open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pending=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0));
        String title=file?"فایل جدید از "+peer:"پیام جدید از "+peer;
        Notification.Builder builder=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,MESSAGE_CHANNEL):new Notification.Builder(this);
        Notification n=builder.setSmallIcon(android.R.drawable.stat_notify_chat).setContentTitle(title).setContentText(body==null||body.isEmpty()?(file?"یک فایل دریافت شد":"پیام جدید دریافت شد"):body).setAutoCancel(true).setContentIntent(pending).build();
        NotificationManager manager=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);if(manager!=null)manager.notify(peer.hashCode() ^ 0x4e4b0000,n);
    }
    private void createReceiverGroup(){
        if(p2p==null||channel==null||!hasP2pPermission())return;
        try{p2p.createGroup(channel,new WifiP2pManager.ActionListener(){
            public void onSuccess(){status("حالت دریافت مستقیم فعال شد؛ گوشی برای اتصال نزدیک آماده است");}
            public void onFailure(int reason){status("آماده‌سازی دریافت مستقیم انجام نشد ("+reason+")؛ جست‌وجو همچنان فعال است");discover();}
        });}catch(SecurityException e){status("مجوز Wi-Fi Direct لازم است");}
    }
    private boolean hasP2pPermission(){
        if(Build.VERSION.SDK_INT>=33)return checkSelfPermission("android.permission.NEARBY_WIFI_DEVICES")==PackageManager.PERMISSION_GRANTED;
        return checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;
    }
    private void registerP2pReceiver(){
        if(receiverRegistered||p2p==null)return;
        p2pReceiver=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){
            String a=i.getAction();
            if(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION.equals(a)) requestPeers();
            else if(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION.equals(a)) requestConnection();
            else if(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION.equals(a)){
                int state=i.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE,WifiP2pManager.WIFI_P2P_STATE_DISABLED);
                status(state==WifiP2pManager.WIFI_P2P_STATE_ENABLED?"Wi-Fi Direct آماده است":"Wi-Fi Direct خاموش است؛ Wi-Fi را روشن کن");
            }
        }};
        IntentFilter filter=new IntentFilter();
        filter.addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION);
        filter.addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION);
        filter.addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION);
        filter.addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(p2pReceiver,filter,Context.RECEIVER_EXPORTED);else registerReceiver(p2pReceiver,filter);
        receiverRegistered=true;
    }
    private void searchForPeers(){
        if(p2p==null||channel==null||!hasP2pPermission()){status("مجوز Wi-Fi Direct لازم است");return;}
        try{p2p.removeGroup(channel,new WifiP2pManager.ActionListener(){
            public void onSuccess(){discover();}
            public void onFailure(int reason){discover();}
        });}catch(SecurityException e){status("مجوز Wi-Fi Direct لازم است");}
    }
    private void discover(){
        if(p2p==null||channel==null||!hasP2pPermission())return;
        try{p2p.discoverPeers(channel,new WifiP2pManager.ActionListener(){
            public void onSuccess(){status("در حال جست‌وجوی گوشی‌های نزدیک با Wi-Fi Direct…");}
            public void onFailure(int reason){status("جست‌وجوی Wi-Fi Direct ناموفق شد؛ Wi-Fi و مجوزها را بررسی کن ("+reason+")");}
        });}catch(SecurityException e){status("مجوز دستگاه‌های نزدیک لازم است");}
    }
    private void requestPeers(){
        if(p2p==null||channel==null||!hasP2pPermission())return;
        try{p2p.requestPeers(channel,peers->{
            ArrayList<String> names=new ArrayList<>(),addresses=new ArrayList<>();
            for(WifiP2pDevice d:peers.getDeviceList()){
                if(d.deviceAddress==null)continue;
                names.add(d.deviceName==null||d.deviceName.isEmpty()?"گوشی نزدیک":d.deviceName);
                addresses.add(d.deviceAddress);
            }
            Intent out=new Intent(ACTION_PEERS);out.setPackage(getPackageName());
            out.putStringArrayListExtra("names",names);out.putStringArrayListExtra("addresses",addresses);sendBroadcast(out);
        });}catch(SecurityException ignored){}
    }
    private void connect(String address){
        if(p2p==null||channel==null||!hasP2pPermission()||address==null)return;
        WifiP2pConfig config=new WifiP2pConfig();config.deviceAddress=address;config.groupOwnerIntent=0;
        try{p2p.connect(channel,config,new WifiP2pManager.ActionListener(){
            public void onSuccess(){status("درخواست اتصال مستقیم ارسال شد…");}
            public void onFailure(int reason){status("اتصال مستقیم برقرار نشد ("+reason+")");}
        });}catch(SecurityException e){status("مجوز Wi-Fi Direct لازم است");}
    }
    private void requestConnection(){
        if(p2p==null||channel==null||!hasP2pPermission())return;
        try{p2p.requestConnectionInfo(channel,info->{
            if(info!=null&&info.groupFormed&&info.groupOwnerAddress!=null){
                if(udp==null){udp=new P2pUdpDiscovery(db.getSetting("display_name","NEKROS"),(name,host)->{
                    Intent out=new Intent(ACTION_PEER_FOUND);out.setPackage(getPackageName());
                    out.putExtra(EXTRA_NAME,name);out.putExtra(EXTRA_HOST,host);sendBroadcast(out);
                });udp.start();}
                Intent out=new Intent(ACTION_STATUS);out.setPackage(getPackageName());
                out.putExtra("status","اتصال مستقیم برقرار شد؛ در حال شناسایی مسیر ارسال…");sendBroadcast(out);
            }else if(udp!=null){udp.stop();udp=null;}
        });}catch(SecurityException ignored){}
    }
    private void status(String value){Intent out=new Intent(ACTION_STATUS);out.setPackage(getPackageName());out.putExtra("status",value);sendBroadcast(out);}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null){String action=intent.getAction();
            if(ACTION_DISCOVER.equals(action))searchForPeers();
            else if(ACTION_CONNECT.equals(action))connect(intent.getStringExtra(EXTRA_ADDRESS));
        }
        return START_STICKY;
    }
    @Override public void onMessage(String peer,String message){
        long id=db.ensureChat(peer);db.setPeerAlias(id,peer);db.addMessage(id,message,false,null);showIncomingNotification(peer,message,false);
        Intent event=new Intent(ACTION_INCOMING);event.setPackage(getPackageName());event.putExtra("peer",peer);sendBroadcast(event);
    }
    @Override public void onFile(String peer,File file){
        ReceivedFileStore.saveToDownloads(this,file);
        long id=db.ensureChat(peer);db.setPeerAlias(id,peer);db.addMessage(id,"فایل دریافت شد",false,file.getAbsolutePath());showIncomingNotification(peer,file.getName(),true);
        Intent event=new Intent(ACTION_INCOMING);event.setPackage(getPackageName());event.putExtra("peer",peer);sendBroadcast(event);
    }
    @Override public void onState(String state){status(state);}
    @Override public void onDestroy(){
        if(lan!=null)lan.stop();if(udp!=null)udp.stop();
        if(receiverRegistered&&p2pReceiver!=null){try{unregisterReceiver(p2pReceiver);}catch(Exception ignored){}}
        if(db!=null)db.close();super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}