package com.nekros.privateapp;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.widget.FrameLayout;
import androidx.core.content.ContextCompat;
import org.json.JSONObject;
import org.webrtc.*;
import java.util.*;

public final class CallActivity extends Activity {
    private String host, peer, mode, incomingSdp;
    private boolean videoCall, started=false, remoteDescriptionSet=false, ended=false, localDescriptionSent=false;
    private TextView status;
    private FrameLayout videoBox;
    private SurfaceViewRenderer localView, remoteView;
    private EglBase egl;
    private PeerConnectionFactory factory;
    private PeerConnection connection;
    private VideoCapturer capturer;
    private VideoSource videoSource;
    private AudioSource audioSource;
    private final List<IceCandidate> pendingIce = new ArrayList<>();
    private BroadcastReceiver signals;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        host=getIntent().getStringExtra("host");
        peer=getIntent().getStringExtra("peer");
        mode=getIntent().getStringExtra("mode");
        incomingSdp=getIntent().getStringExtra("sdp");
        videoCall=getIntent().getBooleanExtra("video",false);
        if(host==null || host.trim().isEmpty()){finish();return;}
        if(peer==null)peer="مخاطب";
        buildUi();
        IntentFilter f=new IntentFilter(CallSignalServer.ACTION_SIGNAL);
        signals=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){handleSignal(i.getStringExtra("signal"));}};
        if(Build.VERSION.SDK_INT>=33)registerReceiver(signals,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(signals,f);
        if("incoming".equals(mode)) status.setText(videoCall?"تماس تصویری ورودی":"تماس صوتی ورودی");
        else beginAfterPermission();
    }

    private void buildUi(){
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Color.rgb(12,16,22));
        videoBox=new FrameLayout(this);root.addView(videoBox,new FrameLayout.LayoutParams(-1,-1));
        if(videoCall){
            remoteView=new SurfaceViewRenderer(this);remoteView.setZOrderMediaOverlay(false);
            videoBox.addView(remoteView,new FrameLayout.LayoutParams(-1,-1));
            localView=new SurfaceViewRenderer(this);FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(112),dp(160),Gravity.TOP|Gravity.RIGHT);lp.setMargins(dp(12),dp(20),dp(12),0);videoBox.addView(localView,lp);
        }
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(1);panel.setGravity(Gravity.CENTER);panel.setPadding(dp(18),dp(18),dp(18),dp(26));
        panel.setBackgroundColor(0x99000000);
        TextView name=new TextView(this);name.setText(peer);name.setTextColor(Color.WHITE);name.setTextSize(25);name.setGravity(Gravity.CENTER);panel.addView(name);
        status=new TextView(this);status.setTextColor(Color.WHITE);status.setTextSize(15);status.setGravity(Gravity.CENTER);status.setText("در حال آماده‌سازی تماس…");LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2);sp.topMargin=dp(10);sp.bottomMargin=dp(20);panel.addView(status,sp);
        LinearLayout buttons=new LinearLayout(this);buttons.setGravity(Gravity.CENTER);
        if("incoming".equals(mode)){
            addButton(buttons,"رد تماس",0xFFB3261E,()->reject());
            addButton(buttons,"پاسخ",0xFF008F70,()->beginAfterPermission());
        }else{
            addButton(buttons,"قطع تماس",0xFFB3261E,()->hangup());
            if(videoCall)addButton(buttons,"تعویض دوربین",0xFF455A64,()->switchCamera());
        }
        panel.addView(buttons);
        FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);root.addView(panel,pp);
        setContentView(root);
    }
    private void addButton(LinearLayout row,String label,int color,Runnable action){
        Button b=new Button(this);b.setText(label);b.setTextColor(Color.WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(52),1);p.setMargins(dp(5),0,dp(5),0);row.addView(b,p);b.setOnClickListener(v->action.run());
    }
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private void beginAfterPermission(){
        ArrayList<String> needed=new ArrayList<>();
        if(ContextCompat.checkSelfPermission(this,Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.RECORD_AUDIO);
        if(videoCall&&ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.CAMERA);
        if(!needed.isEmpty()){requestPermissions(needed.toArray(new String[0]),70);return;}
        if(started)return;started=true;
        try{initializeRtc();if("incoming".equals(mode))acceptOffer();else createOffer();}
        catch(Exception e){status.setText("راه‌اندازی تماس ناموفق: "+e.getMessage());started=false;}
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==70){for(int r:results)if(r!=PackageManager.PERMISSION_GRANTED){status.setText("مجوز میکروفون و دوربین لازم است");return;}beginAfterPermission();}
    }
    private void initializeRtc(){
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(this).createInitializationOptions());
        egl=EglBase.create();
        factory=PeerConnectionFactory.builder()
            .setVideoEncoderFactory(new DefaultVideoEncoderFactory(egl.getEglBaseContext(),true,true))
            .setVideoDecoderFactory(new DefaultVideoDecoderFactory(egl.getEglBaseContext())).createPeerConnectionFactory();
        if(videoCall){
            remoteView.init(egl.getEglBaseContext(),null);remoteView.setEnableHardwareScaler(true);
            localView.init(egl.getEglBaseContext(),null);localView.setEnableHardwareScaler(true);
        }
        PeerConnection.RTCConfiguration config=new PeerConnection.RTCConfiguration(new ArrayList<>());
        config.sdpSemantics=PeerConnection.SdpSemantics.UNIFIED_PLAN;
        config.bundlePolicy=PeerConnection.BundlePolicy.MAXBUNDLE;
        connection=factory.createPeerConnection(config,new PeerConnection.Observer(){
            public void onSignalingChange(PeerConnection.SignalingState s){}
            public void onIceConnectionChange(PeerConnection.IceConnectionState s){runOnUiThread(()->{if(status!=null)status.setText(s==PeerConnection.IceConnectionState.CONNECTED?"تماس برقرار است":s==PeerConnection.IceConnectionState.FAILED?"ارتباط رسانه برقرار نشد":s.toString());if(s==PeerConnection.IceConnectionState.FAILED)hangup();});}
            public void onIceConnectionReceivingChange(boolean b){}
            public void onIceGatheringChange(PeerConnection.IceGatheringState s){if(s==PeerConnection.IceGatheringState.COMPLETE)publishLocalDescription();}
            public void onIceCandidate(IceCandidate c){}
            public void onIceCandidatesRemoved(IceCandidate[] c){}
            public void onAddStream(MediaStream stream){if(videoCall&&!stream.videoTracks.isEmpty())runOnUiThread(()->stream.videoTracks.get(0).addSink(remoteView));}
            public void onRemoveStream(MediaStream stream){}
            public void onDataChannel(DataChannel dc){}
            public void onRenegotiationNeeded(){}
            public void onAddTrack(RtpReceiver receiver,MediaStream[] streams){if(videoCall&&receiver.track() instanceof VideoTrack){VideoTrack track=(VideoTrack)receiver.track();runOnUiThread(()->track.addSink(remoteView));}}
        });
        if(connection==null)throw new IllegalStateException("ساخت اتصال WebRTC ناموفق بود");
        audioSource=factory.createAudioSource(new MediaConstraints());
        AudioTrack audio=factory.createAudioTrack("nekros_audio",audioSource);connection.addTrack(audio);
        if(videoCall){
            videoSource=factory.createVideoSource(false);
            capturer=createCapturer();
            if(capturer==null)throw new IllegalStateException("دوربین در دسترس نیست");
            SurfaceTextureHelper helper=SurfaceTextureHelper.create("NEKROS-Camera",egl.getEglBaseContext());
            capturer.initialize(helper,this,videoSource.getCapturerObserver());
            capturer.startCapture(640,480,20);
            VideoTrack track=factory.createVideoTrack("nekros_video",videoSource);track.addSink(localView);connection.addTrack(track);
        }
    }
    private VideoCapturer createCapturer(){
        CameraEnumerator e=new Camera2Enumerator(this);
        for(String name:e.getDeviceNames())if(e.isFrontFacing(name)){VideoCapturer c=e.createCapturer(name,null);if(c!=null)return c;}
        for(String name:e.getDeviceNames()){VideoCapturer c=e.createCapturer(name,null);if(c!=null)return c;}
        return null;
    }
    private void createOffer(){
        status.setText("در حال تماس گرفتن…");
        connection.createOffer(new SimpleSdp(){@Override public void onCreateSuccess(SessionDescription s){
            connection.setLocalDescription(new SimpleSdp(){@Override public void onSetSuccess(){status.setText("در حال آماده‌سازی ارتباط امن…");}},s);
        }},new MediaConstraints());
    }
    private void acceptOffer(){
        if(incomingSdp==null||incomingSdp.isEmpty()){status.setText("اطلاعات تماس ناقص است");return;}
        connection.setRemoteDescription(new SimpleSdp(){@Override public void onSetSuccess(){remoteDescriptionSet=true;flushIce();connection.createAnswer(new SimpleSdp(){@Override public void onCreateSuccess(SessionDescription s){connection.setLocalDescription(new SimpleSdp(){@Override public void onSetSuccess(){status.setText("در حال آماده‌سازی ارتباط رسانه…");}},s);}},new MediaConstraints());}},new SessionDescription(SessionDescription.Type.OFFER,incomingSdp));
    }
    private void publishLocalDescription(){
        if(localDescriptionSent||connection==null||connection.getLocalDescription()==null)return;
        localDescriptionSent=true;
        boolean answer="incoming".equals(mode);
        JSONObject j=base(answer?"answer":"offer");
        try{j.put("sdp",connection.getLocalDescription().description);j.put("video",videoCall);}catch(Exception ignored){}
        send(j);
        runOnUiThread(()->{if(status!=null)status.setText("در انتظار اتصال مخاطب…");});
    }
    private abstract static class SimpleSdp implements SdpObserver{
        public void onCreateSuccess(SessionDescription s){} public void onSetSuccess(){}
        public void onCreateFailure(String e){} public void onSetFailure(String e){android.util.Log.e("NEKROS_CALL",e);}
    }
    private JSONObject base(String type){JSONObject j=new JSONObject();try{j.put("type",type);j.put("peer",getMyName());}catch(Exception ignored){}return j;}
    private String getMyName(){return getSharedPreferences("nekros_call",MODE_PRIVATE).getString("name","NEKROS");}
    private void send(JSONObject j){new Thread(()->{try{CallSignalServer.send(host,j);}catch(Exception e){runOnUiThread(()->{if(status!=null)status.setText("ارسال سیگنال تماس ناموفق بود");});}}).start();}
    private void handleSignal(String raw){
        if(raw==null||connection==null)return;
        try{JSONObject j=new JSONObject(raw);String type=j.optString("type");
            if("answer".equals(type)){connection.setRemoteDescription(new SimpleSdp(){@Override public void onSetSuccess(){remoteDescriptionSet=true;flushIce();}},new SessionDescription(SessionDescription.Type.ANSWER,j.getString("sdp")));}
            else if("candidate".equals(type)){IceCandidate c=new IceCandidate(j.optString("mid"),j.optInt("mline"),j.optString("candidate"));if(remoteDescriptionSet)connection.addIceCandidate(c);else pendingIce.add(c);}
            else if("hangup".equals(type)||"reject".equals(type)){ended=true;status.setText("تماس پایان یافت");finish();}
        }catch(Exception e){android.util.Log.w("NEKROS_CALL","Bad signal",e);}
    }
    private void flushIce(){for(IceCandidate c:pendingIce)connection.addIceCandidate(c);pendingIce.clear();}
    private void switchCamera(){if(capturer instanceof CameraVideoCapturer)((CameraVideoCapturer)capturer).switchCamera(null);}
    private void reject(){JSONObject j=base("reject");send(j);ended=true;finish();}
    private void hangup(){if(ended)return;ended=true;send(base("hangup"));finish();}
    @Override public void onBackPressed(){hangup();}
    @Override protected void onDestroy(){
        if(signals!=null)try{unregisterReceiver(signals);}catch(Exception ignored){}
        if(capturer!=null){try{capturer.stopCapture();}catch(Exception ignored){}capturer.dispose();}
        if(connection!=null)connection.close();
        if(audioSource!=null)audioSource.dispose();if(videoSource!=null)videoSource.dispose();
        if(factory!=null)factory.dispose();
        if(localView!=null)localView.release();if(remoteView!=null)remoteView.release();
        if(egl!=null)egl.release();
        super.onDestroy();
    }
}
