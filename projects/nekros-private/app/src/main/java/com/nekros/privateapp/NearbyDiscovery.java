package com.nekros.privateapp;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import java.net.InetAddress;
import java.util.UUID;

public final class NearbyDiscovery {
    public static final class Peer {
        public final String name;
        public final String host;
        public final int port;
        Peer(String name,String host,int port){this.name=name;this.host=host;this.port=port;}
    }
    public interface Listener { void onPeer(Peer peer); }
    private final NsdManager nsd;
    private final WifiManager wifi;
    private final Listener listener;
    private final String displayName;
    private final String serviceName="NEKROS-"+UUID.randomUUID().toString().substring(0,8);
    private WifiManager.MulticastLock multicastLock;
    private NsdManager.RegistrationListener registration;
    private NsdManager.DiscoveryListener discovery;
    private boolean started=false;

    public NearbyDiscovery(Context context,String displayName,Listener listener){
        this.nsd=(NsdManager)context.getSystemService(Context.NSD_SERVICE);
        this.wifi=(WifiManager)context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        this.displayName=displayName==null||displayName.trim().isEmpty()?"NEKROS user":displayName.trim();
        this.listener=listener;
    }
    public synchronized void start(){
        if(started||nsd==null)return;started=true;
        try{
            if(wifi!=null){multicastLock=wifi.createMulticastLock("nekros-private-discovery");multicastLock.setReferenceCounted(false);multicastLock.acquire();}
            NsdServiceInfo local=new NsdServiceInfo();local.setServiceName(serviceName);local.setServiceType("_nekros._tcp.");local.setPort(47821);local.setAttribute("display",displayName);
            registration=new NsdManager.RegistrationListener(){
                public void onServiceRegistered(NsdServiceInfo info){}
                public void onRegistrationFailed(NsdServiceInfo info,int error){ }
                public void onServiceUnregistered(NsdServiceInfo info){}
                public void onUnregistrationFailed(NsdServiceInfo info,int error){}
            };
            nsd.registerService(local,NsdManager.PROTOCOL_DNS_SD,registration);
            discovery=new NsdManager.DiscoveryListener(){
                public void onDiscoveryStarted(String type){}
                public void onServiceFound(NsdServiceInfo service){
                    if(!"_nekros._tcp.".equals(service.getServiceType())||service.getServiceName().equals(serviceName))return;
                    try{nsd.resolveService(service,new NsdManager.ResolveListener(){
                        public void onResolveFailed(NsdServiceInfo info,int error){}
                        public void onServiceResolved(NsdServiceInfo info){
                            InetAddress address=info.getHost();if(address==null)return;
                            String name=info.getAttributes().get("display")==null?info.getServiceName().replace("NEKROS-",""):new String(info.getAttributes().get("display"));
                            listener.onPeer(new Peer(name,address.getHostAddress(),info.getPort()));
                        }
                    });}catch(Exception ignored){}
                }
                public void onServiceLost(NsdServiceInfo service){}
                public void onDiscoveryStopped(String type){}
                public void onStartDiscoveryFailed(String type,int error){stop();}
                public void onStopDiscoveryFailed(String type,int error){stop();}
            };
            nsd.discoverServices("_nekros._tcp.",NsdManager.PROTOCOL_DNS_SD,discovery);
        }catch(Exception e){stop();}
    }
    public synchronized void stop(){
        if(!started)return;started=false;
        try{if(discovery!=null)nsd.stopServiceDiscovery(discovery);}catch(Exception ignored){}
        try{if(registration!=null)nsd.unregisterService(registration);}catch(Exception ignored){}
        try{if(multicastLock!=null&&multicastLock.isHeld())multicastLock.release();}catch(Exception ignored){}
        discovery=null;registration=null;multicastLock=null;
    }
}
