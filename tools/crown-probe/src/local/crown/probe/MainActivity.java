package local.crown.probe;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

/**
 * Dependency-free input probe. It only observes generic motion events and,
 * when switched to manual mode, scrolls its own list from the vertical wheel.
 */
public final class MainActivity extends Activity {
    private static final String TAG = "CrownProbe";
    // OWW211 native ScrollView maps one VSCROLL unit to about one pixel.
    // Keep this deliberately conservative; real apps must calibrate per device.
    private static final float MANUAL_PIXELS_PER_AXIS_UNIT = 1f;

    private TextView status;
    private TextView modeButton;
    private ScrollView scroll;
    private LinearLayout content;

    private boolean manualMode;
    private float manualRemainder;
    private int scrollEvents;
    private float scrollSum;
    private String lastAction = "-";
    private String lastSource = "-";
    private String lastDevice = "-";
    private float lastV;
    private float lastS;
    private float lastH;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(9, 14, 19));
        root.setPadding(dp(10), dp(8), dp(10), 0);

        TextView title = new TextView(this);
        title.setText("CROWN PROBE");
        title.setTextColor(Color.rgb(113, 231, 170));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        root.addView(title);

        status = new TextView(this);
        status.setTextColor(Color.WHITE);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8);
        status.setTypeface(Typeface.MONOSPACE);
        status.setPadding(0, dp(3), 0, dp(4));
        // Keep the pointer hit target stable: ACTION_SCROLL is dispatched to
        // the View under the pointer for SOURCE_CLASS_POINTER events.
        status.setLines(4);
        status.setGravity(Gravity.TOP);
        status.setText("WAITING FOR INPUT\nDEV -\nV - S - H -\nN 0 Y 0");
        root.addView(status);

        modeButton = new TextView(this);
        modeButton.setGravity(Gravity.CENTER);
        modeButton.setPadding(dp(6), dp(7), dp(6), dp(7));
        modeButton.setTextColor(Color.WHITE);
        modeButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8);
        modeButton.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        modeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                manualMode = !manualMode;
                manualRemainder = 0f;
                updateMode();
                Log.i(TAG, "MODE manual=" + manualMode);
            }
        });
        root.addView(modeButton, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        updateMode();

        scroll = new ScrollView(this) {
            @Override
            public boolean onGenericMotionEvent(MotionEvent event) {
                Log.i(TAG, "ScrollView.onGenericMotion before " + describe(event)
                        + " scrollY=" + getScrollY());
                boolean handled = super.onGenericMotionEvent(event);
                Log.i(TAG, "ScrollView.onGenericMotion after handled=" + handled
                        + " scrollY=" + getScrollY());
                return handled;
            }
        };
        scroll.setBackgroundColor(Color.rgb(17, 24, 32));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        for (int i = 1; i <= 40; i++) {
            TextView row = new TextView(this);
            row.setText(String.format(Locale.US, "ROW %02d", i));
            row.setTextColor(Color.rgb(228, 235, 240));
            row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            row.setTypeface(Typeface.MONOSPACE);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), 0, dp(16), 0);
            row.setBackgroundColor(i % 2 == 0 ? Color.rgb(27, 39, 50) : Color.rgb(21, 31, 40));
            content.addView(row, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));
        }
        scroll.addView(content);
        sequentialScrollListener(scroll);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollParams.topMargin = dp(4);
        root.addView(scroll, scrollParams);
        setContentView(root);
        Log.i(TAG, "Probe started");
    }

    private void sequentialScrollListener(final ScrollView target) {
        target.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            @Override
            public void onScrollChange(View view, int scrollX, int scrollY,
                                       int oldScrollX, int oldScrollY) {
                Log.i(TAG, "SCROLLED oldY=" + oldScrollY + " newY=" + scrollY);
                updateStatus();
            }
        });
    }

    private void updateMode() {
        modeButton.setText(manualMode
                ? "MANUAL  /  TAP FOR NATIVE"
                : "NATIVE  /  TAP FOR MANUAL");
        modeButton.setBackgroundColor(manualMode
                ? Color.rgb(130, 75, 16) : Color.rgb(24, 93, 67));
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        Log.i(TAG, "Activity.dispatch " + describe(event));
        if (event.getActionMasked() == MotionEvent.ACTION_SCROLL) {
            observe(event);
            float delta = verticalDelta(event);
            if (manualMode && delta != 0f) {
                manualRemainder += -delta * MANUAL_PIXELS_PER_AXIS_UNIT;
                int pixels = Math.round(manualRemainder);
                if (pixels != 0) {
                    manualRemainder -= pixels;
                    scroll.scrollBy(0, pixels);
                    Log.i(TAG, "Activity.manual delta=" + delta + " pixels=" + pixels
                            + " consumed=true scrollY=" + scroll.getScrollY());
                } else {
                    Log.i(TAG, "Activity.manual delta=" + delta
                            + " pixels=0 consumed=true remainder=" + manualRemainder);
                }
                updateStatus();
                return true;
            }
        }
        return super.dispatchGenericMotionEvent(event);
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        Log.i(TAG, "Activity.onGenericMotion before " + describe(event));
        boolean handled = super.onGenericMotionEvent(event);
        Log.i(TAG, "Activity.onGenericMotion after handled=" + handled);
        return handled;
    }

    private float verticalDelta(MotionEvent event) {
        float delta = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
        if (delta == 0f) {
            delta = event.getAxisValue(MotionEvent.AXIS_SCROLL);
        }
        return delta;
    }

    private void observe(MotionEvent event) {
        lastAction = actionName(event.getActionMasked());
        lastSource = sourceName(event);
        InputDevice device = event.getDevice();
        lastDevice = device == null ? "<synthetic/null>" : device.getName();
        lastV = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
        lastS = event.getAxisValue(MotionEvent.AXIS_SCROLL);
        lastH = event.getAxisValue(MotionEvent.AXIS_HSCROLL);
        if (verticalDelta(event) != 0f) {
            scrollEvents++;
            scrollSum += verticalDelta(event);
        }
        updateStatus();
    }

    private void updateStatus() {
        if (status == null || scroll == null || content == null) {
            return;
        }
        int maxScroll = Math.max(0, content.getHeight() - scroll.getHeight());
        status.setText(String.format(Locale.US,
                "ACT %s SRC %s\nDEV %s\nV%+.1f S%+.1f H%+.1f\nN%d SUM%+.0f Y%d/%d %s",
                lastAction, lastSource, lastDevice, lastV, lastS, lastH,
                scrollEvents, scrollSum, scroll.getScrollY(), maxScroll,
                manualMode ? "consume@Activity" : "native"));
    }

    private static String sourceName(MotionEvent event) {
        String kind = "OTHER";
        if (event.isFromSource(InputDevice.SOURCE_MOUSE)) {
            kind = "MOUSE";
        } else if (event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)) {
            kind = "ROTARY";
        }
        return String.format(Locale.US, "0x%x/%s", event.getSource(), kind);
    }

    private static String actionName(int action) {
        switch (action) {
            case MotionEvent.ACTION_DOWN: return "DOWN";
            case MotionEvent.ACTION_UP: return "UP";
            case MotionEvent.ACTION_MOVE: return "MOVE";
            case MotionEvent.ACTION_CANCEL: return "CANCEL";
            case MotionEvent.ACTION_OUTSIDE: return "OUTSIDE";
            case MotionEvent.ACTION_POINTER_DOWN: return "PTR_DOWN";
            case MotionEvent.ACTION_POINTER_UP: return "PTR_UP";
            case MotionEvent.ACTION_HOVER_MOVE: return "HOVER_MOVE";
            case MotionEvent.ACTION_SCROLL: return "SCROLL";
            case MotionEvent.ACTION_BUTTON_PRESS: return "BTN_PRESS";
            case MotionEvent.ACTION_BUTTON_RELEASE: return "BTN_RELEASE";
            default: return "ACT_" + action;
        }
    }

    private static String describe(MotionEvent event) {
        InputDevice device = event.getDevice();
        return String.format(Locale.US,
                "action=%s(%d) source=0x%x mouse=%s rotary=%s device=%s "
                        + "VSCROLL=%.3f SCROLL=%.3f HSCROLL=%.3f X=%.3f Y=%.3f buttons=0x%x",
                actionName(event.getActionMasked()), event.getActionMasked(),
                event.getSource(), event.isFromSource(InputDevice.SOURCE_MOUSE),
                event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER),
                device == null ? "<synthetic/null>" : device.getName(),
                event.getAxisValue(MotionEvent.AXIS_VSCROLL),
                event.getAxisValue(MotionEvent.AXIS_SCROLL),
                event.getAxisValue(MotionEvent.AXIS_HSCROLL),
                event.getAxisValue(MotionEvent.AXIS_X),
                event.getAxisValue(MotionEvent.AXIS_Y),
                event.getButtonState());
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
