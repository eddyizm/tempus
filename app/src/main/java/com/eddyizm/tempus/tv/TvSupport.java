package com.eddyizm.tempus.tv;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.app.UiModeManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.core.graphics.ColorUtils;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;
import androidx.media3.common.util.UnstableApi;

import com.eddyizm.tempus.R;
import com.eddyizm.tempus.ui.activity.MainActivity;
import com.eddyizm.tempus.ui.fragment.PlayerBottomSheetFragment;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.color.MaterialColors;

/** Remote-control support. Does nothing on phones and tablets. */
@OptIn(markerClass = UnstableApi.class)
public final class TvSupport {

    private TvSupport() {
    }

    public static boolean isTv(Context context) {
        UiModeManager ui = (UiModeManager) context.getSystemService(Context.UI_MODE_SERVICE);
        PackageManager pm = context.getPackageManager();
        return (ui != null && ui.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION)
                || pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
                || pm.hasSystemFeature("amazon.hardware.fire_tv");
    }

    public static void install(Application app) {
        if (!isTv(app)) return;

        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle state) {
                if (activity instanceof FragmentActivity) {
                    ((FragmentActivity) activity).getSupportFragmentManager()
                            .registerFragmentLifecycleCallbacks(fragments, true);
                }
            }

            @Override
            public void onActivityPostCreated(@NonNull Activity activity, @Nullable Bundle state) {
                highlightFocus(activity.getWindow());
            }

            @Override
            public void onActivityStarted(@NonNull Activity activity) {
                // onActivityPostCreated only exists from API 29
                highlightFocus(activity.getWindow());
            }

            @Override public void onActivityResumed(@NonNull Activity activity) { }
            @Override public void onActivityPaused(@NonNull Activity activity) { }
            @Override public void onActivityStopped(@NonNull Activity activity) { }
            @Override public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle out) { }
            @Override public void onActivityDestroyed(@NonNull Activity activity) { }
        });
    }

    private static final FragmentManager.FragmentLifecycleCallbacks fragments =
            new FragmentManager.FragmentLifecycleCallbacks() {
                @Override
                public void onFragmentStarted(@NonNull FragmentManager fm, @NonNull Fragment f) {
                    // Dialogs and popup sheets live in their own window
                    if (f instanceof DialogFragment) {
                        Dialog dialog = ((DialogFragment) f).getDialog();
                        if (dialog != null) highlightFocus(dialog.getWindow());
                    }
                }

                @Override
                public void onFragmentViewCreated(@NonNull FragmentManager fm, @NonNull Fragment f,
                                                  @NonNull View view, @Nullable Bundle state) {
                    if (f instanceof PlayerBottomSheetFragment && f.getActivity() instanceof MainActivity) {
                        setUpPlayer((MainActivity) f.getActivity(), view);
                    }
                }
            };

    // ---- Focus ring ----

    private static void highlightFocus(@Nullable Window window) {
        if (window == null) return;
        View decor = window.getDecorView();
        if (decor.getTag(R.id.tv_focus_installed) != null) return;
        decor.setTag(R.id.tv_focus_installed, Boolean.TRUE);

        final View[] marked = new View[1];
        final Drawable[] original = new Drawable[1];
        decor.getViewTreeObserver().addOnGlobalFocusChangeListener((oldFocus, newFocus) -> {
            if (marked[0] != null) {
                marked[0].setForeground(original[0]);
                marked[0] = null;
            }
            if (newFocus == null || isContainer(newFocus)) return;
            marked[0] = newFocus;
            original[0] = newFocus.getForeground();
            newFocus.setForeground(ring(newFocus));
        });
    }

    private static boolean isContainer(View v) {
        String name = v.getClass().getName();
        return v instanceof androidx.recyclerview.widget.RecyclerView
                || v instanceof android.widget.ScrollView
                || v instanceof androidx.core.widget.NestedScrollView
                || name.contains("ComposeView");
    }

    private static Drawable ring(View v) {
        float dp = v.getResources().getDisplayMetrics().density;
        int color = MaterialColors.getColor(v, androidx.appcompat.R.attr.colorPrimary, Color.WHITE);
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(8 * dp);
        d.setStroke(Math.round(3 * dp), color);
        d.setColor(ColorUtils.setAlphaComponent(color, 48));
        return d;
    }

    // ---- Player sheet: keep focus on what is actually visible ----

    private static void setUpPlayer(MainActivity activity, View player) {
        // The cover is the way into the full player; a focusable bar around buttons confuses D-pad search
        player.findViewById(R.id.player_header_layout).setFocusable(false);
        View cover = player.findViewById(R.id.player_header_media_cover_image);
        cover.setFocusable(true);
        cover.setOnClickListener(v -> activity.expandBottomSheet());
        player.findViewById(R.id.player_header_seek_bar).setFocusable(false);

        // The fragment can be created before the activity has finished wiring up the sheet
        player.post(() -> {
            if (activity.bottomSheetBehavior == null) return;
            activity.bottomSheetBehavior.addBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() {
                @Override
                public void onStateChanged(@NonNull View sheet, int state) {
                    applyFocusRules(activity, player);
                    if (state == BottomSheetBehavior.STATE_EXPANDED) {
                        focusLater(player, androidx.media3.ui.R.id.exo_play_pause);
                    } else if (state == BottomSheetBehavior.STATE_COLLAPSED) {
                        focusLater(player, R.id.player_header_media_cover_image);
                    }
                }

                @Override
                public void onSlide(@NonNull View sheet, float offset) { }
            });
            player.getViewTreeObserver().addOnGlobalLayoutListener(() -> applyFocusRules(activity, player));
            applyFocusRules(activity, player);
        });
    }

    private static void focusLater(View root, int id) {
        root.postDelayed(() -> {
            View target = root.findViewById(id);
            if (target != null) target.requestFocus();
        }, 250);
    }

    private static void applyFocusRules(MainActivity activity, View player) {
        boolean expanded = activity.isBottomSheetExpanded();
        View queue = player.findViewById(R.id.player_queue_compose_view);
        boolean queueOpen = queue != null && queue.getVisibility() == View.VISIBLE;

        allow(player.findViewById(R.id.player_body_layout), expanded);
        allow(player.findViewById(R.id.player_header_layout), !expanded);
        allow(player.findViewById(R.id.player_controller_container), !queueOpen);
        allow(activity.findViewById(R.id.nav_host_fragment), !expanded);
        allow(activity.findViewById(R.id.bottom_navigation), !expanded);
        allow(activity.findViewById(R.id.nav_view), !expanded);
    }

    private static void allow(@Nullable View view, boolean allowed) {
        if (!(view instanceof ViewGroup)) return;
        int wanted = allowed ? ViewGroup.FOCUS_AFTER_DESCENDANTS : ViewGroup.FOCUS_BLOCK_DESCENDANTS;
        ViewGroup group = (ViewGroup) view;
        if (group.getDescendantFocusability() != wanted) group.setDescendantFocusability(wanted);
    }

    // ---- Menu button = long press ----

    public static boolean handleMenuKey(Activity activity, KeyEvent event) {
        if (event.getKeyCode() != KeyEvent.KEYCODE_MENU || !isTv(activity)) return false;
        View focused = activity.getCurrentFocus();
        if (focused == null) return false;
        if (event.getAction() == KeyEvent.ACTION_UP) focused.performLongClick();
        return true;
    }
}
