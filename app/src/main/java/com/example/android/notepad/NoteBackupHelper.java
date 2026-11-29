package com.example.android.notepad;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Helper for exporting/sharing notes and JSON backup/restore via Storage Access Framework.
 */
public final class NoteBackupHelper {

    private NoteBackupHelper() {}

    public static void shareNoteAsText(Context context, String title, String content, String category, long modified) {
        StringBuilder sb = new StringBuilder();
        sb.append(title != null ? title : "").append("\n");
        sb.append("[").append(category != null ? category : NoteConstants.CATEGORY_DEFAULT).append("] ");
        sb.append(NoteConstants.formatTimestamp(modified)).append("\n\n");
        sb.append(content != null ? content : "");

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, title);
        shareIntent.putExtra(Intent.EXTRA_TEXT, sb.toString());
        context.startActivity(Intent.createChooser(shareIntent, "分享笔记"));
    }

    public static boolean exportNoteToTxtUri(Context context, Uri targetUri, String title,
                                             String content, String category, long modified) {
        try (OutputStream os = context.getContentResolver().openOutputStream(targetUri)) {
            if (os == null) return false;
            String text = (title != null ? title : "") + "\n"
                    + "分类: " + (category != null ? category : NoteConstants.CATEGORY_DEFAULT) + "\n"
                    + "修改时间: " + NoteConstants.formatTimestamp(modified) + "\n"
                    + "----------------------------------------\n"
                    + (content != null ? content : "") + "\n";
            os.write(text.getBytes(StandardCharsets.UTF_8));
            os.flush();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static int exportAllNotesToJsonUri(Context context, Uri targetUri) {
        String[] projection = new String[] {
                NotePad.Notes.COLUMN_NAME_TITLE,
                NotePad.Notes.COLUMN_NAME_NOTE,
                NotePad.Notes.COLUMN_NAME_CREATE_DATE,
                NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE,
                NotePad.Notes.COLUMN_NAME_COLOR,
                NotePad.Notes.COLUMN_NAME_CATEGORY,
                NotePad.Notes.COLUMN_NAME_PINNED
        };

        JSONArray array = new JSONArray();
        try (Cursor c = context.getContentResolver().query(
                NotePad.Notes.CONTENT_URI, projection, null, null, NotePad.Notes.DEFAULT_SORT_ORDER)) {
            if (c != null) {
                while (c.moveToNext()) {
                    JSONObject obj = new JSONObject();
                    obj.put("title", c.getString(0));
                    obj.put("note", c.getString(1));
                    obj.put("created", c.getLong(2));
                    obj.put("modified", c.getLong(3));
                    obj.put("color", c.getInt(4));
                    obj.put("category", c.getString(5));
                    obj.put("pinned", c.getInt(6));
                    array.put(obj);
                }
            }
            try (OutputStream os = context.getContentResolver().openOutputStream(targetUri)) {
                if (os == null) return -1;
                os.write(array.toString(2).getBytes(StandardCharsets.UTF_8));
                os.flush();
                return array.length();
            }
        } catch (Exception e) {
            return -1;
        }
    }

    public static int restoreNotesFromJsonUri(Context context, Uri sourceUri) {
        try (InputStream is = context.getContentResolver().openInputStream(sourceUri)) {
            if (is == null) return -1;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            JSONArray array = new JSONArray(sb.toString());
            ContentResolver cr = context.getContentResolver();
            int count = 0;
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                ContentValues values = new ContentValues();
                values.put(NotePad.Notes.COLUMN_NAME_TITLE, obj.optString("title", "未命名笔记"));
                values.put(NotePad.Notes.COLUMN_NAME_NOTE, obj.optString("note", ""));
                long now = System.currentTimeMillis();
                values.put(NotePad.Notes.COLUMN_NAME_CREATE_DATE, obj.optLong("created", now));
                values.put(NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE, obj.optLong("modified", now));
                values.put(NotePad.Notes.COLUMN_NAME_COLOR, obj.optInt("color", 0));
                values.put(NotePad.Notes.COLUMN_NAME_CATEGORY, obj.optString("category", NoteConstants.CATEGORY_DEFAULT));
                values.put(NotePad.Notes.COLUMN_NAME_PINNED, obj.optInt("pinned", 0));
                if (cr.insert(NotePad.Notes.CONTENT_URI, values) != null) {
                    count++;
                }
            }
            return count;
        } catch (Exception e) {
            return -1;
        }
    }
}
