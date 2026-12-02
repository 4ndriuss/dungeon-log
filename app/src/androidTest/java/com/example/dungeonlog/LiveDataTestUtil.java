package com.example.dungeonlog;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.test.platform.app.InstrumentationRegistry;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Lightweight LiveData observation helper for Android instrumented tests using
 * {@link InstrumentationRegistry} and {@link CountDownLatch}, requiring no extra
 * test dependencies.
 */
public final class LiveDataTestUtil {

    private static final long DEFAULT_TIMEOUT_SECONDS = 5L;

    private LiveDataTestUtil() {
    }

    public static <T> T getOrAwaitValue(@NonNull LiveData<T> liveData) throws InterruptedException {
        return getOrAwaitValue(liveData, DEFAULT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }

    public static <T> T getOrAwaitValue(
            @NonNull LiveData<T> liveData,
            long timeout,
            @NonNull TimeUnit timeUnit
    ) throws InterruptedException {
        AtomicReference<T> data = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        Observer<T> observer = new Observer<T>() {
            @Override
            public void onChanged(T value) {
                data.set(value);
                latch.countDown();
                liveData.removeObserver(this);
            }
        };

        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> liveData.observeForever(observer));
        try {
            if (!latch.await(timeout, timeUnit)) {
                throw new AssertionError("LiveData value was never set within " + timeout + " " + timeUnit);
            }
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> liveData.removeObserver(observer));
        }
        return data.get();
    }
}
