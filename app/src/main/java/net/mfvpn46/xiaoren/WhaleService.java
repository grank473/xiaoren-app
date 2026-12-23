package net.mfvpn46.xiaoren;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.VideoView;

import java.util.Random;

public class WhaleService extends Service {
    private static final String BASE =
            "https://cdn.jsdelivr.net/gh/grank473/xiaoren-fonts@main/whale-webp/";
    private static final String[] IDLE = {"a046"};
    private static final String[] CLICKS = {"a068", "a067", "a065", "a069", "a066"};
    private static final String[] MOVES = {"a080", "a015", "a013"};
    private static final String[][] CATS = {
        {"小动作", "a047 a086 a014 a018 a040 a012 a043 a081 a044 a006 a073 a049 a070 a060 a089 a007 a053 a062"},
        {"玩耍", "a011 a017 a091 a016 a072 a071 a045 a078 a005 a088 a020 a038 a010 a059 a051 a019 a048 a050 a039 a079 a054 a009 a090 a001 a087 a002 a076"},
        {"吃什么", "a029 a042 a021 a026 a027 a028 a022 a024 a031 a035 a033 a063"},
        {"时节", "a082 a004 a041 a058 a030 a025 a036 a032 a034 a055 a008 a074 a075 a085 a052 a057 a077 a084 a056 a028 a037"},
        {"文字", "a061 a064"},
    };
    private static final String[] ALL = buildAll();

    private static String[] buildAll() {
        StringBuilder sb = new StringBuilder();
        for (String[] c : CATS) sb.append(c[1]).append(' ');
        return sb.toString().trim().split(" ");
    }

    private WindowManager wm;
    private FrameLayout petView;
    private android.widget.ImageView video;
    private android.graphics.drawable.AnimatedImageDrawable currentAnim;
    private TextView bubble;
    private WindowManager.LayoutParams lp;
    private LinearLayout menuView;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private boolean locked = false;
    private int screenW, screenH;
    private Runnable behavior;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        startForeground(1, buildNotification());
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        screenW = dm.widthPixels; screenH = dm.heightPixels;
        showPet();
        scheduleBehavior();
    }

    private Notification buildNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(
                    "whale", "鲸鱼娘", NotificationManager.IMPORTANCE_LOW));
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, "whale") : new Notification.Builder(this);
        return b.setContentTitle("鲸鱼娘陪你中")
                .setContentText("长按她打开菜单")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private void showPet() {
        petView = new FrameLayout(this);
        // video is 640x360, character occupies center; crop by oversizing
        video = new android.widget.ImageView(this);
        video.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams vp = new FrameLayout.LayoutParams(dp(150), dp(120));
        petView.addView(video, vp);
        bubble = new TextView(this);
        bubble.setTextColor(Color.rgb(17, 34, 51));
        bubble.setTextSize(13);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(240, 255, 255, 255));
        bg.setCornerRadius(dp(14));
        bubble.setBackground(bg);
        bubble.setPadding(dp(10), dp(6), dp(10), dp(6));
        bubble.setVisibility(View.GONE);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT);
        bp.gravity = Gravity.TOP | Gravity.END;
        petView.addView(bubble, bp);

        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        lp = new WindowManager.LayoutParams(dp(150), dp(140), type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = screenW - dp(170); lp.y = screenH - dp(320);
        wm.addView(petView, lp);
        play("a066");
        say("主人好呀，我来陪你逛桌面啦～");
        petView.setOnTouchListener(new PetTouch());
    }

    private void play(String code) {
        new Thread(() -> {
            try {
                java.io.File cache = new java.io.File(getCacheDir(), code + ".webp");
                if (!cache.exists() || cache.length() == 0) {
                    java.net.URL url = new java.net.URL(BASE + code + ".webp");
                    try (java.io.InputStream in = url.openStream();
                         java.io.FileOutputStream out = new java.io.FileOutputStream(cache)) {
                        byte[] buf = new byte[16384]; int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    }
                }
                android.graphics.drawable.Drawable d = android.graphics.ImageDecoder.decodeDrawable(
                        android.graphics.ImageDecoder.createSource(cache));
                handler.post(() -> {
                    if (currentAnim != null) currentAnim.stop();
                    video.setImageDrawable(d);
                    if (d instanceof android.graphics.drawable.AnimatedImageDrawable) {
                        currentAnim = (android.graphics.drawable.AnimatedImageDrawable) d;
                        currentAnim.setRepeatCount(android.graphics.drawable.AnimatedImageDrawable.REPEAT_INFINITE);
                        currentAnim.start();
                    }
                });
            } catch (Exception ignored) {}
        }).start();
    }

    private void say(String t) {
        bubble.setText(t);
        bubble.setVisibility(View.VISIBLE);
        handler.removeCallbacksAndMessages("bubble");
        handler.postAtTime(() -> bubble.setVisibility(View.GONE),
                "bubble", android.os.SystemClock.uptimeMillis() + 3200);
    }

    private void scheduleBehavior() {
        behavior = () -> {
            if (!locked) {
                double roll = rnd.nextDouble();
                if (roll < 0.34) walk();
                else if (roll < 0.9) {
                    play(ALL[rnd.nextInt(ALL.length)]);
                    handler.postDelayed(() -> play(IDLE[0]), 4500);
                } else {
                    play(IDLE[0]);
                    if (rnd.nextBoolean()) say(new String[]{
                            "陪你摸鱼中 🐋", "今天有什么计划？", "尾巴摇摇，心情好好"}[rnd.nextInt(3)]);
                }
            }
            handler.postDelayed(behavior, 5200);
        };
        handler.postDelayed(behavior, 4000);
    }

    private void walk() {
        int tx = rnd.nextInt(Math.max(1, screenW - dp(160)));
        int ty = (int) (screenH * 0.3 + rnd.nextDouble() * screenH * 0.5);
        play(MOVES[rnd.nextInt(MOVES.length)]);
        video.setScaleX(tx < lp.x ? 1f : -1f);
        int sx = lp.x, sy = lp.y;
        long start = System.currentTimeMillis();
        long dur = Math.max(1600, (long) (Math.hypot(tx - sx, ty - sy) / 1.2));
        Runnable step = new Runnable() {
            @Override public void run() {
                float t = Math.min(1f, (System.currentTimeMillis() - start) / (float) dur);
                float e = t < .5 ? 2 * t * t : 1 - (float) Math.pow(-2 * t + 2, 2) / 2;
                lp.x = (int) (sx + (tx - sx) * e);
                lp.y = (int) (sy + (ty - sy) * e);
                try { wm.updateViewLayout(petView, lp); } catch (Exception ignored) {}
                if (t < 1) handler.postDelayed(this, 16);
                else { video.setScaleX(1f); play(IDLE[0]); }
            }
        };
        handler.post(step);
    }

    private class PetTouch implements View.OnTouchListener {
        float downX, downY; int startX, startY; long downAt; boolean moved, longFired;
        Runnable longPress;

        @Override public boolean onTouch(View v, MotionEvent e) {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getRawX(); downY = e.getRawY();
                    startX = lp.x; startY = lp.y;
                    downAt = System.currentTimeMillis();
                    moved = false; longFired = false;
                    longPress = () -> { if (!moved) { longFired = true; showMenu(); } };
                    handler.postDelayed(longPress, 520);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    int dx = (int) (e.getRawX() - downX);
                    int dy = (int) (e.getRawY() - downY);
                    if (Math.hypot(dx, dy) > dp(8)) {
                        if (!moved) { moved = true; play("a083"); }
                        handler.removeCallbacks(longPress);
                        lp.x = startX + dx; lp.y = startY + dy;
                        try { wm.updateViewLayout(petView, lp); } catch (Exception ignored) {}
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    handler.removeCallbacks(longPress);
                    if (moved) { play("a067"); say("嘿嘿，被你搬到这里啦"); }
                    else if (!longFired) {
                        play(CLICKS[rnd.nextInt(CLICKS.length)]);
                        say(new String[]{"摸头杀！好感度 +1 💙", "嘿嘿，痒痒的～",
                                "主人今天也要加油哦", "再摸一下嘛"}[rnd.nextInt(4)]);
                        handler.postDelayed(() -> play(IDLE[0]), 3500);
                    }
                    return true;
            }
            return false;
        }
    }

    private TextView menuItem(String text, boolean red, View.OnClickListener click) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(16);
        t.setTextColor(red ? Color.rgb(220, 60, 60) : Color.rgb(30, 30, 30));
        t.setPadding(dp(18), dp(13), dp(18), dp(13));
        t.setOnClickListener(click);
        return t;
    }

    private void showMenu() {
        closeMenu();
        menuView = new LinearLayout(this);
        menuView.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(18));
        menuView.setBackground(bg);
        menuView.addView(menuItem("对话", false, v -> {
            closeMenu();
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        }));
        menuView.addView(menuItem("看屏幕", false, v -> {
            closeMenu();
            Intent i = new Intent(this, CaptureActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        }));
        menuView.addView(menuItem("动作 ›", false, v -> showCats()));
        menuView.addView(menuItem("投喂小鱼干", false, v -> {
            closeMenu(); play("a021"); say("啊呜啊呜…小鱼干真香！");
            handler.postDelayed(() -> play(IDLE[0]), 4500);
        }));
        menuView.addView(menuItem("回到中央", false, v -> {
            closeMenu();
            lp.x = screenW / 2 - dp(75); lp.y = screenH / 2 - dp(70);
            try { wm.updateViewLayout(petView, lp); } catch (Exception ignored) {}
        }));
        menuView.addView(menuItem(locked ? "解锁" : "锁定（触摸穿透）", false, v -> {
            closeMenu(); setLocked(!locked);
        }));
        menuView.addView(menuItem("关闭悬浮窗", true, v -> { closeMenu(); stopSelf(); }));
        addMenuView(dp(210));
    }

    private void showCats() {
        closeMenu();
        menuView = new LinearLayout(this);
        menuView.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(18));
        menuView.setBackground(bg);
        String[] names = {"待机", "转向", "拖拽", "点击回应", "移动",
                "小动作", "玩耍", "吃什么", "时节", "文字"};
        String[] codes = {"a046", "a003", "a083",
                "a068 a067 a065 a069 a066", "a080 a015 a013",
                CATS[0][1], CATS[1][1], CATS[2][1], CATS[3][1], CATS[4][1]};
        for (int i = 0; i < names.length; i++) {
            final String list = codes[i];
            menuView.addView(menuItem(names[i] + " ›", false, v -> showActions(list)));
        }
        addMenuView(dp(210));
    }

    private void showActions(String list) {
        closeMenu();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        for (String code : list.split(" ")) {
            col.addView(menuItem("动作 " + code.substring(1), false, v -> {
                closeMenu(); play(code);
                handler.postDelayed(() -> play(IDLE[0]), 5000);
            }));
        }
        ScrollView sv = new ScrollView(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(18));
        sv.setBackground(bg);
        sv.addView(col);
        menuView = new LinearLayout(this);
        menuView.addView(sv, new LinearLayout.LayoutParams(dp(190), dp(420)));
        addMenuView(dp(190));
    }

    private void addMenuView(int width) {
        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        WindowManager.LayoutParams mp = new WindowManager.LayoutParams(
                width, WindowManager.LayoutParams.WRAP_CONTENT, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        mp.gravity = Gravity.TOP | Gravity.START;
        mp.x = Math.min(lp.x + dp(120), screenW - width - dp(8));
        mp.y = Math.max(dp(40), Math.min(lp.y, screenH - dp(480)));
        wm.addView(menuView, mp);
    }

    private void closeMenu() {
        if (menuView != null) {
            try { wm.removeView(menuView); } catch (Exception ignored) {}
            menuView = null;
        }
    }

    private void setLocked(boolean lock) {
        locked = lock;
        if (lock) lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        else lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        try { wm.updateViewLayout(petView, lp); } catch (Exception ignored) {}
        say(lock ? "锁住啦，我只观赏不挡路" : "解锁啦");
    }

    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        closeMenu();
        if (petView != null) {
            try { wm.removeView(petView); } catch (Exception ignored) {}
        }
        super.onDestroy();
    }
}
