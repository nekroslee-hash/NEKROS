package com.nekros.privateapp;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

public class LanTransport {
    public interface Listener { void onMessage(String peer,String body); void onState(String state); }
    private static final int PORT=47821;
    private final ExecutorService pool=Executors.newCachedThreadPool();
    private final Handler main=new Handler(Looper.getMainLooper());
    private volatile boolean running=false;
    private ServerSocket server;
    private final Listener listener;
    public LanTransport(Listener l){listener=l;}
    public void start(){
        if(running)return;running=true;
        pool.execute(()->{try{
            server=new ServerSocket(PORT);
            while(running){Socket s=server.accept();pool.execute(()->receive(s));}
        }catch(Exception e){if(running)main.post(()->listener.onState("سرور محلی متوقف شد: "+e.getMessage()));}});
        main.post(()->listener.onState("دریافت محلی فعال • درگاه "+PORT));
    }
    private void receive(Socket s){
        try(Socket socket=s;BufferedReader r=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.UTF_8))){
            String peer=r.readLine();String body=r.readLine();
            if(peer!=null&&body!=null)main.post(()->listener.onMessage(peer,body));
        }catch(Exception e){main.post(()->listener.onState("خطا در دریافت پیام"));}
    }
    public void send(String host,String peer,String body){
        pool.execute(()->{try(Socket s=new Socket()){s.connect(new InetSocketAddress(host,PORT),5000);PrintWriter w=new PrintWriter(new OutputStreamWriter(s.getOutputStream(),StandardCharsets.UTF_8),true);w.println(peer.replace("\n"," "));w.println(body.replace("\n"," "));main.post(()->listener.onState("پیام از طریق شبکهٔ محلی ارسال شد"));}
        catch(Exception e){main.post(()->listener.onState("ارسال ناموفق؛ IP و اتصال محلی را بررسی کن"));}});
    }
    public void stop(){running=false;try{if(server!=null)server.close();}catch(Exception ignored){}pool.shutdownNow();}
}