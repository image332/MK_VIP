package mk.vip.dialog;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.util.Base64;
import android.view.*;
import android.widget.*;
import com.google.firebase.*;
import com.google.firebase.database.*;
import java.io.InputStream;
import java.net.URL;

public final class ExpiryDialog {
    // Change only this: your Realtime Database URL
    private static final String DB_URL = "https://mk-admin-me-default-rtdb.firebaseio.com";
    // Placeholders required by the SDK to start; leave as they are
    private static final String API_KEY = "unused";
    private static final String APP_ID = "1:000000000000:android:0000000000000000";

    private static DatabaseReference ref;
    private final Activity a;
    private final Handler h = new Handler(Looper.getMainLooper());
    private Dialog dialog;
    private DataSnapshot data;
    private final Runnable render = this::render;

    public static void attach(Activity a) { new ExpiryDialog(a).start(); }

    private ExpiryDialog(Activity a) { this.a = a; }

    private void start() {
        if (ref == null) {
            if (FirebaseApp.getApps(a).isEmpty()) FirebaseApp.initializeApp(a.getApplicationContext(),
                new FirebaseOptions.Builder().setApiKey(API_KEY).setApplicationId(APP_ID).setDatabaseUrl(DB_URL).build());
            FirebaseDatabase db = FirebaseDatabase.getInstance();
            db.setPersistenceEnabled(true); // remembers the last state offline
            ref = db.getReference("expiry/config");
            ref.keepSynced(true);
        }
        final ValueEventListener listener = ref.addValueEventListener(new ValueEventListener() {
            public void onDataChange(DataSnapshot s) { data = s; render(); }
            public void onCancelled(DatabaseError e) { android.util.Log.e("Expiry", e.getMessage()); }
        });
        a.getApplication().registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            public void onActivityDestroyed(Activity x) {
                if (x != a) return;
                ref.removeEventListener(listener);
                close();
                a.getApplication().unregisterActivityLifecycleCallbacks(this);
            }
            public void onActivityCreated(Activity x, Bundle b) {}
            public void onActivityStarted(Activity x) {}
            public void onActivityResumed(Activity x) {}
            public void onActivityPaused(Activity x) {}
            public void onActivityStopped(Activity x) {}
            public void onActivitySaveInstanceState(Activity x, Bundle b) {}
        });
    }

    private void close() {
        h.removeCallbacks(render);
        if (dialog != null) { dialog.dismiss(); dialog = null; }
    }

    private String str(String k, String d) { String v = data.child(k).getValue(String.class); return v == null ? d : v; }
    private boolean flag(String k) { return Boolean.TRUE.equals(data.child(k).getValue(Boolean.class)); }
    private int color(String k, String d) { try { return Color.parseColor(str(k, d)); } catch (Exception e) { return Color.parseColor(d); } }
    private int dp(int v) { return (int) (v * a.getResources().getDisplayMetrics().density); }

    private void render() {
        close();
        if (a.isFinishing() || data == null || !flag("enabled")) return;
        Long at = data.child("expiryAt").getValue(Long.class);
        long wait = at == null ? 0 : at - System.currentTimeMillis();
        if (wait > 0) { h.postDelayed(render, wait); return; }

        int c1 = color("color1", "#ff2bd6"), c2 = color("color2", "#22e4ff");
        int text = color("textColor", "#ffffff");
        NeonCard card = new NeonCard(a, c1, c2, color("bgColor", "#140b2e"));
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(36), dp(38), dp(36), dp(32));

        ImageView img = null;
        String src = str("image", "");
        if (flag("showImage") && !src.isEmpty()) { img = new ImageView(a); img.setAdjustViewBounds(true); load(img, src); }
        String pos = str("imagePos", "top");
        place(card, img, pos, "top");
        card.addView(label(str("title", "App expired"), 23, text, true));
        place(card, img, pos, "middle");
        card.addView(label(str("message", "Please get the latest version."), 15, text, false));

        TextView main = button(str("buttonText", "Update now"), Color.BLACK,
            new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{c1, c2}));
        main.setOnClickListener(v -> {
            try { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(str("buttonUrl", "")))); }
            catch (Exception e) { Toast.makeText(a, "Invalid link", Toast.LENGTH_SHORT).show(); }
        });
        card.addView(main, gap());
        if (flag("showExit")) {
            GradientDrawable line = new GradientDrawable(); line.setStroke(dp(1), c2);
            TextView exit = button(str("exitText", "Exit"), text, line);
            exit.setOnClickListener(v -> a.finishAffinity());
            card.addView(exit, gap());
        }
        place(card, img, pos, "bottom");

        ScrollView scroll = new ScrollView(a);
        scroll.addView(card);
        dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(scroll);
        dialog.setCancelable(flag("cancelable"));
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        dialog.getWindow().setDimAmount(0.85f);
        dialog.show();
        dialog.getWindow().setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * 0.94f), -2);
    }

    private void place(LinearLayout card, ImageView img, String pos, String here) {
        if (img == null || !pos.equals(here)) return;
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(110), dp(110));
        p.gravity = Gravity.CENTER; p.setMargins(0, dp(8), 0, dp(12));
        card.addView(img, p);
    }
    private TextView label(String s, int size, int c, boolean bold) {
        TextView t = new TextView(a); t.setText(s); t.setTextSize(size); t.setTextColor(c);
        t.setGravity(Gravity.CENTER); t.setPadding(0, dp(6), 0, dp(6));
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    private TextView button(String s, int c, GradientDrawable bg) {
        TextView t = label(s, 16, c, true); bg.setCornerRadius(dp(30));
        t.setBackground(bg); t.setPadding(dp(12), dp(13), dp(12), dp(13));
        return t;
    }
    private LinearLayout.LayoutParams gap() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(12); return p;
    }
    private void load(ImageView v, String src) {
        new Thread(() -> {
            try {
                Bitmap b;
                if (src.startsWith("data:")) {
                    byte[] d = Base64.decode(src.substring(src.indexOf(',') + 1), Base64.DEFAULT);
                    b = BitmapFactory.decodeByteArray(d, 0, d.length);
                } else try (InputStream in = new URL(src).openStream()) { b = BitmapFactory.decodeStream(in); }
                final Bitmap out = b;
                h.post(() -> v.setImageBitmap(out));
            } catch (Exception e) { android.util.Log.e("Expiry", "image", e); }
        }).start();
    }

    /** Neon glowing border with floating bubbles */
    static final class NeonCard extends LinearLayout {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int c1, c2, bg;
        NeonCard(Context c, int c1, int c2, int bg) {
            super(c); this.c1 = c1; this.c2 = c2; this.bg = bg;
            setWillNotDraw(false); setLayerType(LAYER_TYPE_SOFTWARE, null);
        }
        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, w = getWidth(), ht = getHeight();
            RectF r = new RectF(14 * d, 14 * d, w - 14 * d, ht - 14 * d);
            p.setStyle(Paint.Style.FILL); p.setColor(bg);
            p.setShadowLayer(13 * d, 0, 0, c1); c.drawRoundRect(r, 30 * d, 30 * d, p); p.clearShadowLayer();
            c.save();
            Path clip = new Path(); clip.addRoundRect(r, 30 * d, 30 * d, Path.Direction.CW); c.clipPath(clip);
            float t = (SystemClock.uptimeMillis() % 9000) / 9000f;
            for (int i = 0; i < 9; i++) {
                p.setColor(i % 2 == 0 ? c1 : c2); p.setAlpha(45);
                c.drawCircle(w * ((i * 37 % 100) / 100f), ht * (1 - (t + i / 9f) % 1f), (6 + i * 7 % 22) * d, p);
            }
            c.restore();
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * d); p.setColor(Color.WHITE);
            p.setShader(new LinearGradient(0, 0, w, ht, c1, c2, Shader.TileMode.CLAMP));
            c.drawRoundRect(r, 30 * d, 30 * d, p); p.setShader(null);
            postInvalidateDelayed(40);
        }
    }
}
