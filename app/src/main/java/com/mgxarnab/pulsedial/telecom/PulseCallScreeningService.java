package com.mgxarnab.pulsedial.telecom;

import android.os.Build;
import android.telecom.Call;
import android.telecom.CallScreeningService;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;

import com.mgxarnab.pulsedial.PulseDialApp;

@RequiresApi(api = Build.VERSION_CODES.N)
public class PulseCallScreeningService extends CallScreeningService {

    @Override
    public void onScreenCall(@NonNull Call.Details callDetails) {

        // API 29+ invokes CallScreeningService for outgoing calls; only screen incoming calls.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                && callDetails.getCallDirection() != Call.Details.DIRECTION_INCOMING) {
            respondToCall(callDetails, new CallResponse.Builder().build());
            return;
        }

        String number = callDetails.getHandle() != null
                ? callDetails.getHandle().getSchemeSpecificPart()
                : null;
        boolean shouldBlock = false;
        if (getApplicationContext() instanceof PulseDialApp) {
            PulseDialApp app = (PulseDialApp) getApplicationContext();
            shouldBlock = app.getBlockedNumbersRepository().shouldBlockIncoming(number);
        }

        if (!shouldBlock) {
            CallManager.getInstance().abortFakeCallForRealCall(this);
        }

        CallResponse response = new CallResponse.Builder()
                .setDisallowCall(shouldBlock)
                .setRejectCall(shouldBlock)
                .setSkipCallLog(shouldBlock)
                .setSkipNotification(shouldBlock)
                .build();
        respondToCall(callDetails, response);
    }
}
