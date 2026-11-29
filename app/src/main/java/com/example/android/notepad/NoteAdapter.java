package com.example.android.notepad;

import android.content.Context;
import android.graphics.Color;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.BackgroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter rendering each note as a tinted Material CardView
 * with title, content preview, category badge, pin icon, and formatted timestamp.
 */
public class NoteAdapter extends RecyclerView.Adapter<NoteAdapter.NoteViewHolder> {

    public interface OnNoteInteractionListener {
        void onNoteClick(NoteItem item);
        void onNoteLongClick(NoteItem item);
    }

    private final Context mContext;
    private final OnNoteInteractionListener mListener;
    private final List<NoteItem> mItems = new ArrayList<>();
    private String mHighlightQuery = "";
    private boolean mGridMode = false;

    public NoteAdapter(Context context, OnNoteInteractionListener listener) {
        this.mContext = context;
        this.mListener = listener;
    }

    public void setNotes(List<NoteItem> items, String highlightQuery) {
        mItems.clear();
        if (items != null) {
            mItems.addAll(items);
        }
        mHighlightQuery = highlightQuery != null ? highlightQuery.trim() : "";
        notifyDataSetChanged();
    }

    public void setGridMode(boolean gridMode) {
        mGridMode = gridMode;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public NoteViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(mContext).inflate(R.layout.noteslist_item, parent, false);
        return new NoteViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull NoteViewHolder holder, int position) {
        NoteItem item = mItems.get(position);

        // Apply tinted pastel background color
        holder.cardNote.setCardBackgroundColor(NoteConstants.getNoteColor(mContext, item.color));

        // Title with optional search keyword highlight
        String displayTitle = TextUtils.isEmpty(item.title) ? "无标题笔记" : item.title;
        holder.tvTitle.setText(highlightText(displayTitle, mHighlightQuery));

        // Content preview
        if (TextUtils.isEmpty(item.content)) {
            holder.tvPreview.setVisibility(View.GONE);
        } else {
            holder.tvPreview.setVisibility(View.VISIBLE);
            holder.tvPreview.setMaxLines(mGridMode ? 5 : 2);
            holder.tvPreview.setText(highlightText(item.content, mHighlightQuery));
        }

        // Pin badge
        holder.ivPinBadge.setVisibility(item.pinned ? View.VISIBLE : View.GONE);

        // Category badge
        holder.tvCategory.setText(item.category);

        // Formatted modification timestamp
        holder.tvTimestamp.setText(NoteConstants.formatTimestamp(item.modified));

        holder.cardNote.setOnClickListener(v -> mListener.onNoteClick(item));
        holder.cardNote.setOnLongClickListener(v -> {
            mListener.onNoteLongClick(item);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return mItems.size();
    }

    private CharSequence highlightText(String text, String query) {
        if (TextUtils.isEmpty(query) || TextUtils.isEmpty(text)) {
            return text;
        }
        String lowerText = text.toLowerCase(Locale.getDefault());
        String lowerQuery = query.toLowerCase(Locale.getDefault());
        SpannableString spannable = new SpannableString(text);
        int index = lowerText.indexOf(lowerQuery);
        int highlightColor = Color.argb(120, 255, 213, 79);
        while (index >= 0) {
            spannable.setSpan(
                    new BackgroundColorSpan(highlightColor),
                    index,
                    index + query.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
            index = lowerText.indexOf(lowerQuery, index + query.length());
        }
        return spannable;
    }

    static class NoteViewHolder extends RecyclerView.ViewHolder {
        final CardView cardNote;
        final TextView tvTitle;
        final TextView tvPreview;
        final TextView tvCategory;
        final TextView tvTimestamp;
        final ImageView ivPinBadge;

        NoteViewHolder(@NonNull View itemView) {
            super(itemView);
            cardNote = itemView.findViewById(R.id.card_note);
            tvTitle = itemView.findViewById(R.id.tv_note_title);
            tvPreview = itemView.findViewById(R.id.tv_note_preview);
            tvCategory = itemView.findViewById(R.id.tv_note_category);
            tvTimestamp = itemView.findViewById(R.id.tv_note_timestamp);
            ivPinBadge = itemView.findViewById(R.id.iv_pin_badge);
        }
    }
}
