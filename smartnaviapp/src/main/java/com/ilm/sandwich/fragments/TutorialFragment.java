package com.ilm.sandwich.fragments;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.analytics.FirebaseAnalytics;
import com.ilm.sandwich.BuildConfig;
import com.ilm.sandwich.R;
import com.ilm.sandwich.sensors.Core;
import com.ilm.sandwich.tools.PreferencesHelper;
import com.ilm.sandwich.tools.StepLengthCalculator;

import java.util.Locale;

/**
 * SmartNavi 3.0.0 first use (Christian's pick, proposal A "Made for walking"), also shown from the menu.
 * Page 1: SmartNavi counts steps -> only on foot (not in a car or on a bike), battery lasts.
 * Page 2: body height with ONE slider (feet + inches in the US, cm everywhere else) -> step length.
 */
public class TutorialFragment extends Fragment {

    /** Slider ranges. Metric: 120..220 cm. US: 48..86 inches (4'0" .. 7'2"). */
    static final int CM_MIN = 120, CM_MAX = 220, CM_DEFAULT = 175;
    static final int IN_MIN = 48, IN_MAX = 86, IN_DEFAULT = 69;

    private onTutorialFinishedListener mListener;
    private FirebaseAnalytics mFirebaseAnalytics;
    private boolean imperial;
    private int page = 1;
    private int heightValue; // cm or inches

    public TutorialFragment() {
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_tutorial, container, false);
    }

    @Override
    public void onViewCreated(View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // keep the card clear of the status bar and the navigation bar
        com.ilm.sandwich.ui.UiStyle.padSystemBars(view);

        mFirebaseAnalytics = FirebaseAnalytics.getInstance(view.getContext());
        mFirebaseAnalytics.logEvent("Tutorial_Start", null);
        mFirebaseAnalytics.logEvent(FirebaseAnalytics.Event.TUTORIAL_BEGIN, null);

        // "Only on foot." in bold, then the reason
        TextView footOnly = view.findViewById(R.id.firstUseFootOnly);
        String bold = getString(R.string.fu_foot_only_bold);
        SpannableStringBuilder sb = new SpannableStringBuilder(bold);
        sb.setSpan(new StyleSpan(Typeface.BOLD), 0, bold.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append('\n').append(getString(R.string.fu_foot_only_text));
        footOnly.setText(sb);

        setupHeight(view, savedInstanceState != null ? savedInstanceState.getInt("height", -1) : -1);

        if (savedInstanceState != null) page = savedInstanceState.getInt("page", 1);
        showPage(view, page);

        Button button = view.findViewById(R.id.firstUseButton);
        button.setOnClickListener(v -> {
            if (page == 1) {
                mFirebaseAnalytics.logEvent("Tutorial_Button1_pressed", null);
                showPage(view, 2);
            } else {
                mFirebaseAnalytics.logEvent("Tutorial_Button2_pressed", null);
                saveHeight(v.getContext());
                mFirebaseAnalytics.logEvent(FirebaseAnalytics.Event.TUTORIAL_COMPLETE, null);
                if (mListener != null) mListener.onTutorialFinished();
            }
        });
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("page", page);
        outState.putInt("height", heightValue);
    }

    private void showPage(View view, int p) {
        page = p;
        boolean first = p == 1;
        view.findViewById(R.id.firstUsePage1).setVisibility(first ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.firstUsePage2).setVisibility(first ? View.GONE : View.VISIBLE);
        ((TextView) view.findViewById(R.id.firstUseTitle)).setText(title(
                getString(first ? R.string.fu_walk_title1 : R.string.fu_height_title1),
                getString(first ? R.string.fu_walk_title2 : R.string.fu_height_title2)));
        ((Button) view.findViewById(R.id.firstUseButton)).setText(first ? R.string.fu_next : R.string.fu_start);
        setDot(view.findViewById(R.id.firstUseDot1), first);
        setDot(view.findViewById(R.id.firstUseDot2), !first);
    }

    /** Title on ONE line (it shrinks for long languages): first part white, second part light green. */
    private CharSequence title(String white, String green) {
        SpannableStringBuilder t = new SpannableStringBuilder(white);
        int at = t.length();
        t.append(green);
        t.setSpan(new android.text.style.ForegroundColorSpan(
                androidx.core.content.ContextCompat.getColor(requireContext(), R.color.nav_green_light)),
                at, t.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return t;
    }

    private void setDot(View dot, boolean on) {
        float d = getResources().getDisplayMetrics().density;
        ViewGroup.LayoutParams lp = dot.getLayoutParams();
        lp.width = Math.round((on ? 22 : 9) * d);
        dot.setLayoutParams(lp);
        dot.setBackgroundResource(on ? R.drawable.ui_dot_on : R.drawable.ui_dot_off);
    }

    /** US users get feet + inches, everybody else cm. A saved height is shown again. */
    static boolean useImperial(Locale locale) {
        try {
            return "USA".equals(locale.getISO3Country());
        } catch (Exception e) {
            return "US".equals(locale.getCountry());
        }
    }

    /** "5′ 10″" for inches. */
    static String feetInch(int inches) {
        return (inches / 12) + "\u2032 " + (inches % 12) + "\u2033";
    }

    private void setupHeight(View view, int restored) {
        imperial = useImperial(Locale.getDefault());
        heightValue = imperial ? IN_DEFAULT : CM_DEFAULT;

        SharedPreferences settings = requireActivity().getSharedPreferences(requireActivity().getPackageName() + "_preferences", Context.MODE_PRIVATE);
        String saved = settings.getString("step_length", null);
        if (saved != null) {
            float stepLength = StepLengthCalculator.calculateStepLength(saved);
            if (stepLength > 0) {
                imperial = StepLengthCalculator.isImperial(saved);
                float cm = stepLength * StepLengthCalculator.STEP_LENGTH_DIVISOR;
                heightValue = imperial ? Math.round(cm / 2.54f) : Math.round(cm);
            }
        }
        if (restored > 0) heightValue = restored;
        int min = imperial ? IN_MIN : CM_MIN, max = imperial ? IN_MAX : CM_MAX;
        heightValue = Math.max(min, Math.min(max, heightValue));

        ((TextView) view.findViewById(R.id.firstUseHeightMin)).setText(imperial ? feetInch(IN_MIN) : CM_MIN + " cm");
        ((TextView) view.findViewById(R.id.firstUseHeightMax)).setText(imperial ? feetInch(IN_MAX) : CM_MAX + " cm");

        TextView value = view.findViewById(R.id.firstUseHeightValue);
        SeekBar slider = view.findViewById(R.id.firstUseHeightSlider);
        slider.setMax(max - min);
        slider.setProgress(heightValue - min);
        value.setText(heightText());
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                heightValue = min + progress;
                value.setText(heightText());
                seekBar.setContentDescription(heightText());
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        slider.setContentDescription(heightText());
    }

    private String heightText() {
        return imperial ? feetInch(heightValue) : heightValue + " cm";
    }

    /** Stored in the same format as before: "180" (cm) or "5'10" (feet'inches). */
    static String storedHeight(boolean imperial, int value) {
        return imperial ? (value / 12) + "'" + (value % 12) : String.valueOf(value);
    }

    private void saveHeight(Context context) {
        String stored = storedHeight(imperial, heightValue);
        PreferencesHelper.putString(context, "step_length", stored);
        Core.stepLength = StepLengthCalculator.calculateStepLength(stored);
        if (BuildConfig.DEBUG) Log.i("Step length", "Step length = " + Core.stepLength);
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        if (context instanceof onTutorialFinishedListener) {
            mListener = (onTutorialFinishedListener) context;
        } else {
            throw new RuntimeException(context + " must implement onTutorialFinishedListener");
        }
    }

    @Override
    public void onDetach() {
        super.onDetach();
        mListener = null;
    }

    public interface onTutorialFinishedListener {
        void onTutorialFinished();
    }
}
