package com.nekros.privateapp;

import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class P2pUdpDiscovery {
    public interface Listener { void onPeer(String name,String host); }
    private static final int PORT=47823;
    private final String name;
    private final String deviceId=UUID.randomUUID().toString();
    private final Listener listener;
    private final AtomicBoolean running=new AtomicBoolean(false);
    private final Set<String> seenPeers=Collections.synchronizedSet(new HashSet<>());
    private DatagramSocket socket;
    private Thread thread;
    public P2pUdpDiscovery(String name,Listener listener){this.name=name==null?"NEKROS":name.replace("|"," ").replace("\n"," ");this.listener=listener;}
    public synchronized void start(){
        if(!running.compareAndSet(false,true))return;
        thread=new Thread(()->{
            try{
                socket=new DatagramSocket(null);socket.setReuseAddress(true);socket.bind(new InetSocketAddress(PORT));socket.setBroadcast(true);socket.setSoTimeout(1200);
                byte[] buffer=new byte[512];long last=0;
                while(running.get()){
                    long now=System.currentTimeMillis();
                    if(now-last>1800){sendBeacons();last=now;}
                    try{
                        DatagramPacket packet=new DatagramPacket(buffer,buffer.length);socket.receive(packet);
                        String data=new String(packet.getData(),packet.getOffset(),packet.getLength(),StandardCharsets.UTF_8);
                        if(data.startsWith("NEKROS-P2P|")){
                            String[] parts=data.split("\\|",3);
                            if(parts.length>=3&&!deviceId.equals(parts[1])&&!packet.getAddress().isLoopbackAddress()){
                                String host=packet.getAddress().getHostAddress();
                                if(seenPeers.add(host))listener.onPeer(parts[2],host);
                            }
                        }
                    }catch(SocketTimeoutException ignored){}
                }
            }catch(Exception ignored){}finally{if(socket!=null)socket.close();running.set(false);}
        },"nekros-p2p-udp");thread.setDaemon(true);thread.start();
    }
    private void sendBeacons(){
        try{
            Enumeration<NetworkInterface> all=NetworkInterface.getNetworkInterfaces();
            while(all.hasMoreElements()){
                NetworkInterface ni=all.nextElement();
                try{
                    if(!ni.isUp()||ni.isLoopback()||!ni.getName().startsWith("p2p"))continue;
                    for(InterfaceAddress ia:ni.getInterfaceAddresses()){
                        InetAddress b=ia.getBroadcast();if(b==null)continue;
                        byte[] bytes=("NEKROS-P2P|"+deviceId+"|"+name).getBytes(StandardCharsets.UTF_8);
                        socket.send(new DatagramPacket(bytes,bytes.length,b,PORT));
                    }
                }catch(Exception ignored){}
            }
        }catch(Exception ignored){}
    }
    public synchronized void stop(){running.set(false);if(socket!=null)socket.close();if(thread!=null)thread.interrupt();socket=null;thread=null;}
}