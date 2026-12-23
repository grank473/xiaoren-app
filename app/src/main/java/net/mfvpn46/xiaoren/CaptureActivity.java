package net.mfvpn46.xiaoren;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.DisplayMetrics;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

public class CaptureActivity extends Activity {
    private static final int REQ = 99;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        MediaProjectionManager mpm =
                (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        startActivityForResult(mpm.createScreenCaptureIntent(), REQ);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req != REQ || res != RESULT_OK || data == null) {
            Toast.makeText(this, "没拿到录屏授权", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        MediaProjectionManager mpm =
                (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        MediaProjection proj = mpm.getMediaProjection(res, data);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int w = dm.widthPixels, h = dm.heightPixels;
        ImageReader reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2);
        VirtualDisplay vd = proj.createVirtualDisplay("whale", w, h, dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, null);
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try {
                Image img = reader.acquireLatestImage();
                if (img == null) { finish(); return; }
                Image.Plane plane = img.getPlanes()[0];
                ByteBuffer buf = plane.getBuffer();
                int rowStride = plane.getRowStride();
                int pixelStride = plane.getPixelStride();
                Bitmap bmp = Bitmap.createBitmap(
                        w + (rowStride - pixelStride * w) / pixelStride, h, Bitmap.Config.ARGB_8888);
                bmp.copyPixelsFromBuffer(buf);
                bmp = Bitmap.createBitmap(bmp, 0, 0, w, h);
                img.close();
                int tw = 900;
                Bitmap small = Bitmap.createScaledBitmap(bmp, tw, h * tw / w, true);
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                small.compress(Bitmap.CompressFormat.JPEG, 80, bos);
                String b64 = Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
                MainActivity.pendingScreen = "data:image/jpeg;base64," + b64;
                Intent i = new Intent(this, MainActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(i);
            } catch (Exception e) {
                Toast.makeText(this, "截图失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
            } finally {
                vd.release();
                proj.stop();
                finish();
            }
        }, 600);
    }
}
