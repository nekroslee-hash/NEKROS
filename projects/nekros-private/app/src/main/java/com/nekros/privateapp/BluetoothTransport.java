package com.nekros.privateapp;

import android.bluetooth.*;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.util.UUID;
import java.util.concurrent.*;

public class BluetoothTransport {
    public interface Listener { void onMessage(String peer,String body); void onState(String state); }
    private static final UUID SERVICE=UUID.fromString("8c2f4d20-5f7a-4c2a-9e8b-2d3a6b7c9011");
    private final Listener listener;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService pool=Executors.newCachedThreadPool();
    private volatile boolean running=false;
    private BluetoothServerSocket server;
    public BluetoothTransport(Listener l){listener=l;}
    public void start(){
        if(running)return;
        try{
            BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();
            if(a==null||!a.isEnabled()){main.post(()->listener.onState("بلوتوث خاموش است"));return;}
            running=true;
            server=a.listenUsingRfcommWithServiceRecord("NEKROS PRIVATE",SERVICE);
            pool.execute(()->{
                while(running){
                    try{BluetoothSocket s=server.accept();pool.execute(()->receive(s));}
                    catch(Exception e){if(running)main.post(()->listener.onState("پذیرش بلوتوث متوقف شد"));}
                }
            });
            main.post(()->listener.onState("دریافت پیام بلوتوث فعال شد"));
        }catch(SecurityException e){running=false;main.post(()->listener.onState("مجوز بلوتوث لازم است"));}
        catch(Exception e){running=false;main.post(()->listener.onState("راه‌اندازی بلوتوث ناموفق بود"));}
    }
    private void receive(BluetoothSocket s){
        try(BluetoothSocket socket=s;DataInputStream in=new DataInputStream(socket.getInputStream())){
            String peer=in.readUTF(),body=in.readUTF();
            main.post(()->listener.onMessage(peer,body));
        }catch(Exception e){main.post(()->listener.onState("دریافت بلوتوث ناموفق بود"));}
    }
    public void send(BluetoothDevice device,String peer,String body){
        pool.execute(()->{
            try(BluetoothSocket socket=device.createRfcommSocketToServiceRecord(SERVICE)){
                socket.connect();
                DataOutputStream out=new DataOutputStream(socket.getOutputStream());
                out.writeUTF(peer);out.writeUTF(body);out.flush();
                main.post(()->listener.onState("پیام با Bluetooth ارسال شد"));
            }catch(SecurityException e){main.post(()->listener.onState("مجوز بلوتوث لازم است"));}
            catch(Exception e){main.post(()->listener.onState("ارسال بلوتوث ناموفق؛ Pair بودن و بازبودن برنامهٔ مقصد را بررسی کن"));}
        });
    }
    public void stop(){
        running=false;
        try{if(server!=null)server.close();}catch(Exception ignored){}
        pool.shutdownNow();
    }
}