package com.mgxarnab.pulsedial.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.mgxarnab.pulsedial.R;
import com.mgxarnab.pulsedial.util.RichHapticEngine;

public class SwipeActionCallback extends ItemTouchHelper.SimpleCallback {

    public interface Listener {
        void onSwipeRightCall(int position);
        void onSwipeLeftMessage(int position);
    }

    private static final int COLOR_CALL = Color.parseColor("#22C55E");
    private static final int COLOR_WHATSAPP = Color.parseColor("#0EA5E9");

    private final Context context;
    private final Listener listener;
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bgRect = new RectF();
    private final Drawable callIcon;
    private final Drawable waIcon;

    public SwipeActionCallback(Context context, Listener listener) {
        super(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT);
        this.context = context;
        this.listener = listener;
        Drawable c = ContextCompat.getDrawable(context, R.drawable.ic_call);
        Drawable w = ContextCompat.getDrawable(context, R.drawable.ic_whatsapp);
        this.callIcon = c != null ? DrawableCompat.wrap(c.mutate()) : null;
        this.waIcon = w != null ? DrawableCompat.wrap(w.mutate()) : null;
        if (callIcon != null) DrawableCompat.setTint(callIcon, Color.WHITE);
        if (waIcon != null) DrawableCompat.setTint(waIcon, Color.WHITE);
    }

    @Override
    public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
        return false;
    }

    @Override
    public float getSwipeThreshold(@NonNull RecyclerView.ViewHolder viewHolder) {
        return 0.36f;
    }

    @Override
    public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
        int pos = viewHolder.getBindingAdapterPosition();
        if (pos == RecyclerView.NO_POSITION) return;
        RecyclerView.Adapter<?> adapter = viewHolder.getBindingAdapter();
        if (adapter != null) adapter.notifyItemChanged(pos);

        if (direction == ItemTouchHelper.RIGHT) {
            RichHapticEngine.perform(context, RichHapticEngine.STYLE_SUCCESS);
            if (listener != null) listener.onSwipeRightCall(pos);
        } else if (direction == ItemTouchHelper.LEFT) {
            RichHapticEngine.perform(context, RichHapticEngine.STYLE_CLICK);
            if (listener != null) listener.onSwipeLeftMessage(pos);
        }
    }

    @Override
    public void onChildDraw(
            @NonNull Canvas c,
            @NonNull RecyclerView recyclerView,
            @NonNull RecyclerView.ViewHolder viewHolder,
            float dX,
            float dY,
            int actionState,
            boolean isCurrentlyActive
    ) {
        View itemView = viewHolder.itemView;
        float d = context.getResources().getDisplayMetrics().density;
        float maxSlide = itemView.getWidth() * 0.45f;
        float clampedDx = Math.max(-maxSlide, Math.min(maxSlide, dX));

        if (Math.abs(clampedDx) > 4f) {
            float radius = 20f * d;
            float top = itemView.getTop() + 2f * d;
            float bottom = itemView.getBottom() - 2f * d;
            int iconHalf = Math.round(12f * d);
            int iconCy = Math.round((top + bottom) * 0.5f);

            if (clampedDx > 0) {
                bgPaint.setColor(COLOR_CALL);
                bgRect.set(itemView.getLeft(), top, itemView.getLeft() + clampedDx + radius, bottom);
                c.drawRoundRect(bgRect, radius, radius, bgPaint);
                if (callIcon != null && clampedDx > 36f * d) {
                    int cx = Math.round(itemView.getLeft() + 28f * d);
                    callIcon.setBounds(cx - iconHalf, iconCy - iconHalf, cx + iconHalf, iconCy + iconHalf);
                    callIcon.draw(c);
                }
            } else {
                bgPaint.setColor(COLOR_WHATSAPP);
                bgRect.set(itemView.getRight() + clampedDx - radius, top, itemView.getRight(), bottom);
                c.drawRoundRect(bgRect, radius, radius, bgPaint);
                if (waIcon != null && -clampedDx > 36f * d) {
                    int cx = Math.round(itemView.getRight() - 28f * d);
                    waIcon.setBounds(cx - iconHalf, iconCy - iconHalf, cx + iconHalf, iconCy + iconHalf);
                    waIcon.draw(c);
                }
            }
        }
        super.onChildDraw(c, recyclerView, viewHolder, clampedDx, dY, actionState, isCurrentlyActive);
    }
}
