package com.mgxarnab.pulsedial.data;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AppExecutors {

    private static final ExecutorService IO = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private AppExecutors() {}

    public static void io(Runnable task) {
        IO.execute(task);
    }

    public static void main(Runnable task) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            task.run();
        } else {
            MAIN.post(task);
        }
    }

    public static void mainDelayed(Runnable task, long delayMs) {
        MAIN.postDelayed(task, delayMs);
    }

    public static void removeMainCallbacks(Runnable task) {
        MAIN.removeCallbacks(task);
    }
}
