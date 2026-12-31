package com.mgxarnab.pulsedial.data;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.telephony.SmsManager;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class DevicePhoneRepository {

    private static final String PREFS_LOCAL_FAV = "pulsedial_local_favs";

    private DevicePhoneRepository() {}

    public static boolean hasPermission(Context context, String permission) {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED;
    }

    public static List<RecentCallItem> loadRecentCalls(Context context, int limit) {
        List<RecentCallItem> items = new ArrayList<>();
        if (!hasPermission(context, Manifest.permission.READ_CALL_LOG)) {
            return items;
        }
        String[] projection = new String[]{
                CallLog.Calls._ID,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.NUMBER,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION
        };
        try (Cursor cursor = context.getContentResolver().query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                CallLog.Calls.DATE + " DESC"
        )) {
            if (cursor == null) return items;
            int idIdx = cursor.getColumnIndexOrThrow(CallLog.Calls._ID);
            int nameIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME);
            int numIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER);
            int typeIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE);
            int dateIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DATE);
            int durIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION);

            Calendar calPrev = Calendar.getInstance();
            Calendar calCur = Calendar.getInstance();
            while (cursor.moveToNext() && items.size() < limit) {
                String rowId = cursor.getString(idIdx);
                String number = cursor.getString(numIdx);
                if (number == null) number = "";
                int type = cursor.getInt(typeIdx);
                long dateMs = cursor.getLong(dateIdx);
                String normKey = CallingCard.normalizePhoneKey(number);
                long dur = Math.max(0L, cursor.getLong(durIdx));
                if (!items.isEmpty() && !CallingCard.DEFAULT_KEY.equals(normKey)) {
                    RecentCallItem prev = items.get(items.size() - 1);
                    if (prev.type == type
                            && CallingCard.normalizePhoneKey(prev.number).equals(normKey)
                            && isSameCalendarDay(calPrev, prev.dateMillis, calCur, dateMs)) {
                        List<String> mergedIds = new ArrayList<>(prev.groupedCallIds);
                        if (rowId != null && !rowId.isEmpty()) mergedIds.add(rowId);
                        items.set(items.size() - 1, new RecentCallItem(
                                prev.id, prev.name, prev.number, prev.type,
                                prev.dateMillis, prev.durationSec + dur,
                                Math.max(prev.maxSingleDurationSec, dur),
                                prev.groupCount + 1, mergedIds
                        ));
                        continue;
                    }
                }
                List<String> idList = new ArrayList<>(1);
                if (rowId != null && !rowId.isEmpty()) idList.add(rowId);
                items.add(new RecentCallItem(
                        rowId,
                        cursor.getString(nameIdx),
                        number,
                        type,
                        dateMs,
                        dur,
                        dur,
                        1,
                        idList
                ));
            }
        } catch (Exception ignored) {
        }
        return items;
    }

    public static List<ContactItem> loadContacts(Context context) {
        List<ContactItem> items = new ArrayList<>();
        if (!hasPermission(context, Manifest.permission.READ_CONTACTS)) {
            return items;
        }
        SharedPreferences localFavs = context.getSharedPreferences(PREFS_LOCAL_FAV, Context.MODE_PRIVATE);
        Set<String> seen = new HashSet<>();
        String[] projection = new String[]{
                ContactsContract.CommonDataKinds.Phone._ID,
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.STARRED
        };
        try (Cursor cursor = context.getContentResolver().query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY + " ASC"
        )) {
            if (cursor == null) return items;
            int idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone._ID);
            int cidIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID);
            int nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY);
            int numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER);
            int starIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.STARRED);

            while (cursor.moveToNext()) {
                String name = cursor.getString(nameIdx);
                String number = cursor.getString(numIdx);
                if (name == null || name.trim().isEmpty() || number == null || number.trim().isEmpty()) {
                    continue;
                }
                String normKey = CallingCard.normalizePhoneKey(number);
                String dedupe = name.trim() + "|" + normKey;
                if (!seen.add(dedupe)) continue;

                boolean systemStarred = cursor.getInt(starIdx) == 1;
                String favKey = "fav_" + normKey;
                boolean isStarred = localFavs.contains(favKey)
                        ? localFavs.getBoolean(favKey, systemStarred)
                        : systemStarred;
                items.add(new ContactItem(
                        cursor.getLong(cidIdx),
                        cursor.getString(idIdx),
                        name.trim(),
                        number.trim(),
                        isStarred
                ));
            }
        } catch (Exception ignored) {
        }
        return items;
    }

    public static void toggleFavourite(Context context, ContactItem contact) {
        boolean nextStar = !contact.starred;
        String normKey = CallingCard.normalizePhoneKey(contact.number);
        context.getSharedPreferences(PREFS_LOCAL_FAV, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("fav_" + normKey, nextStar)
                .apply();

        if (hasPermission(context, Manifest.permission.WRITE_CONTACTS) && contact.contactId > 0) {
            try {
                Uri contactUri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contact.contactId);
                ContentValues values = new ContentValues();
                values.put(ContactsContract.Contacts.STARRED, nextStar ? 1 : 0);
                context.getContentResolver().update(contactUri, values, null, null);
            } catch (Exception ignored) {
            }
        }
    }

    public static String lookupContactName(Context context, String number) {
        if (number == null || number.trim().isEmpty() || !hasPermission(context, Manifest.permission.READ_CONTACTS)) {
            return null;
        }
        Uri uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
        try (Cursor c = context.getContentResolver().query(
                uri,
                new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME},
                null,
                null,
                null
        )) {
            if (c != null && c.moveToFirst()) {
                return c.getString(0);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    @SuppressLint("MissingPermission")
    public static boolean placeCall(Context context, String rawNumber, PhoneAccountHandle simHandle) {
        if (rawNumber == null) return false;
        String cleaned = rawNumber.trim();
        if (cleaned.isEmpty()) return false;
        Uri uri = Uri.fromParts("tel", cleaned, null);

        if (hasPermission(context, Manifest.permission.CALL_PHONE)) {
            try {
                TelecomManager tm = (TelecomManager) context.getSystemService(Context.TELECOM_SERVICE);
                if (tm != null) {
                    Bundle extras = new Bundle();
                    if (simHandle != null) {
                        extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, simHandle);
                    }
                    tm.placeCall(uri, extras);
                    return true;
                }
            } catch (Exception ignored) {
            }
            try {
                Intent callIntent = new Intent(Intent.ACTION_CALL, uri);
                callIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (simHandle != null) {
                    callIntent.putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, simHandle);
                }
                context.startActivity(callIntent);
                return true;
            } catch (Exception ignored) {
            }
        }

        try {
            Intent dialIntent = new Intent(Intent.ACTION_DIAL, uri);
            dialIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(dialIntent);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static boolean sendQuickReplySms(Context context, String rawNumber, String message) {
        if (rawNumber == null || rawNumber.trim().isEmpty() || message == null || message.trim().isEmpty()) {
            return false;
        }
        if (hasPermission(context, Manifest.permission.SEND_SMS)) {
            try {
                SmsManager smsManager;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    smsManager = context.getSystemService(SmsManager.class);
                } else {
                    smsManager = SmsManager.getDefault();
                }
                if (smsManager == null) {
                    smsManager = SmsManager.getDefault();
                }
                String cleanMsg = message.trim();
                ArrayList<String> parts = smsManager.divideMessage(cleanMsg);
                if (parts != null && parts.size() > 1) {
                    smsManager.sendMultipartTextMessage(rawNumber.trim(), null, parts, null, null);
                } else {
                    smsManager.sendTextMessage(rawNumber.trim(), null, cleanMsg, null, null);
                }
                return true;
            } catch (Exception ignored) {
            }
        }
        try {
            Intent smsIntent = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(rawNumber.trim())));
            smsIntent.putExtra("sms_body", message.trim());
            smsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(smsIntent);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static List<RecentCallItem> loadCallHistoryForNumber(Context context, String rawNumber, int limit) {
        List<RecentCallItem> items = new ArrayList<>();
        if (rawNumber == null || rawNumber.trim().isEmpty()
                || !hasPermission(context, Manifest.permission.READ_CALL_LOG)) {
            return items;
        }
        String targetKey = CallingCard.normalizePhoneKey(rawNumber);
        if (CallingCard.DEFAULT_KEY.equals(targetKey)) return items;

        String[] projection = new String[]{
                CallLog.Calls._ID,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.NUMBER,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION
        };
        try (Cursor cursor = context.getContentResolver().query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                CallLog.Calls.DATE + " DESC"
        )) {
            if (cursor == null) return items;
            int idIdx = cursor.getColumnIndexOrThrow(CallLog.Calls._ID);
            int nameIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME);
            int numIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER);
            int typeIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE);
            int dateIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DATE);
            int durIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION);

            while (cursor.moveToNext() && items.size() < limit) {
                String num = cursor.getString(numIdx);
                if (num == null) continue;
                if (!CallingCard.normalizePhoneKey(num).equals(targetKey)) continue;
                items.add(new RecentCallItem(
                        cursor.getString(idIdx),
                        cursor.getString(nameIdx),
                        num,
                        cursor.getInt(typeIdx),
                        cursor.getLong(dateIdx),
                        cursor.getLong(durIdx),
                        1
                ));
            }
        } catch (Exception ignored) {
        }
        return items;
    }

    private static boolean isSameCalendarDay(Calendar c1, long t1, Calendar c2, long t2) {
        c1.setTimeInMillis(t1);
        c2.setTimeInMillis(t2);
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR)
                && c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR);
    }

    public static int deleteCallLogIds(Context context, List<String> callIds) {
        if (context == null || callIds == null || callIds.isEmpty()
                || !hasPermission(context, Manifest.permission.WRITE_CALL_LOG)) {
            return 0;
        }
        int deleted = 0;
        for (String id : callIds) {
            if (id == null || id.trim().isEmpty()) continue;
            try {
                deleted += context.getContentResolver().delete(
                        CallLog.Calls.CONTENT_URI,
                        CallLog.Calls._ID + "=?",
                        new String[]{id.trim()}
                );
            } catch (Exception ignored) {
            }
        }
        return deleted;
    }
}
