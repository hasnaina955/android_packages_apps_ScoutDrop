package local.scout.drop;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.AdvertiseCallback;
import android.bluetooth.le.AdvertiseData;
import android.bluetooth.le.AdvertiseSettings;
import android.bluetooth.le.BluetoothLeAdvertiser;
import android.content.Context;
import android.util.Log;

/**
 * The BLE advert that makes a Mac or iPhone open its AirDrop port
 * (owly's BLE-1): Apple manufacturer data, AirDrop type 0x05, version 1,
 * zero hashes (Everyone mode). Counted, so a picker and a send can share it.
 */
final class Ble {
    private static int users;
    private static BluetoothLeAdvertiser advertiser;
    private static AdvertiseCallback callback;
    private static long startedAt;
    /** A stop sent before an async start completes is ignored and orphans the advert. */
    private static final long MIN_RESTART_MS = 3000;

    static synchronized String start(Context ctx) {
        if (users++ > 0) return null;
        return begin(ctx);
    }

    /**
     * Restart the advert so it reads as a new one (fresh BLE address). A Mac opens its AirDrop
     * listener when it sees a new AirDrop advert and closes it again within about a minute, so a
     * long-running advert stops waking it.
     */
    static synchronized void kick(Context ctx) {
        if (users == 0) return;
        if (callback != null && android.os.SystemClock.elapsedRealtime() - startedAt < MIN_RESTART_MS) return;
        try {
            if (advertiser != null && callback != null) advertiser.stopAdvertising(callback);
        } catch (Exception ignored) { }
        advertiser = null;
        callback = null;
        begin(ctx);
    }

    private static String begin(Context ctx) {
        try {
            BluetoothManager bm = ctx.getSystemService(BluetoothManager.class);
            BluetoothAdapter a = bm == null ? null : bm.getAdapter();
            if (a == null || !a.isEnabled()) return "Bluetooth is off: Apple devices may not wake up for AirDrop";
            advertiser = a.getBluetoothLeAdvertiser();
            if (advertiser == null) return "no BLE advertiser";
            byte[] body = {0x05, 0x12, 0, 0, 0, 0, 0, 0, 0, 0, 0x01, 0, 0, 0, 0, 0, 0, 0, 0, 0};
            AdvertiseSettings s = new AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
                .setConnectable(false).build();
            AdvertiseData d = new AdvertiseData.Builder().addManufacturerData(0x004c, body).build();
            callback = new AdvertiseCallback() {
                @Override public void onStartSuccess(AdvertiseSettings x) { Log.i(Owly.TAG, "BLE advert on"); }
                @Override public void onStartFailure(int e) { Log.w(Owly.TAG, "BLE advert failed " + e); }
            };
            advertiser.startAdvertising(s, d, callback);
            startedAt = android.os.SystemClock.elapsedRealtime();
            return null;
        } catch (SecurityException e) {
            return "Bluetooth permission missing";
        } catch (Exception e) {
            return "BLE: " + e.getMessage();
        }
    }

    /** Bluetooth came back on: the old advert died with the stack, so start again if in use. */
    static synchronized void onBluetoothOn(Context ctx) {
        if (users == 0) return;
        advertiser = null;
        callback = null;
        begin(ctx);
    }

    static synchronized void stop() {
        if (users == 0 || --users > 0) return;
        try {
            if (advertiser != null && callback != null) advertiser.stopAdvertising(callback);
        } catch (Exception ignored) { }
        advertiser = null;
        callback = null;
    }
}
