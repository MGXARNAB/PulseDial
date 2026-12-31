package com.mgxarnab.pulsedial.ui;

import android.graphics.Color;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.mgxarnab.pulsedial.R;
import com.mgxarnab.pulsedial.data.ContactItem;

import java.util.Locale;

public class T9Adapter extends ListAdapter<ContactItem, T9Adapter.Holder> {

    public interface Callback {
        void onSelect(ContactItem contact);
        void onCall(ContactItem contact);
    }

    private final Callback callback;
    private String currentQuery = "";

    public T9Adapter(Callback callback) {
        super(DIFF);
        this.callback = callback;
    }

    public void setQuery(String query) {
        String next = query == null ? "" : query.trim();
        if (!next.equals(this.currentQuery)) {
            this.currentQuery = next;
            if (getItemCount() > 0) {
                notifyItemRangeChanged(0, getItemCount(), "t9_query");
            }
        }
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_t9_match, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        ContactItem item = getItem(position);
        int highlightColor = MaterialColors.getColor(h.itemView, androidx.appcompat.R.attr.colorPrimary, Color.parseColor("#6CE5C2"));

        h.tvName.setText(highlightT9Name(item.name, currentQuery, highlightColor));
        h.tvNumber.setText(highlightNumber(item.number, currentQuery, highlightColor));

        h.itemView.setOnClickListener(v -> callback.onSelect(item));
        h.btnCall.setOnClickListener(v -> {
            SpringAnimHelper.bounce(v);
            callback.onCall(item);
        });
    }

    private static CharSequence highlightT9Name(String name, String q, int color) {
        if (name == null || q == null || q.isEmpty()) return name == null ? "" : name;
        StringBuilder t9 = new StringBuilder();
        int[] indexMap = new int[name.length()];
        int len = 0;
        String lower = name.toLowerCase(Locale.US);
        for (int i = 0; i < lower.length(); i++) {
            char d = mapChar(lower.charAt(i));
            if (d != 0) {
                t9.append(d);
                indexMap[len++] = i;
            }
        }
        int pos = t9.indexOf(q);
        if (pos < 0 || pos + q.length() > len) return name;
        int start = indexMap[pos];
        int end = indexMap[pos + q.length() - 1] + 1;
        SpannableString ss = new SpannableString(name);
        ss.setSpan(new ForegroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return ss;
    }

    private static CharSequence highlightNumber(String number, String q, int color) {
        if (number == null || q == null || q.isEmpty()) return number == null ? "" : number;
        int pos = number.indexOf(q);
        if (pos < 0) return number;
        SpannableString ss = new SpannableString(number);
        ss.setSpan(new ForegroundColorSpan(color), pos, pos + q.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return ss;
    }

    private static char mapChar(char ch) {
        if (ch >= '0' && ch <= '9') return ch;
        switch (ch) {
            case 'a': case 'b': case 'c': return '2';
            case 'd': case 'e': case 'f': return '3';
            case 'g': case 'h': case 'i': return '4';
            case 'j': case 'k': case 'l': return '5';
            case 'm': case 'n': case 'o': return '6';
            case 'p': case 'q': case 'r': case 's': return '7';
            case 't': case 'u': case 'v': return '8';
            case 'w': case 'x': case 'y': case 'z': return '9';
            default: return 0;
        }
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView tvName;
        final TextView tvNumber;
        final ImageButton btnCall;

        Holder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvT9Name);
            tvNumber = itemView.findViewById(R.id.tvT9Number);
            btnCall = itemView.findViewById(R.id.btnT9Call);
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
