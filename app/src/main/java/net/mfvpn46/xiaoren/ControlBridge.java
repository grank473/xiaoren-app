package net.mfvpn46.xiaoren;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.util.List;

import rikka.shizuku.Shizuku;

public class ControlBridge {
    private final Activity act;
    private final WebView web;

    public ControlBridge(Activity act, WebView web) {
        this.act = act;
        this.web = web;
    }

    private void callback(String id, String result) {
        String esc = result.replace("\\", "\\\\").replace("'", "\\'")
                .replace("\n", "\\n").replace("\r", "");
        act.runOnUiThread(() -> web.evaluateJavascript(
                "window.__ctrlCb && window.__ctrlCb('" + id + "','" + esc + "')", null));
    }

    @JavascriptInterface
    public void exec(String id, String action, String arg1, String arg2) {
        new Thread(() -> {
            String out;
            try {
                out = doExec(action, arg1 == null ? "" : arg1, arg2 == null ? "" : arg2);
            } catch (Exception e) {
                out = "失败: " + e.getMessage();
            }
            callback(id, out);
        }).start();
    }

    private String doExec(String action, String a1, String a2) throws Exception {
        PhoneAccessibilityService svc = PhoneAccessibilityService.instance;
        switch (action) {
            case "status": {
                boolean acc = svc != null;
                boolean shizuku = false;
                try {
                    shizuku = Shizuku.pingBinder()
                            && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
                } catch (Exception ignored) {}
                return "无障碍:" + (acc ? "已开" : "未开") + " Shizuku:" + (shizuku ? "已授权" : "未授权");
            }
            case "open_accessibility":
                act.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                return "已打开无障碍设置，找到「小任」开启";
            case "request_shizuku":
                if (!Shizuku.pingBinder()) return "Shizuku 没在运行，先打开 Shizuku App 启动它";
                if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED)
                    Shizuku.requestPermission(1001);
                return "已请求 Shizuku 授权，看弹窗点允许";
            case "shell":
                return shell(a1);
            case "open_app":
                return openApp(a1);
            case "screen_text":
                if (svc == null) return "无障碍未开启，先让用户开无障碍";
                return svc.screenText();
            case "click_text":
                if (svc == null) return "无障碍未开启";
                return svc.clickText(a1) ? "已点击「" + a1 + "」" : "没找到「" + a1 + "」";
            case "click":
            case "long_click":
            case "swipe": {
                if (svc == null) return "无障碍未开启";
                String[] p = a1.split(",");
                if (action.equals("click"))
                    return svc.click(f(p, 0), f(p, 1)) ? "已点击 " + a1 : "点击失败";
                if (action.equals("long_click"))
                    return svc.longClick(f(p, 0), f(p, 1)) ? "已长按 " + a1 : "长按失败";
                long dur = p.length > 4 ? (long) f(p, 4) : 300;
                return svc.swipe(f(p, 0), f(p, 1), f(p, 2), f(p, 3), dur)
                        ? "已滑动 " + a1 : "滑动失败";
            }
            case "back": case "home": case "recents": case "notifications":
                if (svc == null) return "无障碍未开启";
                return svc.global(action) ? "已执行 " + action : "执行失败";
            default:
                return "未知动作 " + action;
        }
    }

    private float f(String[] p, int i) {
        return i < p.length ? Float.parseFloat(p[i].trim()) : 0;
    }

    private String openApp(String name) {
        PackageManager pm = act.getPackageManager();
        Intent launch = pm.getLaunchIntentForPackage(name);
        if (launch == null) {
            List<ApplicationInfo> apps = pm.getInstalledApplications(0);
            for (ApplicationInfo ai : apps) {
                String label = pm.getApplicationLabel(ai).toString();
                if (label.equals(name) || label.contains(name)) {
                    launch = pm.getLaunchIntentForPackage(ai.packageName);
                    if (launch != null) break;
                }
            }
        }
        if (launch == null) return "没找到应用「" + name + "」";
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        act.startActivity(launch);
        return "已打开「" + name + "」";
    }

    private String shell(String cmd) throws Exception {
        if (!Shizuku.pingBinder()) return "Shizuku 没在运行，先打开 Shizuku App 启动它";
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(1001);
            return "还没授权 Shizuku，已弹请求，允许后再试";
        }
        Method m = Shizuku.class.getDeclaredMethod("newProcess",
                String[].class, String[].class, String.class);
        m.setAccessible(true);
        Process proc = (Process) m.invoke(null,
                new String[]{"sh", "-c", cmd}, null, null);
        StringBuilder sb = new StringBuilder();
        BufferedReader br = new BufferedReader(new InputStreamReader(proc.getInputStream()));
        BufferedReader er = new BufferedReader(new InputStreamReader(proc.getErrorStream()));
        String line;
        while ((line = br.readLine()) != null) sb.append(line).append("\n");
        while ((line = er.readLine()) != null) sb.append(line).append("\n");
        proc.waitFor();
        String out = sb.toString().trim();
        return out.isEmpty() ? "(无输出，退出码 " + proc.exitValue() + ")"
                : out.length() > 6000 ? out.substring(0, 6000) : out;
    }
}
