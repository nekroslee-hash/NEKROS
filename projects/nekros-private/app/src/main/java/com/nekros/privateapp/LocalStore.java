package com.nekros.privateapp;

import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import java.util.*;

public class LocalStore extends SQLiteOpenHelper {
    public static class Chat { public long id; public String title,lastMessage; public boolean group; }
    public static class Message { public long id,chatId,createdAt; public String body,attachment; public boolean outgoing; }
    public LocalStore(Context c){ super(c,"nekros_private_local.db",null,3); }
    @Override public void onCreate(SQLiteDatabase d){
        d.execSQL("CREATE TABLE chats (_id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT NOT NULL,is_group INTEGER NOT NULL DEFAULT 0,updated_at INTEGER NOT NULL DEFAULT 0)");
        d.execSQL("CREATE TABLE messages (_id INTEGER PRIMARY KEY AUTOINCREMENT,chat_id INTEGER NOT NULL,body TEXT NOT NULL,created_at INTEGER NOT NULL,outgoing INTEGER NOT NULL,attachment TEXT)");
        d.execSQL("CREATE TABLE settings (key TEXT PRIMARY KEY,value TEXT NOT NULL)");
        d.execSQL("CREATE TABLE outbox (_id INTEGER PRIMARY KEY AUTOINCREMENT,chat_id INTEGER NOT NULL,peer_ip TEXT NOT NULL,peer_name TEXT NOT NULL,display_name TEXT NOT NULL,body TEXT,attachment_path TEXT,display_file_name TEXT,created_at INTEGER NOT NULL)");
        d.execSQL("INSERT INTO settings(key,value) VALUES('display_name','کاربر NEKROS')");
    }
    @Override public void onUpgrade(SQLiteDatabase d,int oldV,int newV){
        if(oldV<2){ try{d.execSQL("ALTER TABLE messages ADD COLUMN attachment TEXT");}catch(Exception ignored){} }
        if(oldV<3){d.execSQL("CREATE TABLE IF NOT EXISTS outbox (_id INTEGER PRIMARY KEY AUTOINCREMENT,chat_id INTEGER NOT NULL,peer_ip TEXT NOT NULL,peer_name TEXT NOT NULL,display_name TEXT NOT NULL,body TEXT,attachment_path TEXT,display_file_name TEXT,created_at INTEGER NOT NULL)");}
    }
    public long createChat(String title,boolean group){
        ContentValues v=new ContentValues();v.put("title",title);v.put("is_group",group?1:0);v.put("updated_at",System.currentTimeMillis());
        return getWritableDatabase().insert("chats",null,v);
    }
    public long ensureChat(String title){
        try(Cursor c=getReadableDatabase().rawQuery("SELECT _id FROM chats WHERE title=? LIMIT 1",new String[]{title})){if(c.moveToFirst())return c.getLong(0);}
        return createChat(title,false);
    }
    public void renameChat(long id,String title){ContentValues v=new ContentValues();v.put("title",title);getWritableDatabase().update("chats",v,"_id=?",new String[]{String.valueOf(id)});}
    public void deleteMessage(long messageId){getWritableDatabase().delete("messages","_id=?",new String[]{String.valueOf(messageId)});}
    public void deleteChat(long chatId){SQLiteDatabase d=getWritableDatabase();d.delete("messages","chat_id=?",new String[]{String.valueOf(chatId)});d.delete("outbox","chat_id=?",new String[]{String.valueOf(chatId)});d.delete("chats","_id=?",new String[]{String.valueOf(chatId)});d.delete("settings","key=?",new String[]{"peer_ip_"+chatId});d.delete("settings","key=?",new String[]{"peer_bt_"+chatId});d.delete("settings","key=?",new String[]{"peer_alias_"+chatId});d.delete("settings","key=?",new String[]{"chat_avatar_"+chatId});}
    public void addMessage(long id,String body,boolean outgoing,String attachment){
        SQLiteDatabase d=getWritableDatabase();ContentValues v=new ContentValues();v.put("chat_id",id);v.put("body",body==null?"":body);v.put("created_at",System.currentTimeMillis());v.put("outgoing",outgoing?1:0);v.put("attachment",attachment);d.insert("messages",null,v);
        ContentValues c=new ContentValues();c.put("updated_at",System.currentTimeMillis());d.update("chats",c,"_id=?",new String[]{String.valueOf(id)});
    }
    public List<Chat> getChats(String filter){
        List<Chat> out=new ArrayList<>();String sql="SELECT c._id,c.title,c.is_group,(SELECT body FROM messages m WHERE m.chat_id=c._id ORDER BY created_at DESC LIMIT 1) FROM chats c";String[] args={};
        if(filter!=null&&!filter.trim().isEmpty()){sql+=" WHERE c.title LIKE ?";args=new String[]{"%"+filter.trim()+"%"};}sql+=" ORDER BY c.updated_at DESC";
        try(Cursor c=getReadableDatabase().rawQuery(sql,args)){while(c.moveToNext()){Chat x=new Chat();x.id=c.getLong(0);x.title=c.getString(1);x.group=c.getInt(2)==1;x.lastMessage=c.isNull(3)?"گفت‌وگوی جدید":c.getString(3);out.add(x);}}return out;
    }
    public List<Message> getMessages(long id){
        List<Message> out=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT _id,chat_id,body,created_at,outgoing,attachment FROM messages WHERE chat_id=? ORDER BY created_at",new String[]{String.valueOf(id)})){
            while(c.moveToNext()){Message m=new Message();m.id=c.getLong(0);m.chatId=c.getLong(1);m.body=c.getString(2);m.createdAt=c.getLong(3);m.outgoing=c.getInt(4)==1;m.attachment=c.getString(5);out.add(m);}
        }return out;
    }

    public static class Outgoing { public long id,chatId; public String ip,peer,displayName,body,attachment,fileName; }
    public long enqueueOutgoing(long chatId,String ip,String peer,String displayName,String body,String attachment,String fileName){
        ContentValues v=new ContentValues();v.put("chat_id",chatId);v.put("peer_ip",ip);v.put("peer_name",peer);v.put("display_name",displayName);v.put("body",body);v.put("attachment_path",attachment);v.put("display_file_name",fileName);v.put("created_at",System.currentTimeMillis());return getWritableDatabase().insert("outbox",null,v);
    }
    public List<Outgoing> getPendingOutgoing(){
        List<Outgoing> out=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT _id,chat_id,peer_ip,peer_name,display_name,body,attachment_path,display_file_name FROM outbox ORDER BY created_at",null)){
            while(c.moveToNext()){Outgoing o=new Outgoing();o.id=c.getLong(0);o.chatId=c.getLong(1);o.ip=c.getString(2);o.peer=c.getString(3);o.displayName=c.getString(4);o.body=c.getString(5);o.attachment=c.getString(6);o.fileName=c.getString(7);out.add(o);}
        }return out;
    }
    public void markOutgoingSent(long id){getWritableDatabase().delete("outbox","_id=?",new String[]{String.valueOf(id)});}
    public boolean hasPendingForChat(long chatId){try(Cursor c=getReadableDatabase().rawQuery("SELECT 1 FROM outbox WHERE chat_id=? LIMIT 1",new String[]{String.valueOf(chatId)})){return c.moveToFirst();}}
    public boolean isMessagePending(long chatId,String body,String attachment){String sql="SELECT 1 FROM outbox WHERE chat_id=? AND ((? IS NOT NULL AND body=?) OR (? IS NOT NULL AND attachment_path=?)) LIMIT 1";try(Cursor c=getReadableDatabase().rawQuery(sql,new String[]{String.valueOf(chatId),body,body,attachment,attachment})){return c.moveToFirst();}}
    public void setPeerIp(long chatId,String ip){setSetting("peer_ip_"+chatId,ip==null?"":ip.trim());}
    public String getPeerIp(long chatId){return getSetting("peer_ip_"+chatId,"");}
    public void setPeerBluetooth(long chatId,String address){setSetting("peer_bt_"+chatId,address==null?"":address);}
    public String getPeerBluetooth(long chatId){return getSetting("peer_bt_"+chatId,"");}
    public void setPeerAlias(long chatId,String alias){setSetting("peer_alias_"+chatId,alias==null?"":alias);}
    public String getPeerAlias(long chatId){return getSetting("peer_alias_"+chatId,"");}
    public String getSetting(String k,String fallback){try(Cursor c=getReadableDatabase().rawQuery("SELECT value FROM settings WHERE key=?",new String[]{k})){return c.moveToFirst()?c.getString(0):fallback;}}
    public void setSetting(String k,String value){ContentValues v=new ContentValues();v.put("key",k);v.put("value",value);getWritableDatabase().insertWithOnConflict("settings",null,v,SQLiteDatabase.CONFLICT_REPLACE);}
}