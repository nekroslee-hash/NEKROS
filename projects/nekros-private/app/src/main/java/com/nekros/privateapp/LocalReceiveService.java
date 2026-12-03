package com.nekros.privateapp;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.os.IBinder;
import java.io.File;

public final class LocalReceiveService extends Service implements LanTransport.Listener {
    public static final String ACTION_INCOMING="com.nekros.privateapp.INCOMING";
    private static final String CHANNEL="nekros_local_receive";
    private LanTransport lan;
    private LocalStore db;
    private NearbyDiscovery discovery;
    @Override public void onCreate(){
        super.onCreate();db=new LocalStore(this);createChannel();
        Notification notification;
        if(Build.VERSION.SDK_INT>=26)notification=new Notification.Builder(this,CHANNEL)
            .setContentTitle("NEKROS PRIVATE")
            .setContentText("دریافت پیام و فایل در شبکهٔ محلی فعال است")
            .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
            .setOngoing(true).build();
        else notification=new Notification.Builder(this)
            .setContentTitle("NEKROS PRIVATE")
            .setContentText("دریافت محلی فعال است")
            .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
            .setOngoing(true).build();
        startForeground(47822,notification);
        lan=new LanTransport(new File(getFilesDir(),"received"),this);lan.start();
        discovery=new NearbyDiscovery(this,db.getSetting("display_name","کاربر"),peer->{});discovery.start();
    }
    private void createChannel(){
        if(Build.VERSION.SDK_INT>=26){NotificationManager manager=getSystemService(NotificationManager.class);if(manager!=null)manager.createNotificationChannel(new NotificationChannel(CHANNEL,"دریافت محلی NEKROS",NotificationManager.IMPORTANCE_LOW));}
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){return START_STICKY;}
    @Override public void onMessage(String peer,String message){
        long id=db.ensureChat(peer);db.addMessage(id,message,false,null);
        Intent event=new Intent(ACTION_INCOMING);event.setPackage(getPackageName());event.putExtra("peer",peer);sendBroadcast(event);
    }
    @Override public void onFile(String peer,File file){
        long id=db.ensureChat(peer);db.addMessage(id,"فایل دریافت شد",false,file.getAbsolutePath());
        Intent event=new Intent(ACTION_INCOMING);event.setPackage(getPackageName());event.putExtra("peer",peer);sendBroadcast(event);
    }
    @Override public void onState(String state){}
    @Override public void onDestroy(){if(lan!=null)lan.stop();if(discovery!=null)discovery.stop();if(db!=null)db.close();super.onDestroy();}
    @Override public IBinder onBind(Intent intent){return null;}
}
