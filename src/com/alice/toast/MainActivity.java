package com.alice.toast;

import android.app.Activity;
import android.app.Dialog;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static com.alice.toast.ToastUi.*;

public final class MainActivity extends Activity {
    static final int INK = ToastUi.INK, MUTED = ToastUi.MUTED, ACCENT = ToastUi.ACCENT,
            MILK = ToastUi.MILK, CREAM = ToastUi.CREAM, WHITE = ToastUi.SURFACE;
    private static final String ALL = "全部", NO_LAUNCHER = "无独立入口", ORIGINAL = "锤子原版";
    static final String PACK_NAME = Product.NAME;
    static final String CUSTOM_NAME = Product.CUSTOM;
    static final String COPYRIGHT = "锤子原版图标版权归锤子科技所有";
    static final int MAX_CONTENT_DP = 860;
    private static final String[] NAV_LABELS = {"图库", "本机", "导出", "反馈"};
    private static final String[] LIB_MODES = {"原创", "通用", "锤子原版", "收藏"};
    private static final Map<String, String> SHORT_LABELS = new HashMap<>();
    static {
        SHORT_LABELS.put("Google Play 游戏", "Play 游戏");
        SHORT_LABELS.put("Google 云端硬盘", "Google 云盘");
    }

    private static final class Icon {
        final String id, name, nameLower, section, packages, original, keywords, launcherNote;
        final boolean officialOnly;
        Icon(String line, Map<String, String> aliases, Map<String, String> inactive, boolean officialOnly) {
            this.officialOnly = officialOnly;
            String[] fields = line.split("\t", -1);
            id = fields[0];
            name = fields[1];
            nameLower = name.toLowerCase(Locale.ROOT);
            section = fields[2];
            packages = fields[3];
            original = fields.length > 4 ? fields[4] : "";
            List<String> notes = new ArrayList<>();
            for (String pkg : packages.split(" ")) if (inactive.containsKey(pkg)) notes.add(inactive.get(pkg));
            launcherNote = String.join("\n", notes);
            String extra = fields.length > 5 ? fields[5] : "";
            keywords = (extra + " " + (launcherNote.isEmpty() ? "" : NO_LAUNCHER + " ")
                    + name + " " + packages + " " + section + " " + id + " "
                    + aliases.getOrDefault(id, "")).toLowerCase(Locale.ROOT);
        }
        boolean matchesSection(String type) {
            return ALL.equals(type) || section.equals(type) || (NO_LAUNCHER.equals(type) && !launcherNote.isEmpty());
        }
        int searchRank(String query) {
            if (nameLower.equals(query)) return 0;
            if (nameLower.startsWith(query)) return 1;
            return nameLower.contains(query) ? 2 : 3;
        }
        boolean replaced(boolean enabled) { return enabled && !original.isEmpty(); }
        String key(boolean enabled) { return replaced(enabled) ? "s/" + original : "t/" + id; }
    }

    private final List<Icon> library = new ArrayList<>(), results = new ArrayList<>();
    private final Set<String> libraryIds = new HashSet<>();
    private final Map<String, String> keyLabels = new HashMap<>();
    private final Set<String> sections = new TreeSet<>(Collator.getInstance(Locale.CHINA));
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable pendingSearch = this::refreshLibrary;
    private final Tiles tiles = new Tiles();
    private final TextView[] modeButtons = new TextView[LIB_MODES.length];
    private final View[] navItems = new View[NAV_LABELS.length];
    private final ImageView[] navIcons = new ImageView[NAV_LABELS.length];
    private final TextView[] navTexts = new TextView[NAV_LABELS.length];

    private IconLoader iconLoader;
    private RedrawStore redrawStore;
    private Updates.Screen updates;
    private CustomUi custom;
    private ExportPage exportPage;
    private FeedbackPage feedbackPage;
    private SharedPreferences favorites;

    private LinearLayout shell, navChrome, navContainer, libraryPage, header, choosingBanner, chips;
    private View navDivider;
    private FrameLayout pageHost;
    private TextView countBadge, choosingLabel, empty, notice, feedbackNavBadge;
    private HorizontalScrollView categoriesScroll;
    private EditText query;
    private GridView grid;

    private boolean picking;
    private boolean railMode;
    private int tab; // 0=图库, 1=本机, 2=导出, 3=反馈
    private int mode; // 0=原创, 1=通用, 2=锤子原版, 3=收藏
    private String section = ALL;
    private int thumbPx;
    private Object backCallback;
    private boolean backRegistered;
    private boolean imeVisible;
    private int sysLeft, sysTop, sysRight, sysBottom;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        iconLoader = new IconLoader(this);
        iconLoader.preloadResIds();
        redrawStore = new RedrawStore(this);
        favorites = getSharedPreferences("favorites", MODE_PRIVATE);
        thumbPx = Math.max(128, Math.min(192, dp(64)));

        String action = getIntent().getAction();
        picking = Intent.ACTION_PICK.equals(action) || Intent.ACTION_GET_CONTENT.equals(action)
                || "org.adw.launcher.icons.ACTION_PICK_ICON".equals(action)
                || "com.phonemetra.turbo.launcher.icons.ACTION_PICK_ICON".equals(action);
        if (!picking) updates = new Updates.Screen(this, Product.UPDATES);

        if (state != null) {
            tab = picking ? 0 : state.getInt("tab", 0);
            mode = state.getInt("mode", 0);
            section = state.getString("section", ALL);
        }

        if (!picking) {
            custom = new CustomUi(this, redrawStore, state);
            custom.setStateChangedListener(this::onSharedStateChanged);
            exportPage = new ExportPage(this, custom);
            feedbackPage = new FeedbackPage(this, custom, redrawStore, updates);
        }

        buildLibraryPage();
        buildShell();
        setContentView(shell);

        shell.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                android.graphics.Insets ime = insets.getInsets(WindowInsets.Type.ime());
                sysLeft = bars.left;
                sysTop = bars.top;
                sysRight = bars.right;
                sysBottom = Math.max(bars.bottom, ime.bottom);
                imeVisible = insets.isVisible(WindowInsets.Type.ime());
            } else {
                sysLeft = insets.getSystemWindowInsetLeft();
                sysTop = insets.getSystemWindowInsetTop();
                sysRight = insets.getSystemWindowInsetRight();
                sysBottom = insets.getSystemWindowInsetBottom();
                imeVisible = sysBottom > dp(120);
            }
            applyResponsiveLayout();
            return insets;
        });

        applyResponsiveLayout();
        if (state != null) query.setText(state.getString("query", ""));
        watch(query, () -> {
            mainHandler.removeCallbacks(pendingSearch);
            mainHandler.postDelayed(pendingSearch, 120);
        });
        empty.setText("正在读取图标…");
        iconLoader.run(this::readLibrary);
        switchTab(tab);
        syncNavBadges();
        syncBackCallback();
    }

    private void buildLibraryPage() {
        libraryPage = ToastUi.layout(this, true);
        libraryPage.setFocusableInTouchMode(true);
        libraryPage.setBackgroundColor(MILK);

        // Choosing-for-app banner (shown only when picking from Tab "本机").
        choosingBanner = ToastUi.layout(this, false);
        choosingBanner.setBackground(roundStroke(this, ToastUi.ACCENT_SOFT, 14, ACCENT, 1));
        choosingBanner.setPadding(dp(12), dp(8), dp(8), dp(8));
        choosingLabel = ToastUi.text(this, "", 13, ACCENT, true);
        choosingBanner.addView(choosingLabel, new LinearLayout.LayoutParams(0, -2, 1));
        TextView cancelPick = secondaryButton(this, "取消");
        cancelPick.setTextSize(12);
        cancelPick.setMinHeight(dp(32));
        cancelPick.setPadding(dp(12), 0, dp(12), 0);
        cancelPick.setOnClickListener(v -> {
            if (custom != null) custom.cancelChoosing();
            finishPickingForApp();
        });
        choosingBanner.addView(cancelPick, -2, dp(32));
        choosingBanner.setVisibility(View.GONE);
        libraryPage.addView(choosingBanner, gapTop(this, -2, 4));

        // Compact header.
        header = ToastUi.layout(this, false);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.toast_self);
        header.addView(logo, dp(38), dp(38));
        TextView title = ToastUi.text(this, PACK_NAME, 21, INK, true);
        title.setPadding(dp(10), 0, dp(8), 0);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        countBadge = badge(this, "读取中", CREAM, MUTED);
        header.addView(countBadge, -2, -2);
        libraryPage.addView(header, -1, dp(52));

        // Fixed-height 4-way segmented capsule.
        LinearLayout segment = ToastUi.layout(this, false);
        segment.setBackground(round(this, CREAM, 14));
        int sp = dp(3);
        segment.setPadding(sp, sp, sp, sp);
        for (int i = 0; i < LIB_MODES.length; i++) {
            final int next = i;
            TextView b = ToastUi.text(this, LIB_MODES[i], 13, MUTED, false);
            b.setGravity(Gravity.CENTER);
            b.setOnClickListener(v -> {
                hideKeyboard();
                mode = next;
                section = ALL;
                rebuildChips();
                refreshLibrary();
                chips.post(() -> categoriesScroll.scrollTo(0, 0));
            });
            modeButtons[i] = b;
            segment.addView(b, new LinearLayout.LayoutParams(0, -1, 1));
        }
        libraryPage.addView(segment, gapTop(this, dp(38), 2));

        // Search bar.
        LinearLayout bar = ToastUi.layout(this, false);
        bar.setBackground(roundStroke(this, WHITE, 14, BORDER, 1));
        bar.setPadding(dp(12), 0, dp(4), 0);
        Drawable sIcon = ToastIcons.search(this, 18);
        sIcon.setTint(MUTED);
        ImageView searchIv = new ImageView(this);
        searchIv.setImageDrawable(sIcon);
        bar.addView(searchIv, dp(18), dp(18));
        query = search("搜索应用、分类或包名");
        bar.addView(query, new LinearLayout.LayoutParams(0, -1, 1));
        ImageView clear = new ImageView(this);
        Drawable cIcon = ToastIcons.close(this, 16);
        cIcon.setTint(MUTED);
        clear.setImageDrawable(cIcon);
        clear.setPadding(dp(10), dp(10), dp(10), dp(10));
        clear.setContentDescription("清空搜索");
        clear.setVisibility(View.INVISIBLE);
        clear.setOnClickListener(v -> query.setText(""));
        watch(query, () -> clear.setVisibility(query.length() > 0 ? View.VISIBLE : View.INVISIBLE));
        bar.addView(clear, dp(38), dp(38));
        libraryPage.addView(bar, gapTop(this, dp(42), 8));

        // Category chips.
        categoriesScroll = new HorizontalScrollView(this);
        categoriesScroll.setHorizontalScrollBarEnabled(false);
        chips = ToastUi.layout(this, false);
        categoriesScroll.addView(chips);
        libraryPage.addView(categoriesScroll, gapTop(this, dp(42), 4));

        // Smartisan copyright notice (visible on mode == 2 only).
        notice = ToastUi.text(this, COPYRIGHT, 11, MUTED, false);
        notice.setGravity(Gravity.CENTER);
        notice.setBackground(round(this, CREAM, 10));
        notice.setVisibility(View.GONE);
        libraryPage.addView(notice, gapTop(this, dp(30), 2));

        // Icon grid.
        grid = new GridView(this);
        grid.setPadding(0, dp(8), 0, dp(10));
        grid.setClipToPadding(false);
        grid.setVerticalScrollBarEnabled(false);
        grid.setAdapter(tiles);
        grid.setSelector(ToastUi.round(this, CREAM, 14));
        grid.setDrawSelectorOnTop(false);
        grid.setVerticalSpacing(dp(4));
        grid.setOnItemClickListener((parent, view, position, id) -> preview(results.get(position)));

        empty = ToastUi.multiline(this, "没有找到图标，试试其他分类或关键词", 13, MUTED);
        empty.setGravity(Gravity.CENTER);
        libraryPage.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        libraryPage.addView(empty, new LinearLayout.LayoutParams(-1, 0, 1));
        grid.setEmptyView(empty);

        libraryPage.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) ->
                updateImeChrome(b - t));
    }

    private void buildShell() {
        shell = ToastUi.layout(this, true);
        shell.setBackgroundColor(MILK);

        pageHost = new FrameLayout(this);
        pageHost.setBackgroundColor(MILK);
        pageHost.addView(libraryPage, new FrameLayout.LayoutParams(-1, -1));
        if (!picking) {
            pageHost.addView(custom.rootView(), new FrameLayout.LayoutParams(-1, -1));
            pageHost.addView(exportPage.rootView(), new FrameLayout.LayoutParams(-1, -1));
            pageHost.addView(feedbackPage.rootView(), new FrameLayout.LayoutParams(-1, -1));
        }

        navChrome = ToastUi.layout(this, true);
        navChrome.setBackgroundColor(MILK);
        navDivider = new View(this);
        navDivider.setBackgroundColor(BORDER);
        navContainer = ToastUi.layout(this, false);

        for (int i = 0; i < NAV_LABELS.length; i++) {
            final int next = i;
            FrameLayout wrap = new FrameLayout(this);
            wrap.setBackground(ripple(this, Color.TRANSPARENT, 14, 0));
            wrap.setFocusable(true);

            LinearLayout inner = ToastUi.layout(this, true);
            inner.setGravity(Gravity.CENTER);
            ImageView iv = new ImageView(this);
            Drawable d = makeNavIcon(i);
            iv.setImageDrawable(d);
            navIcons[i] = iv;
            inner.addView(iv, dp(22), dp(22));
            TextView lbl = ToastUi.text(this, NAV_LABELS[i], 11, MUTED, true);
            lbl.setGravity(Gravity.CENTER);
            navTexts[i] = lbl;
            LinearLayout.LayoutParams lblLp = new LinearLayout.LayoutParams(-2, -2);
            lblLp.topMargin = dp(3);
            inner.addView(lbl, lblLp);

            wrap.addView(inner, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
            if (i == 3) {
                feedbackNavBadge = ToastUi.text(this, "", 10, Color.WHITE, true);
                feedbackNavBadge.setGravity(Gravity.CENTER);
                feedbackNavBadge.setBackground(round(this, DANGER, 9));
                feedbackNavBadge.setPadding(dp(5), 0, dp(5), 0);
                feedbackNavBadge.setMinWidth(dp(16));
                feedbackNavBadge.setVisibility(View.GONE);
                FrameLayout.LayoutParams bLp = new FrameLayout.LayoutParams(-2, dp(16), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
                bLp.topMargin = dp(4);
                bLp.leftMargin = dp(14);
                wrap.addView(feedbackNavBadge, bLp);
            }
            wrap.setOnClickListener(v -> {
                hideKeyboard();
                switchTab(next);
            });
            navItems[i] = wrap;
            navContainer.addView(wrap);
        }

        navChrome.addView(navDivider);
        navChrome.addView(navContainer);

        shell.addView(pageHost);
        shell.addView(navChrome);
    }

    private Drawable makeNavIcon(int index) {
        switch (index) {
            case 0: return ToastIcons.grid(this, 22);
            case 1: return ToastIcons.apps(this, 22);
            case 2: return ToastIcons.export(this, 22);
            default: return ToastIcons.feedback(this, 22);
        }
    }

    private void applyResponsiveLayout() {
        int availW = Math.max(1, getResources().getDisplayMetrics().widthPixels - sysLeft - sysRight);
        float density = getResources().getDisplayMetrics().density;
        int widthDp = Math.round(availW / density);
        boolean nextRail = !picking && widthDp >= 600;
        railMode = nextRail;

        boolean showNav = !picking && !(custom != null && custom.choosing()) && !imeVisible;
        navChrome.setVisibility(showNav ? View.VISIBLE : View.GONE);

        shell.removeAllViews();
        navChrome.removeAllViews();
        if (railMode) {
            shell.setOrientation(LinearLayout.HORIZONTAL);
            navChrome.setOrientation(LinearLayout.HORIZONTAL);
            navContainer.setOrientation(LinearLayout.VERTICAL);
            navContainer.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
            navChrome.setPadding(sysLeft, sysTop + dp(12), 0, sysBottom + dp(12));
            for (int i = 0; i < navItems.length; i++) {
                LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(dp(68), dp(60));
                itemLp.bottomMargin = dp(6);
                navItems[i].setLayoutParams(itemLp);
            }
            navChrome.addView(navContainer, new LinearLayout.LayoutParams(dp(82), -1));
            navChrome.addView(navDivider, new LinearLayout.LayoutParams(1, -1));
            shell.addView(navChrome, new LinearLayout.LayoutParams(-2, -1));
            shell.addView(pageHost, new LinearLayout.LayoutParams(0, -1, 1));
        } else {
            shell.setOrientation(LinearLayout.VERTICAL);
            navChrome.setOrientation(LinearLayout.VERTICAL);
            navContainer.setOrientation(LinearLayout.HORIZONTAL);
            navContainer.setGravity(Gravity.CENTER_VERTICAL);
            navChrome.setPadding(sysLeft, 0, sysRight, sysBottom);
            for (int i = 0; i < navItems.length; i++) {
                LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(0, dp(58), 1);
                navItems[i].setLayoutParams(itemLp);
            }
            navChrome.addView(navDivider, new LinearLayout.LayoutParams(-1, 1));
            navChrome.addView(navContainer, new LinearLayout.LayoutParams(-1, dp(62)));
            shell.addView(pageHost, new LinearLayout.LayoutParams(-1, 0, 1));
            shell.addView(navChrome, new LinearLayout.LayoutParams(-1, -2));
        }

        int pageLeft = railMode ? 0 : sysLeft;
        int pageRight = sysRight;
        int pageBottom = (!picking && showNav && !railMode) ? 0 : sysBottom;

        int libHPad = horizontalPadding(16);
        libraryPage.setPadding(pageLeft + libHPad, sysTop + dp(6), pageRight + libHPad, pageBottom);
        if (!picking) {
            custom.applyInsets(pageLeft, sysTop, pageRight, pageBottom);
            exportPage.applyInsets(pageLeft, sysTop, pageRight, pageBottom);
            feedbackPage.applyInsets(pageLeft, sysTop, pageRight, pageBottom);
        }

        int hostAvailPx = railMode ? availW - dp(84) : availW;
        int contentDp = Math.min(MAX_CONTENT_DP, Math.round(hostAvailPx / density));
        grid.setNumColumns(Math.max(3, Math.min(10, (contentDp - 32) / 84)));
        updateImeChrome(libraryPage.getHeight() > 0 ? libraryPage.getHeight() : getResources().getDisplayMetrics().heightPixels);
    }

    private void updateImeChrome(int height) {
        if (header != null) {
            header.setVisibility(imeVisible && height < dp(480) && query.hasFocus() ? View.GONE : View.VISIBLE);
        }
        boolean showNav = !picking && !(custom != null && custom.choosing()) && !imeVisible;
        if (navChrome != null) navChrome.setVisibility(showNav ? View.VISIBLE : View.GONE);
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        thumbPx = Math.max(128, Math.min(192, dp(64)));
        applyResponsiveLayout();
    }

    private void switchTab(int next) {
        if (picking) next = 0;
        tab = next;
        libraryPage.setVisibility(next == 0 ? View.VISIBLE : View.GONE);
        if (!picking) {
            custom.rootView().setVisibility(next == 1 ? View.VISIBLE : View.GONE);
            exportPage.rootView().setVisibility(next == 2 ? View.VISIBLE : View.GONE);
            feedbackPage.rootView().setVisibility(next == 3 ? View.VISIBLE : View.GONE);
            if (next == 1) custom.onTabSelected();
            else if (next == 2) exportPage.refresh();
            else if (next == 3) {
                custom.ensureAppsLoaded(null);
                feedbackPage.refresh();
            }
        }
        for (int i = 0; i < navItems.length; i++) {
            boolean active = i == next;
            navItems[i].setBackground(round(this, active ? ToastUi.ACCENT_SOFT : Color.TRANSPARENT, 14));
            int color = active ? ACCENT : MUTED;
            navIcons[i].setColorFilter(color);
            navTexts[i].setTextColor(color);
        }
        boolean isChoosing = custom != null && custom.choosing();
        choosingBanner.setVisibility(isChoosing && next == 0 ? View.VISIBLE : View.GONE);
        applyResponsiveLayout();
        syncNavBadges();
        syncBackCallback();
    }

    private void onSharedStateChanged() {
        tiles.notifyDataSetChanged();
        if (exportPage != null) exportPage.refresh();
        if (feedbackPage != null) feedbackPage.refresh();
        syncNavBadges();
    }

    void syncNavBadges() {
        if (feedbackNavBadge == null || redrawStore == null) return;
        int n = redrawStore.count();
        feedbackNavBadge.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
        feedbackNavBadge.setText(n > 99 ? "99+" : String.valueOf(n));
    }

    void enterPickingForApp(String label) {
        choosingLabel.setText("正在为「" + label + "」选图");
        mode = 0;
        section = ALL;
        query.setText("");
        rebuildChips();
        refreshLibrary();
        switchTab(0);
    }

    void finishPickingForApp() {
        choosingBanner.setVisibility(View.GONE);
        switchTab(1);
    }

    void openFeedbackTab(boolean redrawOnly) {
        switchTab(3);
        if (custom != null) custom.openFeedback(redrawOnly);
    }

    int horizontalPadding(int baseDp) {
        int base = dp(baseDp);
        int availW = getResources().getDisplayMetrics().widthPixels - sysLeft - sysRight - (railMode ? dp(83) : 0);
        int max = dp(MAX_CONTENT_DP);
        return availW > max ? (availW - max) / 2 : base;
    }

    boolean hasIcon(String id) { return libraryIds.contains(id); }
    boolean hasOriginalAsset(String id) { return iconLoader.hasOriginalAsset(id); }
    String labelForKey(String key) { return key == null ? null : keyLabels.get(key); }

    List<String> sampleToastKeys(int count) {
        List<String> keys = new ArrayList<>(count);
        for (Icon icon : library) {
            if (!icon.officialOnly) {
                keys.add("t/" + icon.id);
                if (keys.size() >= count) break;
            }
        }
        return keys;
    }

    String sampleOriginalKey() {
        for (Icon icon : library) {
            if (!icon.original.isEmpty()) return "s/" + icon.original;
        }
        return null;
    }

    private void syncBackCallback() {
        if (Build.VERSION.SDK_INT < 33) return;
        boolean need = !picking && (tab != 0 || (custom != null && custom.choosing()));
        if (need && !backRegistered) {
            if (backCallback == null) {
                backCallback = (OnBackInvokedCallback) () -> {
                    handleBack();
                    syncBackCallback();
                };
            }
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, (OnBackInvokedCallback) backCallback);
            backRegistered = true;
        } else if (!need && backRegistered) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback((OnBackInvokedCallback) backCallback);
            backRegistered = false;
        }
    }

    private boolean handleBack() {
        if (custom != null && custom.choosing()) {
            custom.cancelChoosing();
            finishPickingForApp();
            return true;
        }
        if (tab != 0 && !picking) {
            switchTab(0);
            return true;
        }
        return false;
    }

    @Override public void onBackPressed() {
        if (!handleBack()) super.onBackPressed();
        syncBackCallback();
    }

    private void readLibrary() {
        List<Icon> data = new ArrayList<>();
        Map<String, String> aliases = new HashMap<>();
        try (BufferedReader names = new BufferedReader(new InputStreamReader(getAssets().open("search-aliases.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = names.readLine()) != null) {
                String[] pair = line.split("\t", 2);
                if (pair.length == 2) aliases.put(pair[0], pair[1]);
            }
        } catch (IOException ignored) {}
        Map<String, String> inactive = new HashMap<>();
        try (BufferedReader versions = new BufferedReader(new InputStreamReader(getAssets().open("no-launcher.tsv"), StandardCharsets.UTF_8));
             BufferedReader reader = new BufferedReader(new InputStreamReader(getAssets().open("catalog.tsv"), StandardCharsets.UTF_8))) {
            String row;
            while ((row = versions.readLine()) != null) {
                String[] fields = row.split("\t", -1);
                if (fields.length != 4) throw new IOException();
                inactive.put(fields[0], fields[0] + " · " + fields[2] + " · " + fields[3]);
            }
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isEmpty() && !line.startsWith("calendar_d")) data.add(new Icon(line, aliases, inactive, false));
            }
            if (data.isEmpty()) throw new IOException();
            try (BufferedReader variants = new BufferedReader(new InputStreamReader(getAssets().open("official-variants.tsv"), StandardCharsets.UTF_8))) {
                while ((line = variants.readLine()) != null) {
                    data.add(new Icon(resolveArchiveLabel(line), aliases, inactive, true));
                }
            }
        } catch (Exception ex) {
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) empty.setText("图标目录读取失败，请重新安装完整版本");
            });
            return;
        }
        runOnUiThread(() -> {
            if (isDestroyed()) return;
            library.addAll(data);
            for (Icon icon : data) {
                if (!icon.officialOnly) {
                    libraryIds.add(icon.id);
                    keyLabels.putIfAbsent("t/" + icon.id, icon.name);
                }
                if (!icon.original.isEmpty()) {
                    keyLabels.putIfAbsent("s/" + icon.original, icon.name);
                }
                sections.add(icon.section);
            }
            sections.add(NO_LAUNCHER);
            empty.setText("没有找到图标，试试其他分类或关键词");
            rebuildChips();
            refreshLibrary();
        });
    }

    private String resolveArchiveLabel(String line) {
        if (!line.endsWith("\tpending")) return line;
        String[] row = line.split("\t", -1);
        if (row.length != 7) return line;
        String titleText = row[1];
        try {
            android.content.pm.PackageManager pm = getPackageManager();
            CharSequence label = pm.getApplicationLabel(pm.getApplicationInfo(row[3], 0));
            String local = label == null ? "" : label.toString().replaceAll("[\\p{Cntrl}]", " ").trim();
            if (!local.isEmpty() && local.length() <= 100 && !local.equals(row[3])) {
                int suffix = titleText.indexOf(" · ");
                row[1] = local + (suffix < 0 ? "" : titleText.substring(suffix));
                row[5] = titleText + " " + row[5];
                return String.join("\t", row);
            }
        } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException ignored) {}
        row[1] = titleText + "（待核验）";
        return String.join("\t", row);
    }

    private void rebuildChips() {
        chips.removeAllViews();
        Set<String> present = new HashSet<>();
        for (Icon icon : library) {
            if (inTab(icon)) {
                present.add(icon.section);
                if (!icon.launcherNote.isEmpty()) present.add(NO_LAUNCHER);
            }
        }
        Set<String> items = new LinkedHashSet<>();
        items.add(ALL);
        for (String type : sections) {
            if (present.contains(type)) items.add(type);
        }
        if (!items.contains(section)) section = ALL;
        for (String name : items) {
            TextView chip = pill(this, name, section.equals(name));
            chip.setMinHeight(dp(34));
            chip.setPadding(dp(12), 0, dp(12), 0);
            chip.setOnClickListener(v -> { section = name; refreshLibrary(); });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(34));
            params.rightMargin = dp(6);
            chips.addView(chip, params);
        }
    }

    private boolean original(Icon icon) {
        return icon.replaced(icon.officialOnly || mode == 2 || (mode == 3 && favorites.getBoolean("original_" + icon.id, false)));
    }

    private boolean inTab(Icon icon) {
        switch (mode) {
            case 1: return icon.id.startsWith("generic_");
            case 2: return !icon.original.isEmpty();
            case 3: return favorites.getBoolean(icon.id, false);
            default: return !icon.officialOnly;
        }
    }

    private void refreshLibrary() {
        String q = query.getText().toString().trim().toLowerCase(Locale.ROOT);
        results.clear();
        for (Icon item : library) {
            if (item.keywords.contains(q) && inTab(item) && item.matchesSection(section)) results.add(item);
        }
        if (!q.isEmpty()) results.sort(Comparator.comparingInt(icon -> icon.searchRank(q)));
        if (mode == 2) {
            Set<String> shown = new HashSet<>();
            results.removeIf(icon -> !shown.add(icon.original));
        }
        for (int i = 0; i < modeButtons.length; i++) {
            boolean active = i == mode;
            modeButtons[i].setTextColor(active ? INK : MUTED);
            modeButtons[i].setTypeface(active ? android.graphics.Typeface.DEFAULT_BOLD : android.graphics.Typeface.DEFAULT);
            modeButtons[i].setBackground(active ? round(this, WHITE, 11) : null);
        }
        for (int i = 0; i < chips.getChildCount(); i++) {
            TextView chip = (TextView) chips.getChildAt(i);
            stylePill(this, chip, section.contentEquals(chip.getText()));
        }
        countBadge.setText(results.size() + " 枚");
        notice.setVisibility(mode == 2 ? View.VISIBLE : View.GONE);
        empty.setText(mode == 3 && favorites.getAll().isEmpty()
                ? "点开任意图标即可收藏到这里"
                : "没有找到图标，试试其他分类或关键词");
        tiles.notifyDataSetChanged();
        grid.setSelection(0);
    }

    private IconTone.Profile currentTone() {
        return custom != null ? custom.toneProfile() : IconTone.Profile.load(this);
    }

    private void applyEffectiveTone(ImageView iv, String key) {
        IconTone active = currentTone().resolve(key);
        iv.setColorFilter(active == null ? null : active.filter);
        float f = active == null ? 1f : active.scaleFactor();
        iv.setScaleX(f);
        iv.setScaleY(f);
    }

    private void preview(Icon icon) {
        hideKeyboard();
        boolean isOriginal = original(icon);
        String key = icon.key(isOriginal);
        if (picking) {
            iconLoader.loadFull(key, bmp -> {
                if (isFinishing() || isDestroyed()) return;
                if (bmp == null) { message("图标读取失败，请重新安装完整版本"); return; }
                IconTone active = IconTone.Profile.load(this).resolve(key);
                Bitmap processed = null;
                try {
                    Bitmap src = bmp;
                    if (active != null) {
                        processed = IconTone.applyBitmap(bmp, active);
                        src = processed;
                    }
                    Bitmap scaled = Bitmap.createScaledBitmap(src, 192, 192, true);
                    Uri uri = Uri.parse("content://" + getPackageName() + ".icons/" + key);
                    Intent result = new Intent().setDataAndType(uri, "image/png")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            .putExtra("icon", scaled);
                    setResult(RESULT_OK, result);
                    finish();
                } finally {
                    if (processed != null) processed.recycle();
                }
            });
            return;
        }

        LinearLayout body = ToastUi.layout(this, true);
        body.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout stage = new FrameLayout(this);
        stage.setBackground(round(this, CREAM, 20));
        ImageView picture = new ImageView(this);
        picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Bitmap initial = iconLoader.getCachedFull(key);
        if (initial == null) initial = iconLoader.getCachedThumbnail(key, thumbPx);
        if (initial != null) picture.setImageBitmap(initial);
        applyEffectiveTone(picture, key);
        int imgPx = dp(136);
        stage.addView(picture, new FrameLayout.LayoutParams(imgPx, imgPx, Gravity.CENTER));
        body.addView(stage, new LinearLayout.LayoutParams(-1, dp(168)));

        TextView name = ToastUi.text(this, icon.name, 19, INK, true);
        name.setGravity(Gravity.CENTER);
        body.addView(name, gapTop(this, -2, 12));

        LinearLayout tags = ToastUi.layout(this, false);
        tags.setGravity(Gravity.CENTER);
        tags.addView(badge(this, icon.section, CREAM, MUTED));
        TextView srcBadge = badge(this, isOriginal ? "锤子原版" : "吐司原创",
                isOriginal ? CREAM : ToastUi.SUCCESS_SOFT, isOriginal ? INK : ToastUi.SUCCESS);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(-2, -2);
        sLp.leftMargin = dp(6);
        tags.addView(srcBadge, sLp);
        if (currentTone().hasOverride(key)) {
            TextView tBadge = badge(this, "已微调", ToastUi.ACCENT_SOFT, ACCENT);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(-2, -2);
            tLp.leftMargin = dp(6);
            tags.addView(tBadge, tLp);
        }
        if (!isOriginal && redrawStore.hasIcon(icon.id)) {
            TextView rBadge = badge(this, "待重绘", ToastUi.DANGER_SOFT, ToastUi.DANGER);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(-2, -2);
            rLp.leftMargin = dp(6);
            tags.addView(rBadge, rLp);
        }
        body.addView(tags, gapTop(this, -2, 6));

        if (!icon.launcherNote.isEmpty()) {
            TextView note = ToastUi.multiline(this, "以下版本无独立桌面入口\n" + icon.launcherNote, 12, MUTED);
            note.setGravity(Gravity.CENTER);
            body.addView(note, gapTop(this, -2, 8));
        }

        Dialog[] ref = new Dialog[1];
        if (custom != null && custom.choosing()) {
            LinearLayout actions = ToastUi.layout(this, false);
            TextView cancel = secondaryButton(this, "再看看");
            TextView pickBtn = primaryButton(this, "设为图标");
            cancel.setOnClickListener(v -> { if (ref[0] != null) ref[0].dismiss(); });
            pickBtn.setOnClickListener(v -> {
                if (ref[0] != null) ref[0].dismiss();
                custom.save(key);
            });
            actions.addView(cancel, new LinearLayout.LayoutParams(0, dp(46), 1));
            actions.addView(new Space(this), dp(10), 1);
            actions.addView(pickBtn, new LinearLayout.LayoutParams(0, dp(46), 1.4f));
            body.addView(actions, gapTop(this, dp(46), 16));
        } else {
            boolean saved = favorites.getBoolean(icon.id, false);
            LinearLayout listCard = card(this);
            listCard.setPadding(dp(10), dp(4), dp(10), dp(4));
            listCard.addView(actionRow(this, ToastIcons.heart(this, 18, saved),
                    saved ? "取消收藏" : "收藏图标", "加入收藏方便查找与替换", () -> {
                        if (saved) favorites.edit().remove(icon.id).remove("original_" + icon.id).apply();
                        else favorites.edit().putBoolean(icon.id, true).putBoolean("original_" + icon.id, isOriginal).apply();
                        if (ref[0] != null) ref[0].dismiss();
                        if (mode == 3) { rebuildChips(); refreshLibrary(); }
                        else message(saved ? "已取消收藏" : "已收藏");
                    }));
            listCard.addView(divider(this));
            listCard.addView(actionRow(this, ToastIcons.tune(this, 18),
                    currentTone().hasOverride(key) ? "微调此图标（已单独调整）" : "微调此图标",
                    "独立调节大小、亮度、冷暖，导出与桌面选图均生效", () -> {
                        if (ref[0] != null) ref[0].dismiss();
                        if (custom != null) custom.openSingleTone(key, icon.name);
                    }));
            if (!isOriginal && !icon.officialOnly) {
                listCard.addView(divider(this));
                boolean marked = redrawStore.hasIcon(icon.id);
                listCard.addView(actionRow(this, ToastIcons.redraw(this, 18),
                        marked ? "不满意 · 已标记重绘" : "不满意 · 建议重绘",
                        "觉得不像或画得不好？反馈到邮箱按实际情况重绘", () -> {
                            if (ref[0] != null) ref[0].dismiss();
                            redrawStore.showSheet(this, icon.id, icon.name, "", "",
                                    () -> { tiles.notifyDataSetChanged(); syncNavBadges(); if (feedbackPage != null) feedbackPage.refresh(); },
                                    () -> openFeedbackTab(true));
                        }));
            }
            body.addView(listCard, gapTop(this, -2, 14));

            TextView close = secondaryButton(this, "关闭");
            close.setOnClickListener(v -> { if (ref[0] != null) ref[0].dismiss(); });
            body.addView(close, gapTop(this, dp(44), 10));
        }

        Dialog shown = ref[0] = showSheet(this, body);
        if (iconLoader.getCachedFull(key) == null) {
            iconLoader.loadFull(key, bmp -> {
                if (bmp != null && shown.isShowing() && !isFinishing() && !isDestroyed()) {
                    picture.setImageBitmap(bmp);
                }
            });
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (updates != null) updates.resume(tab == 0 && !(custom != null && custom.choosing()));
    }

    @Override protected void onPause() {
        if (updates != null) updates.pause();
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("tab", tab);
        out.putInt("mode", mode);
        out.putString("section", section);
        out.putString("query", query.getText().toString());
        if (custom != null) custom.saveState(out);
        super.onSaveInstanceState(out);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (custom != null) custom.onResult(request, result, data);
    }

    @Override protected void onDestroy() {
        mainHandler.removeCallbacks(pendingSearch);
        if (Build.VERSION.SDK_INT >= 33 && backRegistered) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback((OnBackInvokedCallback) backCallback);
            backRegistered = false;
        }
        iconLoader.shutdown();
        if (custom != null) custom.detach();
        super.onDestroy();
    }

    private static final class TileHolder {
        final ImageView image;
        final TextView label;
        final View dot;
        TileHolder(ImageView image, TextView label, View dot) {
            this.image = image; this.label = label; this.dot = dot;
        }
    }

    private final class Tiles extends BaseAdapter {
        public int getCount() { return results.size(); }
        public Icon getItem(int position) { return results.get(position); }
        public long getItemId(int position) { return position; }

        @Override public View getView(int position, View recycled, ViewGroup parent) {
            LinearLayout tile = (LinearLayout) recycled;
            TileHolder holder;
            if (tile == null) {
                tile = ToastUi.layout(MainActivity.this, true);
                tile.setGravity(Gravity.CENTER);
                tile.setPadding(dp(3), dp(6), dp(3), dp(5));

                FrameLayout iconBox = new FrameLayout(MainActivity.this);
                ImageView iv = new ImageView(MainActivity.this);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iconBox.addView(iv, new FrameLayout.LayoutParams(dp(58), dp(58), Gravity.CENTER));
                View dot = new View(MainActivity.this);
                FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(dp(8), dp(8), Gravity.TOP | Gravity.END);
                dotLp.topMargin = dp(2);
                dotLp.rightMargin = dp(2);
                iconBox.addView(dot, dotLp);

                tile.addView(iconBox, dp(64), dp(62));
                TextView label = ToastUi.text(MainActivity.this, "", 12, INK, false);
                label.setGravity(Gravity.CENTER);
                label.setAutoSizeTextTypeUniformWithConfiguration(10, 12, 1, TypedValue.COMPLEX_UNIT_SP);
                tile.addView(label, gapTop(MainActivity.this, dp(19), 3));
                holder = new TileHolder(iv, label, dot);
                tile.setTag(holder);
            } else {
                holder = (TileHolder) tile.getTag();
            }
            Icon icon = getItem(position);
            boolean isOrig = original(icon);
            String key = icon.key(isOrig);
            holder.label.setText(SHORT_LABELS.getOrDefault(icon.name, icon.name));
            tile.setContentDescription(icon.name + "，" + (isOrig ? ORIGINAL : "吐司原创"));
            bindImage(holder.image, key);
            applyEffectiveTone(holder.image, key);
            boolean tuned = currentTone().hasOverride(key);
            boolean redraw = !isOrig && redrawStore.hasIcon(icon.id);
            if (redraw || tuned) {
                holder.dot.setVisibility(View.VISIBLE);
                holder.dot.setBackground(round(MainActivity.this, redraw ? ToastUi.DANGER : ACCENT, 4));
            } else {
                holder.dot.setVisibility(View.GONE);
            }
            return tile;
        }
    }

    void loadPackPreview(ImageView image, IconSources.PackIcons pack, String name) {
        iconLoader.bindPackPreview(image, pack, name, Math.max(96, dp(56)));
    }

    void bindImage(ImageView image, String key) {
        iconLoader.bindThumbnail(image, key, thumbPx);
    }

    /** Only the specific icon granted through the system picker can be read (with tone applied). */
    public static final class IconProvider extends ContentProvider {
        @Override public boolean onCreate() { return true; }
        @Override public String getType(Uri uri) { return "image/png"; }
        private String validKey(Uri uri) throws FileNotFoundException {
            String path = uri.getPath();
            if (path == null || !path.matches("/[ts]/[a-zA-Z0-9_]+")) throw new FileNotFoundException();
            return path.substring(1);
        }
        @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
            if (!"r".equals(mode)) throw new FileNotFoundException();
            String key = validKey(uri);
            InputStream preOpened;
            try { preOpened = IconLoader.openIconStatic(getContext(), key); }
            catch (IOException ex) { throw new FileNotFoundException(); }
            IconTone active = IconTone.Profile.load(getContext()).resolve(key);
            return openPipeHelper(uri, getType(uri), null, preOpened, (fd, u, m, o, stream) -> {
                try (OutputStream dest = new ParcelFileDescriptor.AutoCloseOutputStream(fd);
                     InputStream src = stream) {
                    Bitmap bitmap = BitmapFactory.decodeStream(src);
                    if (bitmap == null) return;
                    Bitmap out = bitmap;
                    Bitmap transformed = null;
                    try {
                        if (active != null) {
                            transformed = IconTone.applyBitmap(bitmap, active);
                            out = transformed;
                        }
                        out.compress(Bitmap.CompressFormat.PNG, 100, dest);
                    } finally {
                        if (transformed != null) transformed.recycle();
                        bitmap.recycle();
                    }
                } catch (IOException ignored) {}
            });
        }
        @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
            try {
                String key = validKey(uri);
                try (InputStream ignored = IconLoader.openIconStatic(getContext(), key)) {}
                String[] names = projection == null ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE} : projection;
                MatrixCursor cursor = new MatrixCursor(names);
                MatrixCursor.RowBuilder row = cursor.newRow();
                for (String name : names) row.add(OpenableColumns.DISPLAY_NAME.equals(name) ? uri.getLastPathSegment() + ".png" : null);
                return cursor;
            } catch (IOException ex) {
                return null;
            }
        }
        @Override public Uri insert(Uri u, ContentValues values) { throw new UnsupportedOperationException(); }
        @Override public int update(Uri u, ContentValues values, String s, String[] args) { throw new UnsupportedOperationException(); }
        @Override public int delete(Uri u, String s, String[] args) { throw new UnsupportedOperationException(); }
    }

    private void hideKeyboard() {
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        if (imm != null && query.getWindowToken() != null) {
            imm.hideSoftInputFromWindow(query.getWindowToken(), 0);
        }
        query.clearFocus();
    }

    int dp(int value) { return ToastUi.dp(this, value); }
    void message(String message) { Toast.makeText(this, message, Toast.LENGTH_LONG).show(); }
    LinearLayout layout(boolean vertical) { return ToastUi.layout(this, vertical); }
    TextView text(String value, int sp, int color, boolean bold) { return ToastUi.text(this, value, sp, color, bold); }
    EditText search(String hint) {
        EditText edit = new EditText(this);
        edit.setHint(hint);
        edit.setSingleLine(true);
        edit.setTextSize(14);
        edit.setHintTextColor(MUTED);
        edit.setTextColor(INK);
        edit.setBackground(null);
        edit.setPadding(dp(8), 0, 0, 0);
        edit.setImeOptions(EditorInfo.IME_ACTION_DONE);
        return edit;
    }
    void watch(EditText edit, Runnable run) {
        edit.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(Editable e) { run.run(); }
        });
    }
}
