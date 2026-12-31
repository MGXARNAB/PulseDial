package com.mgxarnab.pulsedial;

import android.app.Application;

import com.google.android.material.color.DynamicColors;
import com.google.android.material.color.DynamicColorsOptions;
import com.mgxarnab.pulsedial.data.BlockedNumbersRepository;
import com.mgxarnab.pulsedial.data.CallNotesRepository;
import com.mgxarnab.pulsedial.data.CallReminderRepository;
import com.mgxarnab.pulsedial.data.CallerTagRepository;
import com.mgxarnab.pulsedial.data.CallingCardRepository;
import com.mgxarnab.pulsedial.data.FocusModeRepository;
import com.mgxarnab.pulsedial.data.PrivateSpaceRepository;
import com.mgxarnab.pulsedial.data.QuickReplyRepository;
import com.mgxarnab.pulsedial.data.SpeedDialRepository;
import com.mgxarnab.pulsedial.data.ThemeManager;
import com.mgxarnab.pulsedial.telecom.CallNotificationManager;

public class PulseDialApp extends Application {

    private CallingCardRepository callingCardRepository;
    private BlockedNumbersRepository blockedNumbersRepository;
    private CallNotesRepository callNotesRepository;
    private SpeedDialRepository speedDialRepository;
    private QuickReplyRepository quickReplyRepository;
    private PrivateSpaceRepository privateSpaceRepository;
    private CallReminderRepository callReminderRepository;
    private FocusModeRepository focusModeRepository;
    private CallerTagRepository callerTagRepository;

    @Override
    public void onCreate() {
        super.onCreate();
        ThemeManager.applyNightMode(this);

        DynamicColors.applyToActivitiesIfAvailable(
                this,
                new DynamicColorsOptions.Builder()
                        .setPrecondition((activity, theme) ->
                                ThemeManager.getThemeMode(activity) == ThemeManager.MODE_DYNAMIC
                                        || activity instanceof InCallActivity)
                        .build()
        );

        callingCardRepository = new CallingCardRepository(this);
        blockedNumbersRepository = new BlockedNumbersRepository(this);
        callNotesRepository = new CallNotesRepository(this);
        speedDialRepository = new SpeedDialRepository(this);
        quickReplyRepository = new QuickReplyRepository(this);
        privateSpaceRepository = new PrivateSpaceRepository(this);
        callReminderRepository = new CallReminderRepository(this);
        focusModeRepository = new FocusModeRepository(this);
        callerTagRepository = new CallerTagRepository(this);
        CallNotificationManager.ensureChannel(this);
    }

    public CallingCardRepository getCallingCardRepository() { return callingCardRepository; }
    public BlockedNumbersRepository getBlockedNumbersRepository() { return blockedNumbersRepository; }
    public CallNotesRepository getCallNotesRepository() { return callNotesRepository; }
    public SpeedDialRepository getSpeedDialRepository() { return speedDialRepository; }
    public QuickReplyRepository getQuickReplyRepository() { return quickReplyRepository; }
    public PrivateSpaceRepository getPrivateSpaceRepository() { return privateSpaceRepository; }
    public CallReminderRepository getCallReminderRepository() { return callReminderRepository; }
    public FocusModeRepository getFocusModeRepository() { return focusModeRepository; }
    public CallerTagRepository getCallerTagRepository() { return callerTagRepository; }
}
