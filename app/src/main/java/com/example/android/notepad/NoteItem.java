package com.example.android.notepad;

/**
 * Data model representing a single note entry.
 */
public class NoteItem {
    public final long id;
    public final String title;
    public final String content;
    public final long created;
    public final long modified;
    public final int color;
    public final String category;
    public final boolean pinned;

    public NoteItem(long id, String title, String content, long created, long modified,
                    int color, String category, boolean pinned) {
        this.id = id;
        this.title = title != null ? title : "";
        this.content = content != null ? content : "";
        this.created = created;
        this.modified = modified;
        this.color = color;
        this.category = (category != null && !category.isEmpty()) ? category : NoteConstants.CATEGORY_DEFAULT;
        this.pinned = pinned;
    }
}
