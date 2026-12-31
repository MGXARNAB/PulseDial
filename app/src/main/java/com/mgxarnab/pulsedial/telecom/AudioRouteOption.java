package com.mgxarnab.pulsedial.telecom;

import android.bluetooth.BluetoothDevice;

public class AudioRouteOption {
    public static final int ROUTE_EARPIECE = 1;
    public static final int ROUTE_BLUETOOTH = 2;
    public static final int ROUTE_WIRED_HEADSET = 4;
    public static final int ROUTE_SPEAKER = 8;

    public final int routeMask;
    public final String label;
    public final boolean active;
    public final BluetoothDevice bluetoothDevice;
    public final Object callEndpointObj;

    public AudioRouteOption(int routeMask, String label, boolean active, BluetoothDevice bluetoothDevice, Object callEndpointObj) {
        this.routeMask = routeMask;
        this.label = label;
        this.active = active;
        this.bluetoothDevice = bluetoothDevice;
        this.callEndpointObj = callEndpointObj;
    }

    public boolean isBluetooth() {
        return routeMask == ROUTE_BLUETOOTH;
    }

    public boolean isSpeaker() {
        return routeMask == ROUTE_SPEAKER;
    }
}
