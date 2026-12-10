package ir.baranprint.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

final class SQLiteStore extends SQLiteOpenHelper {
    private static final String DB_NAME = "dm_accounting.db";
    private static final int DB_VERSION = 2;
    private static final Set<String> TABLES = new HashSet<>(Arrays.asList("customers","items","itemGroups","docs","receipts","banks","settings","backups"));
    SQLiteStore(Context c) { super(c, DB_NAME, null, DB_VERSION); }
    @Override public void onCreate(SQLiteDatabase db) {
        for (String t : TABLES) db.execSQL("CREATE TABLE IF NOT EXISTS " + t + " (id INTEGER PRIMARY KEY AUTOINCREMENT, payload TEXT NOT NULL)");
    }
    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) { onCreate(db); }
    private void check(String table) { if (!TABLES.contains(table)) throw new IllegalArgumentException("جدول نامعتبر"); }
    synchronized String call(String op, String table, String json) throws Exception {
        check(table); SQLiteDatabase db = getWritableDatabase(); JSONObject arg = (json == null || json.equals("null")) ? new JSONObject() : new JSONObject(json);
        if ("all".equals(op)) {
            JSONArray out = new JSONArray(); try (Cursor c = db.rawQuery("SELECT id,payload FROM " + table + " ORDER BY id", null)) {
                while (c.moveToNext()) { JSONObject row = new JSONObject(c.getString(1)); row.put("id", c.getLong(0)); out.put(row); }
            } return out.toString();
        }
        if ("get".equals(op)) { long id=arg.optLong("id",-1); try(Cursor c=db.rawQuery("SELECT id,payload FROM "+table+" WHERE id=?",new String[]{String.valueOf(id)})){ if(!c.moveToFirst())return "null"; JSONObject row=new JSONObject(c.getString(1));row.put("id",c.getLong(0));return row.toString(); } }
        if ("clear".equals(op)) { db.delete(table,null,null); return "true"; }
        if ("del".equals(op)) { db.delete(table,"id=?",new String[]{String.valueOf(arg.optLong("id"))}); return "true"; }
        if ("put".equals(op) || "add".equals(op)) {
            JSONObject row = arg; long id=row.optLong("id",0); JSONObject payload=new JSONObject(row.toString()); payload.remove("id"); ContentValues cv=new ContentValues(); cv.put("payload",payload.toString());
            if ("put".equals(op) && id>0) { int n=db.update(table,cv,"id=?",new String[]{String.valueOf(id)}); if(n==0){cv.put("id",id);db.insertOrThrow(table,null,cv);} return String.valueOf(id); }
            long newId=db.insertOrThrow(table,null,cv); return String.valueOf(newId);
        }
        throw new IllegalArgumentException("عملیات نامعتبر");
    }
}
