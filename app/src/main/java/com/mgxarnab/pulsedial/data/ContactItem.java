package com.mgxarnab.pulsedial.data;

public class ContactItem {
    public final long contactId;
    public final String rowId;
    public final String name;
    public final String number;
    public final boolean starred;

    public ContactItem(long contactId, String rowId, String name, String number, boolean starred) {
        this.contactId = contactId;
        this.rowId = rowId;
        this.name = name;
        this.number = number;
        this.starred = starred;
    }
}
