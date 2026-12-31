package com.mgxarnab.pulsedial.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.mgxarnab.pulsedial.R;
import com.mgxarnab.pulsedial.data.ContactItem;

public class FavouritesAdapter extends ListAdapter<ContactItem, FavouritesAdapter.Holder> {

    public interface Callback {
        void onCall(ContactItem contact);
        void onOpenProfile(ContactItem contact);
    }

    private final Callback callback;

    public FavouritesAdapter(Callback callback) {
        super(DIFF);
        this.callback = callback;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_favourite, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        ContactItem item = getItem(position);
        String initial = item.name.isEmpty() ? "?" : item.name.substring(0, 1).toUpperCase();
        h.tvInitial.setText(initial);
        h.tvName.setText(item.name);
        h.itemView.setOnClickListener(v -> {
            SpringAnimHelper.bounce(v);
            callback.onCall(item);
        });
        h.itemView.setOnLongClickListener(v -> {
            callback.onOpenProfile(item);
            return true;
        });
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView tvInitial;
        final TextView tvName;

        Holder(@NonNull View itemView) {
            super(itemView);
            tvInitial = itemView.findViewById(R.id.tvFavInitial);
            tvName = itemView.findViewById(R.id.tvFavName);
        }
    }

    private static final DiffUtil.ItemCallback<ContactItem> DIFF = new DiffUtil.ItemCallback<ContactItem>() {
        @Override
        public boolean areItemsTheSame(@NonNull ContactItem a, @NonNull ContactItem b) {
            return a.rowId.equals(b.rowId);
        }

        @Override
        public boolean areContentsTheSame(@NonNull ContactItem a, @NonNull ContactItem b) {
            return a.name.equals(b.name) && a.number.equals(b.number);
        }
    };
}
