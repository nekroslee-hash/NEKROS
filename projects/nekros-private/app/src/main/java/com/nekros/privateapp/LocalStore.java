package com.nekros.privateapp;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class LocalStore extends SQLiteOpenHelper {
    public static class Chat {
        public long id;
        public String title;
        public boolean group;
        public String lastMessage;
        public long updatedAt;
    }
    public static class Message {
        public long id;
        public long chatId;
        public String body;
        public long createdAt;
        public boolean outgoing;
        public String attachment;
    }

    public LocalStore(Context context) {
        super(context, "nekros_private_local.db", null, 1);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE chats (_id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, is_group INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE messages (_id INTEGER PRIMARY KEY AUTOINCREMENT, chat_id INTEGER NOT NULL, body TEXT NOT NULL, created_at INTEGER NOT NULL, outgoing INTEGER NOT NULL, attachment TEXT, FOREIGN KEY(chat_id) REFERENCES chats(_id))");
        db.execSQL("CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)");
        db.execSQL("INSERT INTO settings(key,value) VALUES('display_name','کاربر NEKROS')");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) { }

    public long createChat(String title, boolean group) {
        ContentValues v = new ContentValues();
        v.put("title", title);
        v.put("is_group", group ? 1 : 0);
        v.put("updated_at", System.currentTimeMillis());
        return getWritableDatabase().insert("chats", null, v);
    }

    public void addMessage(long chatId, String body, boolean outgoing, String attachment) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("chat_id", chatId);
        v.put("body", body == null ? "" : body);
        v.put("created_at", System.currentTimeMillis());
        v.put("outgoing", outgoing ? 1 : 0);
        v.put("attachment", attachment);
        db.insert("messages", null, v);
        ContentValues c = new ContentValues();
        c.put("updated_at", System.currentTimeMillis());
        db.update("chats", c, "_id=?", new String[]{String.valueOf(chatId)});
    }

    public List<Chat> getChats(String filter) {
        List<Chat> result = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String sql = "SELECT c._id,c.title,c.is_group,c.updated_at,(SELECT body FROM messages m WHERE m.chat_id=c._id ORDER BY created_at DESC LIMIT 1) FROM chats c";
        String[] args = new String[0];
        if (filter != null && !filter.trim().isEmpty()) {
            sql += " WHERE c.title LIKE ?";
            args = new String[]{"%" + filter.trim() + "%"};
        }
        sql += " ORDER BY c.updated_at DESC";
        try (Cursor cur = db.rawQuery(sql, args)) {
            while (cur.moveToNext()) {
                Chat c = new Chat();
                c.id = cur.getLong(0);
                c.title = cur.getString(1);
                c.group = cur.getInt(2) == 1;
                c.updatedAt = cur.getLong(3);
                c.lastMessage = cur.isNull(4) ? "هنوز پیامی ثبت نشده" : cur.getString(4);
                result.add(c);
            }
        }
        return result;
    }

    public List<Message> getMessages(long chatId) {
        List<Message> result = new ArrayList<>();
        try (Cursor cur = getReadableDatabase().rawQuery(
                "SELECT _id,chat_id,body,created_at,outgoing,attachment FROM messages WHERE chat_id=? ORDER BY created_at ASC",
                new String[]{String.valueOf(chatId)})) {
            while (cur.moveToNext()) {
                Message m = new Message();
                m.id = cur.getLong(0);
                m.chatId = cur.getLong(1);
                m.body = cur.getString(2);
                m.createdAt = cur.getLong(3);
                m.outgoing = cur.getInt(4) == 1;
                m.attachment = cur.getString(5);
                result.add(m);
            }
        }
        return result;
    }

    public String getSetting(String key, String fallback) {
        try (Cursor cur = getReadableDatabase().rawQuery("SELECT value FROM settings WHERE key=?", new String[]{key})) {
            return cur.moveToFirst() ? cur.getString(0) : fallback;
        }
    }

    public void setSetting(String key, String value) {
        ContentValues v = new ContentValues();
        v.put("key", key);
        v.put("value", value);
        getWritableDatabase().insertWithOnConflict("settings", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }
}
