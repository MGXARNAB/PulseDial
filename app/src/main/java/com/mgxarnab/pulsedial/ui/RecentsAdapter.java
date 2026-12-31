package com.mgxarnab.pulsedial.ui;

import android.content.res.ColorStateList;
import android.provider.CallLog;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.mgxarnab.pulsedial.R;
import com.mgxarnab.pulsedial.data.CallNotesRepository;
import com.mgxarnab.pulsedial.data.CallerTagRepository;
import com.mgxarnab.pulsedial.data.CallingCardRepository;
import com.mgxarnab.pulsedial.data.RecentCallItem;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class RecentsAdapter extends ListAdapter<RecentCallItem, RecentsAdapter.Holder> {

    public interface Callback {
        void onCall(RecentCallItem item);
        void onMoreOptions(RecentCallItem item);
    }

    private final Callback callback;
    private final CallingCardRepository cardRepo;
    private final CallNotesRepository notesRepo;
    private final CallerTagRepository tagRepo;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("MMM d, h:mm a", Locale.getDefault());

    public RecentsAdapter(Callback callback, CallingCardRepository cardRepo, CallNotesRepository notesRepo, CallerTagRepository tagRepo) {
        super(DIFF);
        this.callback = callback;
        this.cardRepo = cardRepo;
        this.notesRepo = notesRepo;
        this.tagRepo = tagRepo;
    }

    @Override
    public void onCurrentListChanged(@NonNull List<RecentCallItem> previousList, @NonNull List<RecentCallItem> currentList) {
        super.onCurrentListChanged(previousList, currentList);
        int count = currentList.size();
        if (count > 0) {
            notifyItemChanged(0, "corners");
            if (count > 1) notifyItemChanged(count - 1, "corners");
        }
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_recent_call, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        RecentCallItem item = getItem(position);
        ExpressiveShapeHelper.applyGroupedCorners(h.card, position, getItemCount());

        h.tvTitle.setText(item.getDisplayTitle());
        String dur = item.durationSec > 0 ? (" · " + formatDuration(item.durationSec)) : "";
        h.tvSubtitle.setText(dateFormat.format(new Date(item.dateMillis)) + dur);

        int iconRes;
        int tintColor;
        if (item.type == CallLog.Calls.MISSED_TYPE || item.type == CallLog.Calls.REJECTED_TYPE) {
            iconRes = R.drawable.ic_call_missed;
            tintColor = ContextCompat.getColor(h.itemView.getContext(), R.color.pulse_missed_red);
        } else if (item.type == CallLog.Calls.OUTGOING_TYPE) {
            iconRes = R.drawable.ic_call_made;
            tintColor = ContextCompat.getColor(h.itemView.getContext(), R.color.pulse_outgoing_violet);
        } else {
            iconRes = R.drawable.ic_call_received;
            tintColor = ContextCompat.getColor(h.itemView.getContext(), R.color.pulse_incoming_teal);
        }
        h.ivType.setImageResource(iconRes);
        h.ivType.setImageTintList(ColorStateList.valueOf(tintColor));

        h.ivCardBadge.setVisibility(cardRepo.hasCustomCard(item.number) ? View.VISIBLE : View.GONE);
        h.ivNoteBadge.setVisibility(notesRepo.hasNote(item.number) ? View.VISIBLE : View.GONE);

        String tag = tagRepo != null ? tagRepo.getTag(item.number) : "";
        if (!tag.isEmpty()) {
            h.tvTagBadge.setText(tag);
            h.tvTagBadge.setVisibility(View.VISIBLE);
        } else {
            h.tvTagBadge.setVisibility(View.GONE);
        }

        h.itemView.setOnClickListener(v -> callback.onMoreOptions(item));
        h.itemView.setOnLongClickListener(v -> {
            callback.onMoreOptions(item);
            return true;
        });
        h.btnCall.setOnClickListener(v -> {
            SpringAnimHelper.bounce(v);
            callback.onCall(item);
        });
    }

    private static String formatDuration(long sec) {
        long m = sec / 60;
        long s = sec % 60;
        return m > 0 ? (m + "m " + s + "s") : (s + "s");
    }

    static class Holder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final ImageView ivType;
        final TextView tvTitle;
        final TextView tvSubtitle;
        final ImageView ivCardBadge;
        final ImageView ivNoteBadge;
        final TextView tvTagBadge;
        final ImageButton btnCall;

        Holder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.recentCard);
            ivType = itemView.findViewById(R.id.ivCallType);
            tvTitle = itemView.findViewById(R.id.tvRecentTitle);
            tvSubtitle = itemView.findViewById(R.id.tvRecentSubtitle);
            ivCardBadge = itemView.findViewById(R.id.ivRecentCardBadge);
            ivNoteBadge = itemView.findViewById(R.id.ivRecentNoteBadge);
            tvTagBadge = itemView.findViewById(R.id.tvRecentTagBadge);
            btnCall = itemView.findViewById(R.id.btnRecentCall);
        }
    }

    private static final DiffUtil.ItemCallback<RecentCallItem> DIFF = new DiffUtil.ItemCallback<RecentCallItem>() {
        @Override
        public boolean areItemsTheSame(@NonNull RecentCallItem a, @NonNull RecentCallItem b) {
            return Objects.equals(a.id, b.id);
        }

        @Override
        public boolean areContentsTheSame(@NonNull RecentCallItem a, @NonNull RecentCallItem b) {
            return a.dateMillis == b.dateMillis
                    && a.type == b.type
                    && a.groupCount == b.groupCount
                    && a.durationSec == b.durationSec
                    && Objects.equals(a.name, b.name)
                    && Objects.equals(a.number, b.number);
        }
    };
}
