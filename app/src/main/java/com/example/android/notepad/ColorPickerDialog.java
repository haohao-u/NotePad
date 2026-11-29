package com.example.android.notepad;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

/**
 * Reusable pastel color picker dialog for selecting a note's background color.
 */
public final class ColorPickerDialog {

    public interface OnColorSelectedListener {
        void onColorSelected(int colorIndex);
    }

    private ColorPickerDialog() {}

    public static void show(Context context, int currentColorIndex, OnColorSelectedListener listener) {
        float density = context.getResources().getDisplayMetrics().density;
        int padding = (int) (16 * density);

        GridLayout grid = new GridLayout(context);
        grid.setColumnCount(4);
        grid.setRowCount(2);
        grid.setPadding(padding, padding, padding, padding);

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle("选择笔记背景色")
                .setView(grid)
                .setNegativeButton("取消", null)
                .create();

        int circleSize = (int) (46 * density);
        int margin = (int) (8 * density);

        for (int i = 0; i < NoteConstants.NOTE_COLOR_RES_IDS.length; i++) {
            final int index = i;

            LinearLayout cell = new LinearLayout(context);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            GridLayout.LayoutParams cellParams = new GridLayout.LayoutParams();
            cellParams.width = 0;
            cellParams.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            cellParams.columnSpec = GridLayout.spec(i % 4, 1f);
            cellParams.setMargins(margin, margin, margin, margin);
            cell.setLayoutParams(cellParams);

            TextView circle = new TextView(context);
            LinearLayout.LayoutParams circleParams = new LinearLayout.LayoutParams(circleSize, circleSize);
            circle.setLayoutParams(circleParams);
            circle.setGravity(Gravity.CENTER);
            circle.setTextSize(18);
            circle.setTextColor(ContextCompat.getColor(context, R.color.colorTextPrimary));

            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(NoteConstants.getNoteColor(context, index));
            int strokeColor = (index == currentColorIndex)
                    ? ContextCompat.getColor(context, R.color.colorPrimary)
                    : 0x44000000;
            int strokeWidth = (int) ((index == currentColorIndex ? 3 : 1.5f) * density);
            bg.setStroke(strokeWidth, strokeColor);
            circle.setBackground(bg);

            if (index == currentColorIndex) {
                circle.setText("✓");
            }

            TextView label = new TextView(context);
            label.setText(NoteConstants.NOTE_COLOR_NAMES[index]);
            label.setTextSize(11);
            label.setTextColor(ContextCompat.getColor(context, R.color.colorTextSecondary));
            label.setPadding(0, (int) (4 * density), 0, 0);

            cell.addView(circle);
            cell.addView(label);
            cell.setOnClickListener(v -> {
                listener.onColorSelected(index);
                dialog.dismiss();
            });

            grid.addView(cell);
        }

        dialog.show();
    }
}
