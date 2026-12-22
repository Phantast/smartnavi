package com.ilm.sandwich;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.firebase.analytics.FirebaseAnalytics;
import com.ilm.sandwich.sensors.Core;
import com.ilm.sandwich.tools.Config;
import com.ilm.sandwich.tools.ForegroundService;

/**
 * @author Christian Henke
 * https://smartnavi.app
 */
public class BackgroundService extends AppCompatActivity {

    // the following two are just that the following map (if user goes back) can get an actual position
    public static double sGeoLat;
    public static double sGeoLon;
    public static int steps = 0;
    static Location loc;
    static String mocLocationProvider;
    static String mocNetworkProvider;
    static LocationManager geoLocationManager;
    private FirebaseAnalytics mFirebaseAnalytics;
    Button serviceButton;
    private boolean shouldStart = true;
    private boolean pendingStart = false;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                // Start regardless - the service works without the permission,
                // but the notification will only be visible if granted
                if (pendingStart) {
                    pendingStart = false;
                    starte();
                }
            });


    // Google Play Services fused location (what Google Maps listens to). Mock mode stays on
    // only while this client lives, so keep one client for the whole background session.
    private static FusedLocationProviderClient fusedClient;
    private static boolean fusedMockOn = false;
    private static Context appContext;

    private static String[] mockProviders() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER,
                    LocationManager.FUSED_PROVIDER};
        }
        return new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER};
    }

    /**
     * Turn on all mock sources: the gps + network (+ fused on Android 12+) test providers and
     * the Play Services fused mock mode. Without the fused mock mode Google Maps keeps mixing in
     * real Wi-Fi/cell positions and drifts away after a few seconds.
     * Throws SecurityException if SmartNavi is not the chosen mock location app.
     */
    static void enableMockProviders() {
        mocLocationProvider = LocationManager.GPS_PROVIDER;
        mocNetworkProvider = LocationManager.NETWORK_PROVIDER;
        // gps first: if this throws SecurityException the caller shows the developer settings dialog
        addOneTestProvider(LocationManager.GPS_PROVIDER, true);
        for (String p : mockProviders()) {
            if (p.equals(LocationManager.GPS_PROVIDER)) continue;
            try {
                addOneTestProvider(p, false);
            } catch (Exception e) {
                if (BuildConfig.debug) Log.i("Location-Status", "Could not mock " + p + ": " + e.getMessage());
            }
        }
        setFusedMockMode(true);
    }

    private static void addOneTestProvider(String provider, boolean gpsLike) {
        try {
            // a provider left over from an earlier run would make addTestProvider fail on old Androids
            geoLocationManager.removeTestProvider(provider);
        } catch (Exception ignored) {
        }
        geoLocationManager.addTestProvider(provider, false, false, false, false,
                gpsLike, gpsLike, gpsLike, 1 /* power low */, 1 /* accuracy fine */);
        geoLocationManager.setTestProviderEnabled(provider, true);
    }

    @SuppressLint("MissingPermission")
    private static void setFusedMockMode(boolean on) {
        try {
            if (on) {
                if (appContext == null) return;
                if (fusedClient == null) {
                    fusedClient = LocationServices.getFusedLocationProviderClient(appContext);
                }
                fusedClient.setMockMode(true);
                fusedMockOn = true;
            } else if (fusedClient != null) {
                fusedClient.setMockMode(false);
                fusedMockOn = false;
            }
        } catch (Exception e) {
            // SecurityException if not the mock location app, or Play Services missing
            fusedMockOn = false;
            if (BuildConfig.debug) Log.i("Location-Status", "Fused mock mode " + on + " failed: " + e.getMessage());
        }
    }

    public static void pauseFakeProvider() {
        if (BuildConfig.debug)
            Log.i("Location-Status", "pause Fake Provider");
        removeAllTestProviders();
    }

    public static void reactivateFakeProvider() {
        if (BuildConfig.debug)
            Log.i("Location-Status", "reactivate Fake Provider");
        try {
            enableMockProviders();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static Location buildFakeLocation(String provider) {
        Location l = new Location(provider);
        l.setAccuracy(1);
        l.setAltitude(Core.altitude);
        l.setLatitude(Core.startLat);
        l.setLongitude(Core.startLon);
        l.setSpeed(0.8f);
        l.setBearing((float) Core.azimuth);
        l.setTime(System.currentTimeMillis());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            l.setSpeedAccuracyMetersPerSecond(0.01f);
            l.setBearingAccuracyDegrees(1);
            l.setVerticalAccuracyMeters(1);
        }
        l.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
        return l;
    }

    @SuppressLint({"NewApi", "MissingPermission"})
    public static void newFakePosition() {
        // Write positions to variables so the map can pick them up when called again
        sGeoLat = Core.startLat;
        sGeoLon = Core.startLon;
        steps = Core.stepCounter;
        if (geoLocationManager == null) return;

        loc = buildFakeLocation(mocLocationProvider != null ? mocLocationProvider : LocationManager.GPS_PROVIDER);

        // Feed every mocked provider the same position (fresh time stamps each call)
        for (String p : mockProviders()) {
            try {
                geoLocationManager.setTestProviderLocation(p, buildFakeLocation(p));
            } catch (Exception e) {
                // provider not mocked (yet), ignore
            }
        }
        if (fusedMockOn && fusedClient != null) {
            try {
                fusedClient.setMockLocation(buildFakeLocation("fused"));
            } catch (Exception e) {
                if (BuildConfig.debug) Log.i("Location-Status", "Fused mock location failed: " + e.getMessage());
            }
        }

        if (BuildConfig.debug) {
            Log.i("Location-Status", "New Fake Position: " + loc.toString());
        }
    }


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_backgroundservice);

        // Set up custom top bar
        View topbarRoot = findViewById(R.id.topbar_root);
        TextView topbarTitle = findViewById(R.id.topbar_title);
        ImageButton topbarBack = findViewById(R.id.topbar_back);
        topbarTitle.setText(getResources().getString(R.string.tx_64));
        topbarBack.setOnClickListener(v -> {
            if (!shouldStart) {
                stop();
            } else {
                finish();
            }
        });

        // Handle edge-to-edge insets
        ViewCompat.setOnApplyWindowInsetsListener(topbarRoot, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars());
            v.setPadding(v.getPaddingLeft(), insets.top, v.getPaddingRight(), v.getPaddingBottom());
            return windowInsets;
        });

        geoLocationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

        mFirebaseAnalytics = FirebaseAnalytics.getInstance(this);

        // Sync state: if the service is already active (e.g. activity recreated), reflect that
        if (Config.backgroundServiceActive) {
            shouldStart = false;
        }

        // Reactivate sensors so step detection continues while this activity is in foreground
        try {
            GoogleMap.reactivateSensorsForBackgroundService();
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Unfortunately the background service is not supported on your device.", Toast.LENGTH_LONG).show();
            cleanupAndFinish();
            return;
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (!shouldStart) {
                    stop();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        serviceButton = findViewById(R.id.button1);
        com.ilm.sandwich.ui.UiStyle.padBottom(findViewById(R.id.buttonField));
        serviceButton.setOnClickListener(v -> {
            if (shouldStart) {
                startWithPermissionCheck();
            } else {
                stop();
            }
        });

        updateButtonText();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Sync state in case user returned from developer settings after enabling mock locations
        if (Config.backgroundServiceActive) {
            shouldStart = false;
        }
        updateButtonText();
    }

    private void updateButtonText() {
        if (shouldStart) {
            serviceButton.setText(getResources().getString(R.string.tx_74));
        } else {
            serviceButton.setText(getResources().getString(R.string.tx_69));
        }
    }

    private void startWithPermissionCheck() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                pendingStart = true;
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                return;
            }
        }
        starte();
    }

    public void starte() {
        try {
            appContext = getApplicationContext();
            enableMockProviders();
            // first position right away, so Maps never sees a gap
            newFakePosition();

            shouldStart = false;
            updateButtonText();
            Config.backgroundServiceActive = true;

            mFirebaseAnalytics.logEvent("BackgroundService_Start_Success", null);

            Intent intent = new Intent(this, ForegroundService.class);
            intent.setAction(ForegroundService.ACTION_START_FOREGROUND_SERVICE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }

            Intent startMain = new Intent(Intent.ACTION_MAIN);
            startMain.addCategory(Intent.CATEGORY_HOME);
            startMain.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(startMain);

        } catch (SecurityException sece) {
            int devSettingsEnabled = Settings.Secure.getInt(this.getContentResolver(),
                    Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0);
            if (devSettingsEnabled == 1) {
                mFirebaseAnalytics.logEvent("BackgroundService_Start_Err_DevEnabled", null);
                final Dialog dialog1 = com.ilm.sandwich.ui.UiStyle.dialog(BackgroundService.this,
                        R.layout.dialog1, getResources().getString(R.string.tx_44));
                dialog1.setCancelable(true);
                dialog1.show();

                Button cancel2 = dialog1.findViewById(R.id.dialogCancelMock);
                cancel2.setOnClickListener(v -> dialog1.dismiss());

                Button settings2 = dialog1.findViewById(R.id.dialogSettingsMock);
                settings2.setOnClickListener(v -> {
                    try {
                        startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
                    } catch (android.content.ActivityNotFoundException ae) {
                        ae.printStackTrace();
                    }
                    dialog1.dismiss();
                });
            } else {
                mFirebaseAnalytics.logEvent("BackgroundService_Start_Err_DevDisabled", null);
                final Dialog dialog2 = com.ilm.sandwich.ui.UiStyle.dialog(BackgroundService.this,
                        R.layout.dialog2, getResources().getString(R.string.tx_104));
                dialog2.setCancelable(true);
                dialog2.show();

                Button cancel3 = dialog2.findViewById(R.id.dialogCancelDevSett);
                cancel3.setOnClickListener(v -> dialog2.dismiss());

                Button settings3 = dialog2.findViewById(R.id.dialogSettingsDevSett);
                settings3.setOnClickListener(v -> {
                    try {
                        startActivity(new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS));
                    } catch (android.content.ActivityNotFoundException ae2) {
                        ae2.printStackTrace();
                    }
                    dialog2.dismiss();
                });
            }
            updateButtonText();
        } catch (IllegalArgumentException e) {
            e.printStackTrace();
        }
    }

    public void stop() {
        mFirebaseAnalytics.logEvent("BackgroundService_Stop", null);

        // Stop the foreground service
        Intent serviceIntent = new Intent(this, ForegroundService.class);
        stopService(serviceIntent);

        // Cancel any pending callbacks
        GoogleMap.cancelPendingCallbacks();

        Config.backgroundServiceActive = false;
        shouldStart = true;

        removeAllTestProviders();

        Toast.makeText(this, getResources().getString(R.string.tx_70), Toast.LENGTH_LONG).show();
        finish();
    }

    private void cleanupAndFinish() {
        removeAllTestProviders();
        finish();
    }

    private static void removeAllTestProviders() {
        setFusedMockMode(false);
        if (geoLocationManager == null) return;
        for (String p : mockProviders()) {
            try {
                geoLocationManager.setTestProviderEnabled(p, false);
            } catch (Exception e) {
                // not mocked
            }
            try {
                geoLocationManager.removeTestProvider(p);
            } catch (Exception e) {
                // not mocked
            }
        }
    }

}
