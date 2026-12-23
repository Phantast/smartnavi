package com.ilm.sandwich;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Dialog;
import android.widget.FrameLayout;
import android.view.Gravity;
import android.util.TypedValue;
import android.graphics.drawable.GradientDrawable;
import android.view.ContextThemeWrapper;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;
import android.text.Html;
import android.text.Spanned;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.Window;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.cardview.widget.CardView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.WindowCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.CameraPosition;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.android.libraries.places.api.Places;
import com.google.android.libraries.places.api.model.Place;
import com.google.android.libraries.places.api.model.RectangularBounds;
import com.google.android.libraries.places.api.model.AutocompletePrediction;
import com.google.android.libraries.places.api.model.AutocompleteSessionToken;
import com.google.android.libraries.places.api.net.FetchPlaceRequest;
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest;
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsResponse;
import com.google.android.libraries.places.api.net.PlacesClient;
import com.google.android.gms.tasks.Tasks;
import com.ilm.sandwich.tools.PlaceSearch;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.analytics.FirebaseAnalytics;
import com.google.firebase.remoteconfig.FirebaseRemoteConfig;
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings;
import com.ilm.sandwich.fragments.RatingFragment;
import com.ilm.sandwich.fragments.TutorialFragment;
import com.ilm.sandwich.sensors.Core;
import com.ilm.sandwich.tools.Config;
import com.ilm.sandwich.tools.PolylineDecoder;
import com.ilm.sandwich.tools.RouteManager;
import com.ilm.sandwich.tools.NavRoute;
import com.ilm.sandwich.ui.NavigationController;
import com.ilm.sandwich.tools.Locationer;
import com.ilm.sandwich.tools.MySupportMapFragment;
import com.ilm.sandwich.tools.TouchableWrapper;
import com.ilm.sandwich.ui.MapViewModel;

import androidx.lifecycle.ViewModelProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * MapActivitiy for Google Maps
 *
 * @author Christian Henke
 * https://smartnavi.app
 */
public class GoogleMap extends AppCompatActivity implements Locationer.onLocationUpdateListener,
        OnMapReadyCallback, TutorialFragment.onTutorialFinishedListener, Core.onStepUpdateListener, RatingFragment.onRatingFinishedListener {

    public static double destLat;
    public static double destLon;
    public static boolean followMe;
    public static boolean vibration;
    public static boolean satelliteView;
    public static Bitmap drawableDest;
    public static Core mCore;
    public static boolean backgroundServiceShallBeOnAgain = false;
    public static String uid;
    public static boolean userHasSetByTouch = false;
    private static Handler mainHandler = new Handler(android.os.Looper.getMainLooper());
    static boolean uTaskIsOn;
    static LatLng longpressLocation;
    private static int stepCounterOld = 1;
    private static int now = 0;
    private static LatLng startLatLng;
    private static LatLng destLatLng;
    private static float oldZoomLevel;
    private static Marker currentPosition;
    private static Marker current_position_anim_ohne;
    private static Marker[] actualMarker = new Marker[1];
    private static boolean brightPoint;
    private static Marker destMarker;
    private static boolean routeHasBeenDrawn = false;
    private static int routeParts = 0;
    private static Marker longPressMarker;
    private static boolean userSwitchedGps = false;
    public double[] gp2Latk = new double[31];
    public double[] gp2Lonk = new double[31];
    public boolean waitedAtStart = false;
    public int counterRouteComplexity = 0;
    public boolean speechOutput;
    ListView list;
    String language;
    TextToSpeech mTts;
    ProgressBar mProgressBar;
    int phases;
    int segmentCounter;
    TutorialFragment tutorialFragment;
    /** 3.0.0: true once the location is allowed and the map/location parts are started (only once). */
    private boolean locationReady = false;
    /** 3.0.0: the "SmartNavi needs your location" screen, null when not shown. */
    private View locationCard;
    RatingFragment ratingFragment;
    private MapViewModel viewModel;
    private FirebaseAnalytics mFirebaseAnalytics;
    private com.google.android.gms.maps.GoogleMap map;
    private final ExecutorService routeExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService searchExecutor = Executors.newSingleThreadExecutor();
    private PlacesClient placesClient;
    private AutocompleteSessionToken searchSessionToken;
    private int searchGeneration = 0;
    private Locationer mLocationer;
    private boolean knownReasonForBreak = false;
    private boolean finishedTalking = false;
    private boolean listVisible = false;
    private FloatingActionButton fab;
    // SmartNavi 2.6 navigation screen
    private NavigationController nav;
    private String pendingDestName;
    private boolean pendingAutoStart = false;
    private int insetTop = 0, insetBottom = 0;

    public static double computeDistanz(double lat, double lon) {
        // Entfernung bzw. Distanz zur eigenen aktuellen Position
        double mittellat2 = Math.toRadians((Core.startLat + lat) / 2);
        double distanceLongitude = 111.3 * Math.cos(mittellat2);
        double dlat2 = 111.3 * (Core.startLat - lat);
        double dlon2 = distanceLongitude * (Core.startLon - lon);
        return Math.sqrt(dlat2 * dlat2 + dlon2 * dlon2); //in km air distance
    }

    public void setPosition(boolean follow) {
        startLatLng = new LatLng(Core.startLat, Core.startLon);
        try {
            actualMarker[0].setPosition(startLatLng);
        } catch (Exception e) {
            e.printStackTrace();
        }
        if (nav != null) nav.onPosition(Core.startLat, Core.startLon);
        if (follow && nav != null && nav.isActive()) {
            map.animateCamera(CameraUpdateFactory.newCameraPosition(followCamera(startLatLng, map.getCameraPosition().zoom)));
        } else if (follow) {
            if (Core.lastErrorGPS < 100) {
                map.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.fromLatLngZoom(startLatLng, 18.0F)));
            } else if (Core.lastErrorGPS < 231) {
                map.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.fromLatLngZoom(startLatLng, 17.0F)));
            } else if (Core.lastErrorGPS < 401) {
                map.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.fromLatLngZoom(startLatLng, 16.0F)));
            } else if (Core.lastErrorGPS < 801) {
                map.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.fromLatLngZoom(startLatLng, 15.0F)));
            } else if (Core.lastErrorGPS < 1501) {
                map.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.fromLatLngZoom(startLatLng, 14.0F)));
            } else {
                map.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.fromLatLngZoom(startLatLng, map.getCameraPosition().zoom)));
            }
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_googlemap);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        // Set up floating search bar
        CardView searchBarCard = findViewById(R.id.searchBarCard);
        TextView searchBarText = findViewById(R.id.searchBarText);
        ImageButton searchBarOverflow = findViewById(R.id.searchBarOverflow);

        // Clicking the search bar or its text opens Places Autocomplete
        View.OnClickListener searchClickListener = v -> {
            knownReasonForBreak = true;
            autoCompleteSearch();
        };
        searchBarCard.setOnClickListener(searchClickListener);
        searchBarText.setOnClickListener(searchClickListener);

        // Overflow menu (3-dot icon) shows popup with all menu items
        searchBarOverflow.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(GoogleMap.this, v);
            popup.getMenu().add(0, 1, 0, getResources().getString(R.string.tx_64));  // Background Service
            popup.getMenu().add(0, 2, 1, getResources().getString(R.string.tx_90));  // Offline Maps
            popup.getMenu().add(0, 3, 2, getResources().getString(R.string.tx_15));  // Settings
            popup.getMenu().add(0, 4, 3, getResources().getString(R.string.tx_50));  // Tutorial
            popup.getMenu().add(0, 5, 4, getResources().getString(R.string.tx_65));  // About
            popup.setOnMenuItemClickListener(item -> {
                switch (item.getItemId()) {
                    case 1:
                        knownReasonForBreak = true;
                        startActivity(new Intent(GoogleMap.this, BackgroundService.class));
                        return true;
                    case 2:
                        startActivity(new Intent(GoogleMap.this, Webview.class));
                        return true;
                    case 3:
                        knownReasonForBreak = true;
                        startActivity(new Intent(GoogleMap.this, Settings.class));
                        return true;
                    case 4:
                        FragmentManager fm = getSupportFragmentManager();
                        FragmentTransaction ft = fm.beginTransaction();
                        map.getUiSettings().setAllGesturesEnabled(false);
                        tutorialFragment = new TutorialFragment();
                        ft.add(R.id.coordinatorRoot, tutorialFragment).commit();
                        // Hide search bar while tutorial is showing
                        CardView sb = findViewById(R.id.searchBarCard);
                        if (sb != null) sb.setVisibility(View.GONE);
                        return true;
                    case 5:
                        knownReasonForBreak = true;
                        startActivity(new Intent(GoogleMap.this, Info.class));
                        return true;
                }
                return false;
            });
            popup.show();
        });

        // Handle edge-to-edge insets: push search bar below the status bar
        ViewCompat.setOnApplyWindowInsetsListener(searchBarCard, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars());
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            int extraTopDp = 20;
            float density = getResources().getDisplayMetrics().density;
            lp.topMargin = insets.top + (int) (extraTopDp * density);
            v.setLayoutParams(lp);
            return windowInsets;
        });

        // Handle navigation bar insets for the FAB
        FloatingActionButton fabView = findViewById(R.id.fab);
        if (fabView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(fabView, (v, windowInsets) -> {
                Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars());
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
                lp.bottomMargin = insets.bottom + 16;
                v.setLayoutParams(lp);
                return windowInsets;
            });
        }

        // Handle navigation bar insets for the bottom info bar spacer
        View navBarSpacer = findViewById(R.id.mapTextNavBarSpacer);
        if (navBarSpacer != null) {
            ViewCompat.setOnApplyWindowInsetsListener(navBarSpacer, (v, windowInsets) -> {
                Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars());
                ViewGroup.LayoutParams lp = v.getLayoutParams();
                lp.height = insets.bottom;
                v.setLayoutParams(lp);
                return windowInsets;
            });
        }

        View navOverlay = findViewById(R.id.navOverlay);
        if (navOverlay != null) {
            ViewCompat.setOnApplyWindowInsetsListener(navOverlay, (v, windowInsets) -> {
                Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
                insetTop = bars.top;
                insetBottom = bars.bottom;
                if (nav != null) nav.setInsets(insetTop, insetBottom);
                return windowInsets;
            });
        }

        viewModel = new ViewModelProvider(this).get(MapViewModel.class);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (routeHasBeenDrawn) {
                    clearRoute();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        // Obtain the FirebaseAnalytics instance.
        mFirebaseAnalytics = FirebaseAnalytics.getInstance(this);
        FirebaseRemoteConfig mFirebaseRemoteConfig = FirebaseRemoteConfig.getInstance();
        if (!BuildConfig.DEBUG) {
            mFirebaseRemoteConfig.fetch(1);
            mFirebaseRemoteConfig.activate();
        }
        FirebaseRemoteConfigSettings configSettings = new FirebaseRemoteConfigSettings.Builder()
                .setMinimumFetchIntervalInSeconds(BuildConfig.DEBUG ? 0 : 3600)
                .build();
        mFirebaseRemoteConfig.setConfigSettingsAsync(configSettings);
        mFirebaseRemoteConfig.fetchAndActivate().addOnCompleteListener(this, task -> {
            if (task.isSuccessful()) {
                Log.d("Firebase", "Config params updated: " + task.getResult());
            } else {
                Log.d("Firebase", "Fetch failed");
            }
        });

        fab = findViewById(R.id.fab);
        if (fab != null) {
            fab.setOnClickListener(v -> {
                try {
                    list = findViewById(R.id.liste);
                    if (list != null && list.getVisibility() == View.VISIBLE)
                        list.setVisibility(View.INVISIBLE);
                } catch (Exception e) {
                    e.printStackTrace();
                }
                setFollowOn();
            });
        }

        // 3.0.0: first use explains SmartNavi BEFORE Android asks for the location,
        // and a refused location gets its own screen (why + how to allow it).
        if (hasFineLocation()) {
            proceedOnCreate();
        } else if (getSharedPreferences(getPackageName() + "_preferences", MODE_PRIVATE)
                .getString("step_length", null) == null) {
            showFirstUseBeforeLocation();
        } else {
            requestLocation();
        }
    }

    private boolean hasFineLocation() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasCoarseLocation() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Android 12+ needs FINE and COARSE in the same request (FINE alone is ignored there). */
    private void requestLocation() {
        ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                Config.PERMISSION_REQUEST_FINE_LOCATION);
    }

    private void setSearchBarVisible(boolean visible) {
        CardView sb = findViewById(R.id.searchBarCard);
        if (sb != null) sb.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    /** First start without location: show the 2 first-use pages, then ask (onTutorialFinished). */
    private void showFirstUseBeforeLocation() {
        if (getSupportFragmentManager().findFragmentById(R.id.coordinatorRoot) instanceof TutorialFragment) {
            tutorialFragment = (TutorialFragment) getSupportFragmentManager().findFragmentById(R.id.coordinatorRoot);
        } else {
            tutorialFragment = new TutorialFragment();
            getSupportFragmentManager().beginTransaction()
                    .add(R.id.coordinatorRoot, tutorialFragment).commitAllowingStateLoss();
        }
        setSearchBarVisible(false);
    }

    /** Location refused: explain why SmartNavi needs it and how to allow it. */
    private void showLocationCard() {
        com.ilm.sandwich.ui.LocationGate.State state = com.ilm.sandwich.ui.LocationGate.classify(
                hasFineLocation(), hasCoarseLocation(),
                ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.ACCESS_FINE_LOCATION));
        if (state == com.ilm.sandwich.ui.LocationGate.State.GRANTED) {
            hideLocationCard();
            proceedOnCreate();
            return;
        }
        if (locationCard == null) {
            ViewGroup root = findViewById(R.id.coordinatorRoot);
            locationCard = getLayoutInflater().inflate(R.layout.view_location_needed, root, false);
            root.addView(locationCard, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            com.ilm.sandwich.ui.UiStyle.padSystemBars(locationCard);
            locationCard.findViewById(R.id.locationClose).setOnClickListener(v -> finish());
        }
        boolean approximate = com.ilm.sandwich.ui.LocationGate.isApproximate(state);
        final boolean settingsNeeded = com.ilm.sandwich.ui.LocationGate.needsSettings(state);
        ((TextView) locationCard.findViewById(R.id.locationMain)).setText(approximate ? R.string.loc_main_precise : R.string.loc_main);
        ((TextView) locationCard.findViewById(R.id.locationWhy)).setText(approximate ? R.string.loc_why_precise : R.string.loc_why);
        ((TextView) locationCard.findViewById(R.id.locationSteps)).setText(
                androidx.core.text.HtmlCompat.fromHtml(getString(R.string.loc_steps), androidx.core.text.HtmlCompat.FROM_HTML_MODE_LEGACY));
        locationCard.findViewById(R.id.locationStepsBox).setVisibility(settingsNeeded ? View.VISIBLE : View.GONE);
        Button primary = locationCard.findViewById(R.id.locationPrimary);
        primary.setText(settingsNeeded ? R.string.loc_btn_settings : R.string.loc_btn_allow);
        primary.setOnClickListener(v -> {
            if (settingsNeeded) {
                mFirebaseAnalytics.logEvent("Location_Open_Settings", null);
                Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.fromParts("package", getPackageName(), null));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    startActivity(intent);
                } catch (Exception e) {
                    startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
                }
            } else {
                requestLocation();
            }
        });
        locationCard.setVisibility(View.VISIBLE);
        setSearchBarVisible(false);
    }

    private void hideLocationCard() {
        if (locationCard != null) {
            ((ViewGroup) locationCard.getParent()).removeView(locationCard);
            locationCard = null;
        }
        setSearchBarVisible(true);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != Config.PERMISSION_REQUEST_FINE_LOCATION) return;
        // Ask Android itself (the result arrays are empty when the request was cancelled)
        if (hasFineLocation()) {
            mFirebaseAnalytics.logEvent("Granted_Google_Location", null);
            hideLocationCard();
            proceedOnCreate();
        } else {
            mFirebaseAnalytics.logEvent(hasCoarseLocation() ? "Approximate_Google_Location" : "Denied_Google_Location", null);
            showLocationCard();
        }
    }

    private void proceedOnCreate() {
        if (locationReady) return;
        locationReady = true;
        mLocationer = new Locationer(GoogleMap.this);

        MySupportMapFragment mapFragment = (MySupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.googlemap_fragment);
        mapFragment.getMapAsync(this);
        if (mapFragment.mTouchView != null) {
            mapFragment.mTouchView.setOnMapTouchListener(() -> onMapTouch());
        }
    }

    @Override
    public void onMapReady(com.google.android.gms.maps.GoogleMap googleMap) {

        map = googleMap;
        try {
            map.setMyLocationEnabled(false);
        } catch (SecurityException e) {
            e.printStackTrace();
        }

        map.setIndoorEnabled(true);
        map.getUiSettings().setCompassEnabled(false);
        map.setBuildingsEnabled(true);
        map.setOnMarkerClickListener(marker -> true); // suppress default marker info window

        map.setOnMapLongClickListener(arg0 -> {
            mFirebaseAnalytics.logEvent("Longpress_Map", null);
            longpressLocation = arg0;
            if (longPressMarker != null && longPressMarker.isVisible()) {
                longPressMarker.remove();
            }
            longPressMarker = map.addMarker(new MarkerOptions().position(longpressLocation).icon(BitmapDescriptorFactory.fromBitmap(drawableDest))
                    .anchor(0.5F, 1.0F));
            showLongPressList();
        });

        map.setOnMapClickListener(arg0 -> {
            if (listVisible) {
                longpressLocation = arg0;
                longPressMarker.remove();
                list.setVisibility(View.INVISIBLE);
                listVisible = false;
            }
        });

        drawableDest = BitmapFactory.decodeResource(getResources(), R.drawable.finish2);

        map.setIndoorEnabled(true);
        map.getUiSettings().setMapToolbarEnabled(false);
        nav = new NavigationController(this, map, navHost);
        nav.setInsets(insetTop, insetBottom);


        //Check if magnetic sensor is existing. If not: Warn user!
        try {
            SensorManager mSensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
            mSensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD).getName();
        } catch (Exception e) {
            TextView mapText = findViewById(R.id.mapText);
            if (mapText != null) {
                mapText.setText(getResources().getString(R.string.tx_43));
            }
            View container = findViewById(R.id.mapTextContainer);
            if (container != null) {
                container.setVisibility(View.VISIBLE);
            }
        }

        TextView mapText = findViewById(R.id.mapText);
        if (mapText != null) {
            mapText.setSingleLine(false);
        }
        View container = findViewById(R.id.mapTextContainer);
        if (container != null) {
            container.setVisibility(View.INVISIBLE);
        }

        language = Locale.getDefault().getLanguage();

        com.ilm.sandwich.tools.PreferencesHelper.putBoolean(this, "follow", true);
        SharedPreferences settings = getSharedPreferences(getPackageName() + "_preferences", MODE_PRIVATE);

        uid = settings.getString("uid", "0");
        if (uid.equalsIgnoreCase("0")) {
            String neuUID = "" + (1 + (int) (Math.random() * ((10000000 - 1) + 1)));
            com.ilm.sandwich.tools.PreferencesHelper.putString(this, "uid", neuUID);
            uid = settings.getString("uid", "0");
        }

        // Initialize ViewModel UI state from preferences
        viewModel.setSatelliteView(settings.getBoolean("view", false));
        viewModel.setSpeechOutput(settings.getBoolean("language", false));
        viewModel.setVibration(settings.getBoolean("vibration", true));
        viewModel.setAutocorrectEnabled(settings.getBoolean("autocorrect", false));

        // Observe satellite view changes
        viewModel.getSatelliteView().observe(this, isSatellite -> {
            satelliteView = isSatellite;
            if (map != null) {
                map.setMapType(isSatellite
                        ? com.google.android.gms.maps.GoogleMap.MAP_TYPE_HYBRID
                        : com.google.android.gms.maps.GoogleMap.MAP_TYPE_NORMAL);
            }
        });

        // Observe speech/vibration so instance fields stay in sync
        viewModel.getSpeechOutput().observe(this, value -> speechOutput = value);
        viewModel.getVibration().observe(this, value -> vibration = value);

        createAllMarkersInvisible();

        String stepLengthString = settings.getString("step_length", null);
        if (stepLengthString != null) {
            float parsed = com.ilm.sandwich.tools.StepLengthCalculator.calculateStepLength(stepLengthString);
            if (parsed > 0) {
                Core.stepLength = parsed;
                if (BuildConfig.DEBUG) Log.i("Step length", "Step length = " + Core.stepLength);
            }
        } else {
            map.getUiSettings().setAllGesturesEnabled(false);
            FragmentManager fragmentManager = getSupportFragmentManager();
            FragmentTransaction fragmentTransaction = fragmentManager.beginTransaction();
            tutorialFragment = new TutorialFragment();
            fragmentTransaction.add(R.id.coordinatorRoot, tutorialFragment);
            fragmentTransaction.commitAllowingStateLoss();
            // Hide search bar while tutorial is showing
            CardView sb = findViewById(R.id.searchBarCard);
            if (sb != null) sb.setVisibility(View.GONE);
        }

        mTts = new TextToSpeech(GoogleMap.this, null);
        mTts.setLanguage(Locale.getDefault());

        // onLongPress Auswahl-Liste
        list = findViewById(R.id.liste);
        if (list != null) {
            list.setVisibility(View.INVISIBLE);
        }
        list.setOnItemClickListener((arg0, arg1, arg2, arg3) -> {
            if (arg2 == 0) {
                setHome();
                mFirebaseAnalytics.logEvent("SetPosition_after_Longpress", null);
                list.setVisibility(View.INVISIBLE);
                listVisible = false;
                longPressMarker.remove();
                positionUpdate();
            } else {
                fingerDestination(longpressLocation);
                mFirebaseAnalytics.logEvent("SetDestination_after_Longpress", null);
                list.setVisibility(View.INVISIBLE);
                listVisible = false;
                longPressMarker.remove();
            }
        });
        // Rate App show for debugging
        //showRateDialog();
        // Rate App live
        appRateDialog();
    }

    public void onMapTouch() {
        if (followMe)
            setFollowOff();
    }

    // --- Public methods replacing the old listHandler message bus ---

    /** Show the long-press context list (was msg 2) */
    public void showLongPressList() {
        list.setVisibility(View.VISIBLE);
        mainHandler.postDelayed(() -> listVisible = true, 1200);
    }

    /** Enable autocorrect (was msg 6). Safe to call from other activities with a delay. */
    public static void enableAutocorrectDelayed(long delayMs) {
        mainHandler.postDelayed(() -> {
            if (mCore != null) mCore.enableAutocorrect();
        }, delayMs);
    }

    /** Disable autocorrect (was msg 7) */
    public static void disableAutocorrect() {
        mainHandler.post(() -> {
            if (mCore != null) mCore.disableAutocorrect();
        });
    }

    /** Reactivate sensors for background service (was msg 10) */
    public static void reactivateSensorsForBackgroundService() {
        if (mCore != null) {
            mCore.reactivateSensors();
            if (BuildConfig.DEBUG)
                Log.i("SmartNavi", "Reactivate Sensors because Background service is running.");
        }
    }

    /** Reset camera north and restart follow mode after route animation (was msg 11) */
    private void resetCameraAndFollow() {
        setFollowOn();
        startLatLng = new LatLng(Core.startLat, Core.startLon);
        CameraPosition currentPlace = new CameraPosition.Builder().target(startLatLng).bearing(0.0F).tilt(0.0F).zoom(19).build();
        map.animateCamera(CameraUpdateFactory.newCameraPosition(currentPlace));
        mainHandler.postDelayed(() -> followMe = true, 1500);
    }

    /** Cancel all pending handler callbacks */
    public static void cancelPendingCallbacks() {
        mainHandler.removeCallbacksAndMessages(null);
    }


    @Override
    public void onLocationUpdate(int event) {
        switch (event) {
            case 0:
                // First Position from the Locationer
                startLatLng = new LatLng(Core.startLat, Core.startLon);
                setFirstPosition();
                foreignIntent();
                // start Autocorrect if user wants it
                enableAutocorrectDelayed(0);
                mProgressBar = findViewById(R.id.progressBar1);
                if (mProgressBar != null) {
                    mProgressBar.setVisibility(View.VISIBLE);
                }
                break;
            case 5:
                showGPSDialog();
                break;
            case 8:
                Core.setLocation(Locationer.startLat, Locationer.startLon);
                mLocationer.stopAutocorrect();
                if (backgroundServiceShallBeOnAgain) {
                    Config.backgroundServiceActive = true;
                    BackgroundService.reactivateFakeProvider();
                }
                break;
            case 12:
                // message from Locationer
                mProgressBar = findViewById(R.id.progressBar1);
                if (mProgressBar != null) {
                    mProgressBar.setVisibility(View.GONE);
                }
                break;
            case 14:
                // next position from Locationer
                setPosition(true);
        }
    }

    public void createAllMarkersInvisible() {
        LatLng northPoleHideout = new LatLng(90.0D, 0.0D);

        destMarker = map.addMarker(new MarkerOptions().position(northPoleHideout).icon(BitmapDescriptorFactory.fromBitmap(drawableDest)));
        destMarker.setVisible(false);

        currentPosition = map.addMarker(new MarkerOptions().position(northPoleHideout)
                .icon(BitmapDescriptorFactory.fromResource(R.drawable.ic_maps_indicator_current_position_ohne)).anchor(0.5f, 0.5f).flat(true).zIndex(5));
        currentPosition.setVisible(false);

        current_position_anim_ohne = map.addMarker(new MarkerOptions().position(northPoleHideout)
                .icon(BitmapDescriptorFactory.fromResource(R.drawable.ic_maps_indicator_current_position_anim_ohne)).anchor(0.5f, 0.5f).flat(true).zIndex(5));
        current_position_anim_ohne.setVisible(false);
    }

    public void foreignIntent() {
        try {
            String[] requestArray1;
            String[] requestArray2;

            String requestString = this.getIntent().getDataString();
            if (requestString != null) {
                if (requestString.contains("google.navigation")) {
                    requestArray1 = requestString.split("&q=");
                    requestArray1 = requestArray1[0].split("%2C");
                    destLon = Float.parseFloat(requestArray1[1]);
                    requestArray2 = requestArray1[0].split("ll=");
                    destLat = Float.parseFloat(requestArray2[1]);
                } else if (requestString.contains("http://maps.google")) {
                    String[] requestArray3;
                    String[] requestArray4;

                    if (requestString.contains("?saddr=")) {
                        // Variante 1:
                        // "http://maps.google.com/maps?saddr=50.685053,10.910772&daddr=50.689308,10.932552";
                        requestArray1 = requestString.split("saddr=");
                        requestArray2 = requestArray1[1].split("&daddr=");

                        requestArray3 = requestArray2[0].split(",");
                        Core.startLat = Float.parseFloat(requestArray3[0]);
                        Core.startLon = Float.parseFloat(requestArray3[1]);

                        requestArray4 = requestArray2[1].split(",");
                        destLat = Float.parseFloat(requestArray4[0]);
                        destLon = Float.parseFloat(requestArray4[1]);
                        // Deactivate Locationer, because startPosition is within Request
                        try {
                            mLocationer.deactivateLocationer();
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    } else if (requestString.contains("?daddr=")) {
                        // Variante 2 :
                        // "http://maps.google.com/maps?daddr=50.685053,10.910772&saddr=50.689308,10.932552";
                        requestArray1 = requestString.split("daddr=");
                        if (requestString.contains("saddr=")) {
                            requestArray2 = requestArray1[1].split("&saddr=");

                            requestArray3 = requestArray2[0].split(",");
                            destLat = Float.parseFloat(requestArray3[0]);
                            destLon = Float.parseFloat(requestArray3[1]);

                            requestArray4 = requestArray2[1].split(",");
                            Core.startLat = Float.parseFloat(requestArray4[0]);
                            Core.startLon = Float.parseFloat(requestArray4[1]);
                            // Locationer ausmachen, weil StartPosition ja mitgegeben wurde
                            try {
                                mLocationer.deactivateLocationer();
                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                        } else {
                            //In case that ?daddr has been sent, but now startLocation
                            // Variante 3 :
                            // "http://maps.google.com/maps?daddr=50.685053,10.910772"
                            requestArray3 = requestArray1[1].split(",");
                            destLat = Float.parseFloat(requestArray3[0]);
                            destLon = Float.parseFloat(requestArray3[1]);
                        }
                    }
                } else {
                    // String requestString = "geo:50.6815558821102,10.932855606079102";
                    requestArray1 = requestString.split(",");
                    requestArray2 = requestArray1[0].split(":");
                    destLat = Float.parseFloat(requestArray2[1]);
                    destLon = Float.parseFloat(requestArray1[1]);
                }
                destLatLng = new LatLng(destLat, destLon);
                cancelPendingCallbacks();
                map.stopAnimation();
                setPosition(false);
                drawableDest = BitmapFactory.decodeResource(getResources(), R.drawable.finish2);
                setDestPosition(destLatLng);
                showRouteInfo();
                pendingDestName = null;
                pendingAutoStart = true;
                fetchRouteAsync();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void setFollowOn() {
        followMe = true;
        stepCounterOld = stepCounterOld - 1;
        if (map != null) {
            LatLng newPos = new LatLng(Core.startLat, Core.startLon);
            float zoomLevel;
            if (map.getCameraPosition().zoom < 15) {
                zoomLevel = 17.0F;
            } else {
                zoomLevel = map.getCameraPosition().zoom;
            }
            map.animateCamera(CameraUpdateFactory.newCameraPosition(followCamera(newPos, zoomLevel)));
        }
        if (nav != null) nav.setFollowing(true);
        updateFab();
    }

    public void setFollowOff() {
        followMe = false;
        if (nav != null && nav.isOpen()) {
            nav.setFollowing(false);   // the green 'Re-centre' pill replaces the FAB on a route
        }
        updateFab();
    }

    /** 3.0.0: the round green 'my position' button shows only on the plain map. While a route is
     *  open (preview or navigating) the green 'Re-centre' pill does that job, so the button must
     *  never sit on top of the route panel (it covered the X). */
    private void updateFab() {
        if (fab == null) return;
        boolean routeOpen = nav != null && nav.isOpen();
        if (routeOpen) {
            fab.hide();
            fab.setVisibility(View.GONE);
        } else if (followMe) {
            fab.hide();
        } else {
            fab.show();
        }
    }

    /** Camera that follows the user: north up, or (2.6) turning with the user while navigating. */
    private CameraPosition followCamera(LatLng pos, float zoom) {
        if (nav != null && nav.isHeadingUp()) {
            return new CameraPosition.Builder().target(pos).bearing((float) Core.azimuth).tilt(45.0F)
                    .zoom(Math.max(zoom, 18.5F)).build();
        }
        return new CameraPosition.Builder().target(pos).bearing(0.0F).tilt(0.0F).zoom(zoom).build();
    }

    public void setHome() {
        Core.startLat = longpressLocation.latitude;
        Core.startLon = longpressLocation.longitude;
        Core.stepCounter++;

        actualMarker[0].setPosition(longpressLocation);
        setFollowOn();
        // Wichtig für locationer, damit der das berücksichtigen kann
        userHasSetByTouch = true;
    }

    private void positionUpdate() {
        float zoomLevel = map.getCameraPosition().zoom;
        LatLng newPos = new LatLng(Core.startLat, Core.startLon);

        try {
            if (brightPoint || zoomLevel != oldZoomLevel) {
                oldZoomLevel = zoomLevel;
                brightPoint = false;
                actualMarker[0].setVisible(false);
                currentPosition.setPosition(newPos);
                currentPosition.setVisible(true);
                actualMarker[0] = currentPosition;
            }

            if (Core.stepCounter != stepCounterOld) {
                stepCounterOld = Core.stepCounter;

                actualMarker[0].setVisible(false);

                if (now % 2 != 0) {
                    currentPosition.setPosition(newPos);
                    currentPosition.setVisible(true);
                    actualMarker[0] = currentPosition;
                    brightPoint = false;
                } else {
                    current_position_anim_ohne.setPosition(newPos);
                    current_position_anim_ohne.setVisible(true);
                    actualMarker[0] = current_position_anim_ohne;
                    brightPoint = true;
                }
            }
            actualMarker[0].setRotation(actualMarker[0].getRotation() * (-1));
            float rotation = (float) Core.azimuth;
            actualMarker[0].setRotation(rotation);
        } catch (Exception e) {
            e.printStackTrace();
        }
        if (followMe) {
            if (now % 2 != 0) {
                // Camera points north
                map.animateCamera(CameraUpdateFactory.newCameraPosition(followCamera(newPos, zoomLevel)));
            }
        }
        now++;
        if (nav != null) nav.onPosition(Core.startLat, Core.startLon);
    }

    public void setFirstPosition() {
        startLatLng = new LatLng(Core.startLat, Core.startLon);
        // Hide the previous marker before showing the new one to avoid duplicates
        if (actualMarker[0] != null && actualMarker[0] != currentPosition) {
            actualMarker[0].setVisible(false);
        }
        currentPosition.setPosition(startLatLng);
        currentPosition.setVisible(true);
        actualMarker[0] = currentPosition;

        if (Core.lastErrorGPS < 100) {
            map.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.fromLatLngZoom(startLatLng, 18.0F)));
        } else if (Core.lastErrorGPS < 231) {
            map.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.fromLatLngZoom(startLatLng, 17.0F)));
        } else if (Core.lastErrorGPS < 401) {
            map.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.fromLatLngZoom(startLatLng, 16.0F)));
        } else if (Core.lastErrorGPS < 801) {
            map.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.fromLatLngZoom(startLatLng, 15.0F)));
        } else if (Core.lastErrorGPS < 1501) {
            map.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.fromLatLngZoom(startLatLng, 14.0F)));
        } else if (Core.lastErrorGPS == 9999999) {
            map.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.fromLatLngZoom(startLatLng, 4.0F)));
            TextView mapText = findViewById(R.id.mapText);
            if (mapText != null) {
                mapText.setText(getResources().getString(R.string.tx_06));
            }
            View mapContainer = findViewById(R.id.mapTextContainer);
            if (mapContainer != null) {
                mapContainer.setVisibility(View.VISIBLE);
            }
        } else {
            map.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.fromLatLngZoom(startLatLng, 13.0F)));
        }
        followMe = true;
        if (mCore == null) {
            mCore = new Core(GoogleMap.this);
            mCore.startSensors();
        }
    }

    private List<LatLng> decodePoly(String encoded) {
        List<double[]> decoded = PolylineDecoder.decode(encoded);
        List<LatLng> poly = new ArrayList<>(decoded.size());
        for (double[] coord : decoded) {
            poly.add(new LatLng(coord[0], coord[1]));
        }
        return poly;
    }

    public void showRouteInfo() {
        TextView mapText = findViewById(R.id.mapText);
        View mapContainer = findViewById(R.id.mapTextContainer);
        if (mapText != null && mapContainer != null) {
            mapText.setText(getApplicationContext().getResources().getString(R.string.tx_04));
            mapContainer.setVisibility(View.VISIBLE);
        }
    }

    @Override
    protected void onResume() {
        // Back from the app settings (or Android's window): location allowed now?
        if (locationCard != null) {
            if (hasFineLocation()) {
                hideLocationCard();
                proceedOnCreate();
            } else {
                showLocationCard();
            }
        }
        GoogleApiAvailability api = GoogleApiAvailability.getInstance();
        int status = api.isGooglePlayServicesAvailable(this);

        if (status != ConnectionResult.SUCCESS) {
            com.ilm.sandwich.tools.PreferencesHelper.putString(this, "MapSource", "MapQuestOSM");
        } else if (!userSwitchedGps) {
            if (mCore != null) {
                mCore.reactivateSensors();
            }
            if (knownReasonForBreak) {
                //User is coming from Settings, Background Service or About
                knownReasonForBreak = false;
            } else {
                //User calls onResume, probably because screen was deactiaved for a short time. Get GPS Position to go on!
                if (mLocationer != null) {
                    mLocationer.startLocationUpdates();
                }
            }
            if (Core.startLat != 0) {
                startLatLng = new LatLng(Core.startLat, Core.startLon);
            }
            if (BackgroundService.sGeoLat != 0) {
                startLatLng = new LatLng(BackgroundService.sGeoLat, BackgroundService.sGeoLon);
            }
            setFollowOn();
            SharedPreferences settings = getSharedPreferences(getPackageName() + "_preferences", MODE_PRIVATE);
            // Export
            if (mCore != null) {
                boolean export = settings.getBoolean("export", false);
                mCore.writeLog(export);
            }
            // Reload preferences into ViewModel — observers handle the rest
            viewModel.setSatelliteView(settings.getBoolean("view", false));
            viewModel.setSpeechOutput(settings.getBoolean("language", false));
            viewModel.setVibration(settings.getBoolean("vibration", true));
            stepCounterOld = Core.stepCounter - 1;
        } else {
            if (mLocationer != null) {
                mLocationer.startLocationUpdates();
            }
        }
        super.onResume();
    }

    @Override
    protected void onPause() {
        if (mLocationer != null) {
            mLocationer.deactivateLocationer();
        }
        ProgressBar mProgressBar = findViewById(R.id.progressBar1);
        if (mProgressBar != null) {
            mProgressBar.setVisibility(View.GONE);
        }
        // Keep sensors alive when background service is active — it needs step detection
        if (mCore != null && !Config.backgroundServiceActive) {
            mCore.pauseSensors();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        routeHasBeenDrawn = false;
        try {
            cancelPendingCallbacks();
        } catch (Exception e) {
            e.printStackTrace();
        }
        GoogleApiAvailability api = GoogleApiAvailability.getInstance();
        int status = api.isGooglePlayServicesAvailable(this);
        if (status == ConnectionResult.SUCCESS) {
            if (map != null) {
                map.clear();
            }
            if (uTaskIsOn) {
                waitedAtStart = true;
                uTaskIsOn = false;
            }
            // Only shutdown Core if background service is NOT active.
            // If it is active, ForegroundService.onDestroy handles cleanup.
            if (mCore != null && !Config.backgroundServiceActive) {
                mCore.shutdown(this);
            }
            try {
                if (mTts != null) {
                    mTts.stop();
                    mTts.shutdown();
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
            try {
                mLocationer.stopAutocorrect();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        routeExecutor.shutdownNow();
        com.ilm.sandwich.tools.DebugLogHelper.dumpAndNotify(this);
        super.onDestroy();
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            // if off, longPressMenu will be made invisible
            list = findViewById(R.id.liste);
            if (list != null) {
                list.setVisibility(View.INVISIBLE);
            }
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    /** Called when the user picked a search result with known coordinates. */
    private void onDestinationChosen(LatLng latLng, String name) {
        Log.i("SmartNavi Search", "Place: " + name + ", " + latLng);
        destLatLng = latLng;
        setDestPosition(destLatLng);
        showRouteInfo();
        pendingDestName = name;
        pendingAutoStart = false;
        fetchRouteAsync();
        // Show selected destination in the search bar
        TextView searchText = findViewById(R.id.searchBarText);
        if (searchText != null && name != null) {
            searchText.setText(name);
            searchText.setTextColor(0xFF333333);
        }
    }

    /**
     * Destination search. Lists the places closest to the user first
     * (see {@link PlaceSearch}): nearby places by distance, then address
     * suggestions from Places Autocomplete.
     */
    private void autoCompleteSearch() {
        if (!Places.isInitialized()) {
            Places.initialize(getApplicationContext(), BuildConfig.MAPS_API_KEY);
        }
        if (placesClient == null) placesClient = Places.createClient(this);
        searchSessionToken = AutocompleteSessionToken.newInstance();
        final double userLat = Core.startLat;
        final double userLng = Core.startLon;
        final String lang = Locale.getDefault().getLanguage();
        final float dp = getResources().getDisplayMetrics().density;

        // Small dropdown card laid over the search bar (like the old Google overlay),
        // not a full screen. Light theme so typed text is dark on white.
        final Context light = new ContextThemeWrapper(this, R.style.AppTheme_Light);
        final int textDark = 0xFF212121;
        final int textGrey = 0xFF666666;
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        final FrameLayout root = new FrameLayout(light);
        root.setBackgroundColor(0x33000000);
        root.setOnClickListener(v -> dialog.dismiss()); // tap outside the card closes it

        final LinearLayout card = new LinearLayout(light);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.WHITE);
        cardBg.setCornerRadius(24 * dp);
        card.setBackground(cardBg);
        card.setElevation(6 * dp);
        card.setClipToOutline(true);
        card.setClickable(true); // taps on the card do not close the dialog

        final EditText input = new EditText(light);
        input.setHint(getResources().getString(R.string.tx_search_here));
        input.setTextColor(textDark);
        input.setHintTextColor(0xFF888888);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        input.setBackground(null);
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setPadding((int) (20 * dp), 0, (int) (20 * dp), 0);
        input.setMinHeight((int) (66 * dp));
        card.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (66 * dp)));

        final ProgressBar busy = new ProgressBar(light, null, android.R.attr.progressBarStyleHorizontal);
        busy.setIndeterminate(true);
        busy.setVisibility(View.INVISIBLE);
        card.addView(busy, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (4 * dp)));

        final List<PlaceSearch.Result> shown = new ArrayList<>();
        final ArrayAdapter<PlaceSearch.Result> adapter = new ArrayAdapter<PlaceSearch.Result>(
                light, android.R.layout.simple_list_item_2, android.R.id.text1, shown) {
            @NonNull
            @Override
            public View getView(int position, View convertView, @NonNull ViewGroup parent) {
                View v = super.getView(position, convertView, parent);
                PlaceSearch.Result r = getItem(position);
                TextView t1 = v.findViewById(android.R.id.text1);
                TextView t2 = v.findViewById(android.R.id.text2);
                t1.setTextColor(textDark);
                t2.setTextColor(textGrey);
                t1.setText(r.name);
                String dist = PlaceSearch.formatDistance(r.distanceMeters);
                t2.setText(dist.isEmpty() ? r.address : dist + "  \u00b7  " + r.address);
                return v;
            }
        };
        // The list only grows as tall as its rows (at most ~6 rows), above the keyboard
        final int maxListPx = (int) (6 * 64 * dp);
        ListView listView = new ListView(light) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                int avail = MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED
                        ? maxListPx : Math.min(maxListPx, MeasureSpec.getSize(heightSpec));
                super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(avail, MeasureSpec.AT_MOST));
            }
        };
        listView.setBackgroundColor(Color.WHITE);
        listView.setAdapter(adapter);
        card.addView(listView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Same place and width as the search bar on the map
        final FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP);
        final View bar = findViewById(R.id.searchBarCard);
        cardLp.leftMargin = cardLp.rightMargin = (int) (64 * dp);
        cardLp.topMargin = (int) (44 * dp);
        root.addView(card, cardLp);
        final int[] barPos = new int[2];
        if (bar != null && bar.getWidth() > 0) {
            bar.getLocationOnScreen(barPos);
            final int barWidth = bar.getWidth();
            root.post(() -> {
                int[] rootPos = new int[2];
                root.getLocationOnScreen(rootPos);
                cardLp.leftMargin = Math.max(0, barPos[0] - rootPos[0]);
                cardLp.rightMargin = Math.max(0, root.getWidth() - cardLp.leftMargin - barWidth);
                cardLp.topMargin = Math.max(0, barPos[1] - rootPos[1]);
                card.setLayoutParams(cardLp);
            });
        }
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.navigationBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(0, 0, 0, bars.bottom + (int) (8 * dp));
            return insets;
        });

        final Runnable[] pending = new Runnable[1];
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override
            public void afterTextChanged(Editable s) {
                if (pending[0] != null) mainHandler.removeCallbacks(pending[0]);
                final String query = s.toString().trim();
                final int gen = ++searchGeneration;
                if (query.length() < 3) {
                    shown.clear();
                    adapter.notifyDataSetChanged();
                    busy.setVisibility(View.INVISIBLE);
                    return;
                }
                // Wait until typing pauses, so not every key press costs a request
                pending[0] = () -> {
                    busy.setVisibility(View.VISIBLE);
                    searchExecutor.execute(() -> {
                        List<PlaceSearch.Result> results = runSearch(query, userLat, userLng, lang);
                        runOnUiThread(() -> {
                            if (gen != searchGeneration || !dialog.isShowing()) return;
                            busy.setVisibility(View.INVISIBLE);
                            shown.clear();
                            shown.addAll(results);
                            adapter.notifyDataSetChanged();
                        });
                    });
                };
                mainHandler.postDelayed(pending[0], 600);
            }
        });

        listView.setOnItemClickListener((parent, view, position, id) -> {
            PlaceSearch.Result r = shown.get(position);
            if (r.hasLatLng) {
                dialog.dismiss();
                onDestinationChosen(new LatLng(r.lat, r.lng), r.name);
                return;
            }
            FetchPlaceRequest req = FetchPlaceRequest.builder(r.placeId,
                            Arrays.asList(Place.Field.LAT_LNG, Place.Field.NAME))
                    .setSessionToken(searchSessionToken).build();
            placesClient.fetchPlace(req).addOnSuccessListener(resp -> {
                Place place = resp.getPlace();
                dialog.dismiss();
                if (place.getLatLng() != null) {
                    onDestinationChosen(place.getLatLng(), place.getName() != null ? place.getName() : r.name);
                } else {
                    Toast.makeText(this, getResources().getString(R.string.tx_103), Toast.LENGTH_LONG).show();
                }
            }).addOnFailureListener(e -> {
                Log.i("SmartNavi Search", "fetchPlace failed: " + e);
                Toast.makeText(this, getResources().getString(R.string.tx_103), Toast.LENGTH_LONG).show();
            });
        });

        dialog.setContentView(root);
        dialog.setOnDismissListener(d -> {
            if (pending[0] != null) mainHandler.removeCallbacks(pending[0]);
            searchGeneration++;
        });
        if (dialog.getWindow() != null) {
            // Draw edge to edge, so the card can sit exactly on the search bar
            // and the keyboard height arrives as an inset (padding above)
            Window w = dialog.getWindow();
            WindowCompat.setDecorFitsSystemWindows(w, false);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            // No black strip at the top: the dialog draws its own (transparent)
            // system bar backgrounds and reaches into the camera cut-out, like the map
            w.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
                    | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
                    | WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            w.setStatusBarColor(Color.TRANSPARENT);
            w.setNavigationBarColor(Color.TRANSPARENT);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                WindowManager.LayoutParams wlp = w.getAttributes();
                wlp.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                        ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                        : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                w.setAttributes(wlp);
            }
            WindowCompat.getInsetsController(w, w.getDecorView()).setAppearanceLightStatusBars(true);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.show();
        input.requestFocus();
    }

    /** Runs on searchExecutor: nearby places + Autocomplete, ranked closest first. */
    private List<PlaceSearch.Result> runSearch(String query, double lat, double lng, String lang) {
        List<PlaceSearch.Result> nearby = new ArrayList<>();
        try {
            String json = PlaceSearch.fetchNearby(query, lat, lng, BuildConfig.MAPS_API_KEY,
                    getPackageName(), signingCertSha1(), lang);
            nearby = PlaceSearch.parseNearby(json, lat, lng);
        } catch (Exception e) {
            Log.i("SmartNavi Search", "nearby failed: " + e);
        }
        List<PlaceSearch.Result> predictions = new ArrayList<>();
        try {
            LatLng here = new LatLng(lat, lng);
            double latOffset = 0.05; // ~5 km
            double lonOffset = 0.08;
            FindAutocompletePredictionsRequest req = FindAutocompletePredictionsRequest.builder()
                    .setQuery(query)
                    .setOrigin(here)
                    .setLocationBias(RectangularBounds.newInstance(
                            new LatLng(lat - latOffset, lng - lonOffset),
                            new LatLng(lat + latOffset, lng + lonOffset)))
                    .setSessionToken(searchSessionToken)
                    .build();
            FindAutocompletePredictionsResponse resp = Tasks.await(
                    placesClient.findAutocompletePredictions(req), 15, TimeUnit.SECONDS);
            for (AutocompletePrediction p : resp.getAutocompletePredictions()) {
                predictions.add(PlaceSearch.Result.prediction(p.getPlaceId(),
                        p.getPrimaryText(null).toString(), p.getSecondaryText(null).toString(),
                        p.getDistanceMeters()));
            }
        } catch (Exception e) {
            Log.i("SmartNavi Search", "autocomplete failed: " + e);
        }
        return PlaceSearch.rank(query, nearby, predictions);
    }

    private String certSha1Cache;

    /** SHA-1 of the app signing certificate, hex without colons (for the key restriction). */
    @SuppressWarnings("deprecation")
    private String signingCertSha1() {
        if (certSha1Cache != null) return certSha1Cache;
        try {
            android.content.pm.Signature[] sigs;
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                android.content.pm.PackageInfo info = getPackageManager().getPackageInfo(
                        getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
                sigs = info.signingInfo.getApkContentsSigners();
            } else {
                android.content.pm.PackageInfo info = getPackageManager().getPackageInfo(
                        getPackageName(), PackageManager.GET_SIGNATURES);
                sigs = info.signatures;
            }
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-1");
            byte[] d = md.digest(sigs[0].toByteArray());
            StringBuilder sb = new StringBuilder();
            for (byte x : d) sb.append(String.format(Locale.ROOT, "%02X", x));
            certSha1Cache = sb.toString();
        } catch (Exception e) {
            Log.i("SmartNavi Search", "no cert: " + e);
        }
        return certSha1Cache;
    }

    public void fingerDestination(LatLng g) {
        destLat = g.latitude;// getLatitudeE6() / 1E6;
        destLon = g.longitude;// getLongitudeE6() / 1E6;
        destLatLng = g;
        cancelPendingCallbacks();
        showRouteInfo();
        map.stopAnimation();
        setPosition(false);
        drawableDest = BitmapFactory.decodeResource(getResources(), R.drawable.finish2);
        setDestPosition(destLatLng);
        pendingDestName = getString(R.string.nav_pin);
        pendingAutoStart = false;
        fetchRouteAsync();
    }

    public void setDestPosition(LatLng z) {
        destMarker.setPosition(z);
        destMarker.setVisible(true);
    }

    private void appRateDialog() {
        SharedPreferences prefs = getSharedPreferences(getPackageName() + "_preferences", 0);
        if (BuildConfig.debug)
            Log.i("RateDialog", "User denied to show again: " + prefs.getBoolean("neverShowRatingAgain", false));
        if (prefs.getBoolean("neverShowRatingAgain", false)) {
            return;
        }
        SharedPreferences.Editor editor = prefs.edit();
        // Increment launch counter
        int appLaunchCounter = prefs.getInt("appLaunchCounter", 0) + 1;
        editor.putInt("appLaunchCounter", appLaunchCounter);
        if (BuildConfig.debug)
            Log.i("RateDialog", "Launch-Count: " + appLaunchCounter);

        // Get date of first launch
        Long date_firstLaunch = prefs.getLong("date_firstlaunch", 0);
        if (date_firstLaunch == 0) {
            date_firstLaunch = System.currentTimeMillis();
            editor.putLong("date_firstlaunch", date_firstLaunch);
        }
        // Wait at least n days before opening
        if (appLaunchCounter >= Config.LAUNCHES_UNTIL_PROMPT) {
            if (System.currentTimeMillis() >= date_firstLaunch + (Config.DAYS_UNTIL_PROMPT * 24 * 60 * 60 * 1000)) {
                // RatingFragment
                FragmentManager fragmentManager = getSupportFragmentManager();
                FragmentTransaction fragmentTransaction = fragmentManager.beginTransaction();
                try {
                    map.getUiSettings().setAllGesturesEnabled(false);
                } catch (Exception e) {
                    e.printStackTrace();
                }
                ratingFragment = new RatingFragment();
                fragmentTransaction.add(R.id.coordinatorRoot, ratingFragment).commitAllowingStateLoss();
            }
        }
        editor.apply();
    }

    // at Touch on ProgressBar
    public void abortGPS(final View view) {
        // Abort GPS was pressed (ProgressBar was pressed)
        try {
            mFirebaseAnalytics.logEvent("User_Canceled_GPS", null);
            mLocationer.deactivateLocationer();
            ProgressBar mProgressBar = findViewById(R.id.progressBar1);
            if (mProgressBar != null) {
                mProgressBar.setVisibility(View.GONE);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        Toast.makeText(this, getResources().getString(R.string.tx_82), Toast.LENGTH_SHORT).show();
    }

    private void showGPSDialog() {
        final Dialog dialogGPS = com.ilm.sandwich.ui.UiStyle.dialog(GoogleMap.this,
                R.layout.dialog3, getApplicationContext().getResources().getString(R.string.tx_44));
        if (!dialogGPS.isShowing()) {
            dialogGPS.setCanceledOnTouchOutside(false);
            dialogGPS.show();
            mFirebaseAnalytics.logEvent("GPS_Dialog_shown", null);
            Button cancel = dialogGPS.findViewById(R.id.dialogCancelgps);
            cancel.setOnClickListener(v -> {
                mFirebaseAnalytics.logEvent("GPS_Dialog_canceled", null);
                dialogGPS.dismiss();
            });

            Button settingsGPS = dialogGPS.findViewById(R.id.dialogSettingsgps);
            settingsGPS.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                    userSwitchedGps = true;
                } catch (android.content.ActivityNotFoundException ae) {
                    startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
                    userSwitchedGps = true;
                }
                mFirebaseAnalytics.logEvent("GPS_Dialog_JumpToSettings", null);
                dialogGPS.dismiss();
            });
        }
    }

    private void clearRoute() {
        if (destMarker != null && destMarker.isVisible()) {
            destMarker.setVisible(false);
        }
        if (nav != null) nav.end();
        routeHasBeenDrawn = false;
        uTaskIsOn = false;
        CardView sbc = findViewById(R.id.searchBarCard);
        if (sbc != null) sbc.setVisibility(View.VISIBLE);
        setFollowOn();
        View mapContainer = findViewById(R.id.mapTextContainer);
        if (mapContainer != null) {
            mapContainer.setVisibility(View.INVISIBLE);
        }
        // Reset search bar text back to placeholder
        TextView searchText = findViewById(R.id.searchBarText);
        if (searchText != null) {
            searchText.setText(getResources().getString(R.string.tx_search_here));
            searchText.setTextColor(0xFF666666);
        }
    }

    @Override
    public void onTutorialFinished() {
        if (map != null) map.getUiSettings().setAllGesturesEnabled(true);
        FragmentManager fragmentManager = getSupportFragmentManager();
        FragmentTransaction fragmentTransaction = fragmentManager.beginTransaction();
        fragmentTransaction.remove(tutorialFragment).commit();
        // Show search bar again
        setSearchBarVisible(true);
        // First use: the location is asked only now, after SmartNavi explained itself
        if (!locationReady) {
            if (hasFineLocation()) proceedOnCreate();
            else requestLocation();
        }
    }

    @Override
    public void onStepUpdate(int event) {
        if (event == 0) {
            //New step detected, change position
            positionUpdate();
        } else {
            //Threshold reached for Autocorrection
            mLocationer.starteAutocorrect();
        }
    }

    @Override
    public void onRatingFinished() {
        map.getUiSettings().setAllGesturesEnabled(true);
        FragmentManager fragmentManager = getSupportFragmentManager();
        FragmentTransaction fragmentTransaction = fragmentManager.beginTransaction();
        fragmentTransaction.remove(ratingFragment).commit();
    }

    private void fetchRouteAsync() {
        // start from the newest position (steps move Core.startLat/Lon without touching startLatLng)
        if (Core.startLat != 0 || Core.startLon != 0) startLatLng = new LatLng(Core.startLat, Core.startLon);
        final LatLng src = GoogleMap.startLatLng;
        final LatLng dest = GoogleMap.destLatLng;
        final String lang = language;
        routeExecutor.execute(() -> {
            RouteManager.RouteResult result;
            try {
                result = RouteManager.fetchRoute(src, dest, lang);
            } catch (Exception e) {
                e.printStackTrace();
                result = RouteManager.RouteResult.failure();
            }
            final RouteManager.RouteResult finalResult = result;
            runOnUiThread(() -> onRouteFetched(finalResult));
        });
    }

    private void onRouteFetched(RouteManager.RouteResult result) {
        View mapContainer = findViewById(R.id.mapTextContainer);
        if (mapContainer != null) mapContainer.setVisibility(View.INVISIBLE);
        NavRoute r = null;
        if (result.success) {
            try {
                r = NavRoute.fromSteps(result.stepsArray);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        if (r == null || r.steps.isEmpty() || nav == null) {
            Toast.makeText(this, getResources().getString(R.string.tx_30), Toast.LENGTH_LONG).show();
            return;
        }
        mFirebaseAnalytics.logEvent("Route_Created_Successfully", null);
        routeHasBeenDrawn = true;
        uTaskIsOn = true;
        String address = result.endAddress == null ? "" : result.endAddress;
        String title = pendingDestName;
        if (title == null || title.isEmpty()) title = address.split("\n")[0];
        followMe = false;
        nav.showRoute(r, title, address, pendingAutoStart);
        updateFab();
        nav.onPosition(Core.startLat, Core.startLon);
        pendingAutoStart = false;
    }

    /** What the navigation screen needs from this activity (SmartNavi 2.6). */
    private final NavigationController.Host navHost = new NavigationController.Host() {
        @Override public void speak(String text) {
            if (mTts != null) mTts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nav");
        }
        @Override public void vibrate() {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) v.vibrate(300);
        }
        @Override public boolean isSpeechOn() { return speechOutput; }
        @Override public void setSpeechOn(boolean on) {
            com.ilm.sandwich.tools.PreferencesHelper.putBoolean(GoogleMap.this, "language", on);
            viewModel.setSpeechOutput(on);
            speechOutput = on;
            if (!on && mTts != null) mTts.stop();
        }
        @Override public boolean isVibrationOn() { return vibration; }
        @Override public void onRouteEnded() { clearRoute(); }
        @Override public void recenter() { setFollowOn(); }
        @Override public void stopFollow() { setFollowOff(); }
        @Override public void reroute() {
            pendingAutoStart = true;
            showRouteInfo();
            fetchRouteAsync();
        }
        @Override public void onNavigationStarted() {
            CardView sbc = findViewById(R.id.searchBarCard);
            if (sbc != null) sbc.setVisibility(View.GONE);
            setFollowOn();
            updateFab();
        }
        @Override public void onArrived() { }
        @Override public void onHeadingModeChanged() {
            setFollowOn();
        }
        @Override public void logEvent(String name) { mFirebaseAnalytics.logEvent(name, null); }
    };


}