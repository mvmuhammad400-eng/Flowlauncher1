package com.flowlauncher;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private List<AppEntry> apps = new ArrayList<>();
    private List<AppEntry> filtered = new ArrayList<>();
    private GridView grid;
    private AppAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("flow_launcher", MODE_PRIVATE);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        setContentView(buildHome());
        loadApps();
        adapter.notifyDataSetChanged();
    }

    private View buildHome() {
        FrameLayout root = new FrameLayout(this);
        GradientDrawable background = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xFF10131A, 0xFF202737, 0xFF10131A}
        );
        root.setBackground(background);
        root.setFitsSystemWindows(false);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(8), dp(28), dp(8), dp(8));
        root.addView(column, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ));

        FrameLayout settingsButton = iconFrame(dp(44));
        settingsButton.setForeground(gravityGlass(dp(18), 28));
        TextView gear = centeredText("⚙");
        gear.setTextSize(20);
        gear.setTextColor(Color.WHITE);
        settingsButton.addView(gear);
        settingsButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showSettings(); }
        });

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.END);
        top.addView(settingsButton);
        column.addView(top, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(52)
        ));

        grid = new GridView(this);
        grid.setNumColumns(5);
        grid.setVerticalSpacing(dp(8));
        grid.setHorizontalSpacing(dp(3));
        grid.setPadding(dp(4), dp(4), dp(4), dp(4));
        grid.setClipToPadding(false);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        adapter = new AppAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                AppEntry app = filtered.get(position);
                int[] location = new int[2];
                view.getLocationInWindow(location);
                launchApp(app.packageName, location[0], location[1], view.getWidth(), view.getHeight());
            }
        });
        column.addView(grid, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ));

        LinearLayout searchWrap = new LinearLayout(this);
        searchWrap.setGravity(Gravity.CENTER);
        searchWrap.setPadding(dp(18), dp(4), dp(18), dp(4));
        FrameLayout search = new FrameLayout(this);
        search.setBackground(gravityGlass(dp(24), 55));
        EditText input = new EditText(this);
        input.setHint("Search apps");
        input.setHintTextColor(0x99FFFFFF);
        input.setTextColor(Color.WHITE);
        input.setSingleLine(true);
        input.setTextSize(14);
        input.setBackground(null);
        input.setPadding(dp(18), dp(10), dp(18), dp(10));
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filter(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        search.addView(input);
        searchWrap.addView(search, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(48)
        ));
        column.addView(searchWrap);

        TextView controls = new TextView(this);
        controls.setText("Controls");
        controls.setTextSize(11);
        controls.setTextColor(0xCCFFFFFF);
        controls.setGravity(Gravity.CENTER);
        controls.setBackground(gravityGlass(dp(12), 35));
        controls.setPadding(dp(12), dp(4), dp(12), dp(4));
        LinearLayout controlsWrap = new LinearLayout(this);
        controlsWrap.setGravity(Gravity.CENTER);
        controlsWrap.addView(controls);
        column.addView(controlsWrap, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(24)
        ));

        LinearLayout dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER);
        dock.setBackground(gravityGlass(dp(24), 55));
        dock.setPadding(dp(8), dp(6), dp(8), dp(6));
        LinearLayout dockWrap = new LinearLayout(this);
        dockWrap.setPadding(dp(18), dp(4), dp(18), dp(20));
        dockWrap.addView(dock, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(74)
        ));
        column.addView(dockWrap);

        adapter.setDock(dock);
        return root;
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN, null);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(intent, 0);
        apps.clear();
        for (ResolveInfo info : resolved) {
            String pkg = info.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            String label = info.loadLabel(pm).toString();
            Drawable icon = info.loadIcon(pm);
            apps.add(new AppEntry(label, pkg, icon));
        }
        Collections.sort(apps, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry left, AppEntry right) {
                return left.label.toLowerCase().compareTo(right.label.toLowerCase());
            }
        });
        filtered.clear();
        filtered.addAll(apps);
    }

    private void filter(String query) {
        filtered.clear();
        for (AppEntry app : apps) {
            if (app.label.toLowerCase().contains(query.toLowerCase())) filtered.add(app);
        }
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void launchApp(String packageName, int x, int y, int width, int height) {
        Intent intent = getPackageManager().getLaunchIntentForPackage(packageName);
        if (intent == null) return;
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 16) {
            ActivityOptions options = ActivityOptions.makeScaleUpAnimation(
                null, x, y, width, height
            );
            startActivity(intent, options.toBundle());
        } else {
            startActivity(intent);
        }
    }

    private void showSettings() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.setBackground(gravityGlass(dp(24), 55));

        addSettingTitle(card, "Icons and animation");
        addSlider(card, "Icon size", "iconSize", 42, 68, 52);
        addSlider(card, "Animation duration", "animationDuration", 160, 500, 260);
        addSlider(card, "Bounce spring feel", "bounce", 0, 100, 35);
        addSlider(card, "Row delay stagger", "rowDelay", 0, 90, 32);
        addSettingTitle(card, "Icon shape");
        String[] shapes = {"Squircle", "Circle", "Rounded", "Square"};
        String selected = prefs.getString("iconShape", "Squircle");
        for (String shape : shapes) {
            TextView row = new TextView(this);
            row.setText((shape.equals(selected) ? "● " : "○ ") + shape);
            row.setTextColor(Color.WHITE);
            row.setTextSize(16);
            row.setPadding(dp(4), dp(7), dp(4), dp(7));
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    prefs.edit().putString("iconShape", shape).apply();
                    adapter.notifyDataSetChanged();
                    android.widget.Toast.makeText(MainActivity.this, shape, android.widget.Toast.LENGTH_SHORT).show();
                }
            });
            card.addView(row);
        }
        addSettingTitle(card, "Glass");
        addSlider(card, "Liquid effect", "liquid", 0, 100, 55);
        addSlider(card, "Rim light", "rim", 0, 100, 35);

        TextView close = new TextView(this);
        close.setText("Animation Test");
        close.setTextColor(Color.WHITE);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(12), dp(12), dp(12), dp(12));
        close.setBackground(gravityGlass(dp(18), 55));
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { adapter.notifyDataSetChanged(); }
        });
        card.addView(close);

        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackground(new ColorDrawable(0xF010131A));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        );
        lp.setMargins(dp(20), dp(20), dp(20), dp(20));
        overlay.addView(card, lp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setContentView(buildHome()); }
        });
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {}
        });
        setContentView(overlay);
    }

    private void addSettingTitle(LinearLayout card, String title) {
        TextView view = new TextView(this);
        view.setText(title);
        view.setTextColor(Color.WHITE);
        view.setTextSize(16);
        view.setPadding(dp(2), dp(10), dp(2), dp(4));
        card.addView(view);
    }

    private void addSlider(LinearLayout card, String label, String key, int min, int max, int defaultValue) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText(label);
        title.setTextColor(0xEEFFFFFF);
        title.setTextSize(13);
        SeekBar seek = new SeekBar(this);
        int value = prefs.getInt(key, defaultValue);
        seek.setMax(max - min);
        seek.setProgress(value - min);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                prefs.edit().putInt(key, min + progress).apply();
                if (grid != null) adapter.notifyDataSetChanged();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        wrap.addView(title);
        wrap.addView(seek);
        card.addView(wrap);
    }

    private FrameLayout iconFrame(int size) {
        FrameLayout frame = new FrameLayout(this);
        frame.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        return frame;
    }

    private TextView centeredText(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        );
        view.setLayoutParams(lp);
        return view;
    }

    private GradientDrawable gravityGlass(int radius, int rim) {
        float r = dp(radius);
        GradientDrawable drawable = new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[]{0x40FFFFFF, 0x12FFFFFF}
        );
        drawable.setCornerRadius(r);
        drawable.setStroke(dp(1), 0x55FFFFFF);
        return drawable;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private class AppEntry {
        final String label;
        final String packageName;
        final Drawable icon;
        AppEntry(String label, String packageName, Drawable icon) {
            this.label = label;
            this.packageName = packageName;
            this.icon = icon;
        }
    }

    private class AppAdapter extends BaseAdapter {
        private LinearLayout dock;
        void setDock(LinearLayout dock) {
            this.dock = dock;
            notifyDataSetChanged();
        }
        @Override public int getCount() { return filtered.size(); }
        @Override public Object getItem(int position) { return filtered.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout item = convertView instanceof LinearLayout ? (LinearLayout) convertView :
                new LinearLayout(MainActivity.this);
            if (convertView == null) {
                item.setOrientation(LinearLayout.VERTICAL);
                item.setGravity(Gravity.CENTER);
                item.setPadding(dp(2), dp(4), dp(2), dp(4));
            }
            item.removeAllViews();
            AppEntry app = filtered.get(position);
            int iconSize = dp(prefs.getInt("iconSize", 52));
            ImageView image = new ImageView(MainActivity.this);
            image.setImageDrawable(app.icon);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            item.addView(image, new LinearLayout.LayoutParams(iconSize, iconSize));
            TextView label = new TextView(MainActivity.this);
            label.setText(app.label);
            label.setTextColor(Color.WHITE);
            label.setTextSize(9);
            label.setSingleLine(true);
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(1);
            label.setShadowLayer(3f, 0f, 1f, 0xCC000000);
            item.addView(label, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(18)
            ));

            if (dock != null && dock.getChildCount() == 0) {
                dock.removeAllViews();
                for (int i = 0; i < filtered.size() && i < 5; i++) {
                    AppEntry pinned = filtered.get(i);
                    ImageView dockIcon = new ImageView(MainActivity.this);
                    dockIcon.setImageDrawable(pinned.icon);
                    dockIcon.setPadding(dp(5), dp(5), dp(5), dp(5));
                    dockIcon.setLayoutParams(new LinearLayout.LayoutParams(0, dp(58), 1f));
                    dockIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    dockIcon.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            launchApp(pinned.packageName,
                                (int)dockIcon.getX(), (int)dockIcon.getY(),
                                dockIcon.getWidth(), dockIcon.getHeight());
                        }
                    });
                    dock.addView(dockIcon);
                }
            }
            item.startAnimation(android.view.animation.AnimationUtils.loadAnimation(
                MainActivity.this, android.R.anim.fade_in
            ));
            return item;
        }
    }
}
