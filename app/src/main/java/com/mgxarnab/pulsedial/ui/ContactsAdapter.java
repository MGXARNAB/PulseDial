package com.mgxarnab.pulsedial.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.mgxarnab.pulsedial.R;
import com.mgxarnab.pulsedial.data.CallingCardRepository;
import com.mgxarnab.pulsedial.data.ContactItem;

import java.util.List;
import java.util.Objects;

public class ContactsAdapter extends ListAdapter<ContactItem, ContactsAdapter.Holder> {

    public interface Callback {
        void onCall(ContactItem contact);
        void onEditCallingCard(ContactItem contact);
        void onOptions(ContactItem contact);
    }

    private final Callback callback;
    private final CallingCardRepository cardRepo;

    public ContactsAdapter(Callback callback, CallingCardRepository cardRepo) {
        super(DIFF);
        this.callback = callback;
        this.cardRepo = cardRepo;
    }

    @Override
    public void onCurrentListChanged(@NonNull List<ContactItem> previousList, @NonNull List<ContactItem> currentList) {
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
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_contact, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        ContactItem item = getItem(position);
        ExpressiveShapeHelper.applyGroupedCorners(h.card, position, getItemCount());

        String initial = item.name.isEmpty() ? "?" : item.name.substring(0, 1).toUpperCase();
        h.tvInitial.setText(initial);
        h.tvName.setText(item.name);
        h.tvNumber.setText(item.number);

        h.ivStarBadge.setVisibility(item.starred ? View.VISIBLE : View.GONE);
        boolean hasCard = cardRepo.hasCustomCard(item.number);
        h.btnCard.setAlpha(hasCard ? 1.0f : 0.38f);

        h.itemView.setOnClickListener(v -> callback.onOptions(item));
        h.itemView.setOnLongClickListener(v -> {
            callback.onOptions(item);
            return true;
        });
        h.btnCard.setOnClickListener(v -> {
            SpringAnimHelper.bounce(v);
            callback.onEditCallingCard(item);
        });
        h.btnCall.setOnClickListener(v -> {
            SpringAnimHelper.bounce(v);
            callback.onCall(item);
        });
    }

    static class Holder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final TextView tvInitial;
        final TextView tvName;
        final TextView tvNumber;
        final ImageView ivStarBadge;
        final ImageButton btnCard;
        final ImageButton btnCall;

        Holder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.contactCard);
            tvInitial = itemView.findViewById(R.id.tvContactInitial);
            tvName = itemView.findViewById(R.id.tvContactName);
            tvNumber = itemView.findViewById(R.id.tvContactNumber);
            ivStarBadge = itemView.findViewById(R.id.ivContactStarBadge);
            btnCard = itemView.findViewById(R.id.btnContactCard);
            btnCall = itemView.findViewById(R.id.btnContactCall);
        }
    }

    private static final DiffUtil.ItemCallback<ContactItem> DIFF = new DiffUtil.ItemCallback<ContactItem>() {
        @Override
        public boolean areItemsTheSame(@NonNull ContactItem a, @NonNull ContactItem b) {
            return Objects.equals(a.rowId, b.rowId);
        }

        @Override
        public boolean areContentsTheSame(@NonNull ContactItem a, @NonNull ContactItem b) {
            return a.starred == b.starred && Objects.equals(a.name, b.name) && Objects.equals(a.number, b.number);
        }
    };
}
