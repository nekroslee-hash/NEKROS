package com.nekros.privateapp;

import android.content.Context;
import android.content.Intent;
import androidx.annotation.NonNull;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import androidx.work.ExistingWorkPolicy;
import java.io.File;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.TimeUnit;

public final class OutboxWorker extends Worker {
    public OutboxWorker(@NonNull Context context,@NonNull WorkerParameters params){super(context,params);}
    @NonNull @Override public Result doWork(){
        LocalStore db=new LocalStore(getApplicationContext());
        try{
            while(true){
                List<LocalStore.Outgoing> pending=db.getPendingOutgoing();
                if(pending.isEmpty())return Result.success();
                for(LocalStore.Outgoing item:pending){
                    try(Socket socket=new Socket()){
                        socket.connect(new InetSocketAddress(item.ip,47821),5000);
                        socket.setSoTimeout(120000);
                        if(item.attachment!=null&&!item.attachment.isEmpty()){
                            File file=new File(item.attachment);if(!file.exists())throw new java.io.IOException("فایل صف ارسال پیدا نشد");
                            TransferProtocol.sendFile(socket.getOutputStream(),item.displayName,file,item.fileName);
                        }else{
                            TransferProtocol.sendMessage(socket.getOutputStream(),item.displayName,item.body);
                        }
                        db.markOutgoingSent(item.id);
                        Intent updated=new Intent(LocalReceiveService.ACTION_OUTBOX_UPDATED);
                        updated.setPackage(getApplicationContext().getPackageName());
                        updated.putExtra("chat_id",item.chatId);
                        getApplicationContext().sendBroadcast(updated);
                    }catch(Exception e){return Result.retry();}
                }
            }
        }finally{db.close();}
    }
    public static void schedule(Context context){
        // Wi-Fi Direct is a local peer-to-peer network and may not be reported as
        // NetworkType.CONNECTED. Do not gate the outbox on internet connectivity.
        OneTimeWorkRequest request=new OneTimeWorkRequest.Builder(OutboxWorker.class)
            .setBackoffCriteria(androidx.work.BackoffPolicy.LINEAR,15,TimeUnit.SECONDS).build();
        WorkManager.getInstance(context.getApplicationContext()).enqueueUniqueWork("nekros-private-outbox",ExistingWorkPolicy.APPEND_OR_REPLACE,request);
    }
}
