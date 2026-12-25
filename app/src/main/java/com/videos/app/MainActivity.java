package com.videos.app;
import android.content.ContentValues;
import android.content.SharedPreferences;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.LayerDrawable;
import android.media.MediaMetadataRetriever;
import android.view.Gravity;
import android.widget.EditText;
import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.PictureInPictureParams;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Rational;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
    static final int BLUE = Color.parseColor("#2196F3");
    static final int BG = Color.parseColor("#0F1115");
    static final int CARD = Color.parseColor("#1B1F27");
    Handler h = new Handler(Looper.getMainLooper());
    MediaPlayer mp;
    SurfaceView surface;
    SeekBar seek;
    TextView titleTv, timeTv, playBtn, speedBtn, badge, bgBtn;
    LinearLayout overlay;
    boolean controlsOn = true, bgPlay = false, seeking = false;
    float speed = 1f, oldSpeed = 1f;
    String curTitle = "";
        String curAlbum = null;
    boolean favMode = false;
    Uri curUri;
    long downTime; float downX;
    static class Vid { String name; String bucket; Uri uri; long dur; }
    ArrayList<Vid> vids = new ArrayList<>();

    int dp(int v){ return (int)(v * getResources().getDisplayMetrics().density); }
    GradientDrawable round(int c, int r){
        GradientDrawable g = new GradientDrawable();
        g.setColor(c); g.setCornerRadius(dp(r)); return g;
    }
    TextView tv(String s, int size, int color, boolean bold){
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(bold) t.setTypeface(null, 1);
        return t;
    }
    String fmt(long ms){
        long s = ms / 1000;
        return String.format(Locale.US, "%d:%02d", s/60, s%60);
    }
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(BG);
        String perm = Build.VERSION.SDK_INT >= 33 ?
            Manifest.permission.READ_MEDIA_VIDEO :
            Manifest.permission.READ_EXTERNAL_STORAGE;
        if(checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{perm}, 1);
        else showList();
    }
    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g){
        if(g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) showList();
        else Toast.makeText(this, "لازم تسمح بالوصول للفيديوهات", Toast.LENGTH_LONG).show();
    }
    void loadVids(){
        vids.clear();
        String[] cols = {MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.DURATION, MediaStore.Video.Media.BUCKET_DISPLAY_NAME};
        Cursor c = getContentResolver().query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cols, null, null,
            MediaStore.Video.Media.DATE_ADDED + " DESC");
        if(c == null) return;
        while(c.moveToNext()){
            Vid v = new Vid();
            v.uri = ContentUris.withAppendedId(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI, c.getLong(0));
            v.name = v.bucket = c.getString(1); c.getString(1); v.bucket = c.getString(3); v.dur = c.getLong(2);
            vids.add(v);
        }
        c.close();
    }
        void showList(){
        stopPlayer();
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        loadVids();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(16), dp(18), dp(16), dp(16));
        root.addView(tv("فيديوهاتي", 26, Color.WHITE, true));
        TextView sub = tv(vids.size() + " فيديو", 14, BLUE, false);
        sub.setPadding(0, dp(2), 0, dp(14));
        root.addView(sub);
                    LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(0, 0, 0, dp(14));
        TextView bAll = tv("الكل", 15, Color.WHITE, true);
        bAll.setBackground(round(curAlbum == null && !favMode ? BLUE : CARD, 20));
        bAll.setPadding(dp(18), dp(8), dp(18), dp(8));
        bAll.setOnClickListener(x -> { curAlbum = null; favMode = false; showList(); });
        TextView bAlb = tv("الألبومات", 15, Color.WHITE, true);
        bAlb.setBackground(round(curAlbum != null ? BLUE : CARD, 20));
        bAlb.setPadding(dp(18), dp(8), dp(18), dp(8));
        bAlb.setOnClickListener(x -> showAlbums());
        TextView bFav = tv("المفضلة ❤️", 15, Color.WHITE, true);
        bFav.setBackground(round(favMode ? BLUE : CARD, 20));
        bFav.setPadding(dp(18), dp(8), dp(18), dp(8));
        bFav.setOnClickListener(x -> { favMode = true; curAlbum = null; showList(); });
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-2, -2);
        tp.leftMargin = dp(8);
        tabs.addView(bAll);
        tabs.addView(bAlb, tp);
        LinearLayout.LayoutParams tp2 = new LinearLayout.LayoutParams(-2, -2);
        tp2.leftMargin = dp(8);
        tabs.addView(bFav, tp2);
        root.addView(tabs);
        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        for(Vid v : vids){
                        if(curAlbum != null && !curAlbum.equals(v.bucket)) continue;
            if(favMode && !isFav(v)) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(round(CARD, 16));
            row.setPadding(dp(10), dp(10), dp(10), dp(10));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
            rp.bottomMargin = dp(10); row.setLayoutParams(rp);
            ImageView img = new ImageView(this);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.setBackground(round(Color.DKGRAY, 12));
            img.setClipToOutline(true);
            try{
                if(Build.VERSION.SDK_INT >= 29){
                    Bitmap bm = getContentResolver().loadThumbnail(v.uri, new android.util.Size(320,200), null);
                    if(bm != null) img.setImageBitmap(bm);
                }
            }catch(Exception e){}
            row.addView(img, new LinearLayout.LayoutParams(dp(118), dp(72)));
                        LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setPadding(dp(12), 0, dp(4), 0);
            TextView n = tv(v.name, 15, Color.WHITE, true);
            n.setMaxLines(2);
            info.addView(n);
            TextView d = tv(fmt(v.dur), 13, BLUE, false);
            d.setPadding(0, dp(6), 0, 0);
            info.addView(d);
            row.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
            TextView dots = tv("⋮", 24, Color.LTGRAY, true);
            dots.setPadding(dp(8), dp(8), dp(4), dp(8));
            dots.setOnClickListener(x -> menu(v));
            row.addView(dots);
            row.setOnClickListener(x -> openPlayer(v));
            list.addView(row);
        }
        if(vids.isEmpty())
            list.addView(tv("مفيش فيديوهات على الجهاز", 16, Color.GRAY, false));
        setContentView(root);
    }
    void menu(Vid v){
        new AlertDialog.Builder(this).setTitle(v.name)
    .setItems(new String[]{"تشغيل","مشاركة","المفضلة","إعادة تسمية","التفاصيل","حذف"},(d,w)->{
            if(w == 0) openPlayer(v);
            else  if(w == 1) {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("video/*");
                i.putExtra(Intent.EXTRA_STREAM, v.uri);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(i, "مشاركة"));
            }
                        else if(w == 2) toggleFav(v);
            else if(w == 3) renameVid(v);
            else if(w == 4) detailsVid(v);
            else if(w == 5) deleteVid(v);
        }).show();
    }
    TextView iconBtn(String s, int size){
        TextView t = tv(s, size, Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(Color.argb(110,0,0,0), 50));
        return t;
    }
        void openPlayer(Vid v){
        curTitle = v.name; curUri = v.uri; speed = 1f;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        surface = new SurfaceView(this);
        root.addView(surface, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        badge = tv("2x", 20, Color.WHITE, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(round(BLUE, 50));
        badge.setPadding(dp(18), dp(8), dp(18), dp(8));
        badge.setVisibility(View.GONE);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        bp.topMargin = dp(56);
        root.addView(badge, bp);
        overlay = new LinearLayout(this);
        overlay.setOrientation(LinearLayout.VERTICAL);
        overlay.setBackgroundColor(Color.argb(70,0,0,0));
        overlay.setPadding(dp(14), dp(10), dp(14), dp(12));
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = iconBtn("‹", 30);
        back.setOnClickListener(x -> showList());
        top.addView(back, new LinearLayout.LayoutParams(dp(46), dp(46)));
        titleTv = tv(curTitle, 16, Color.WHITE, true);
        titleTv.setMaxLines(1);
        titleTv.setPadding(dp(12), 0, dp(8), 0);
        top.addView(titleTv, new LinearLayout.LayoutParams(0, -2, 1));
        bgBtn = iconBtn("🎧", 18);
        bgBtn.setOnClickListener(x -> {
            bgPlay = !bgPlay;
            bgBtn.setBackground(round(bgPlay ? BLUE : Color.argb(110,0,0,0), 50));
            Toast.makeText(this, bgPlay ? "خلفية: شغال" : "خلفية: مقفول", Toast.LENGTH_SHORT).show();
        });
        top.addView(bgBtn, new LinearLayout.LayoutParams(dp(46), dp(46)));
        TextView pip = iconBtn("⧉", 20);
        pip.setOnClickListener(x -> enterPip());
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(46), dp(46));
        pp.leftMargin = dp(8);
        top.addView(pip, pp);
            TextView rot=iconBtn("🔄",18);boolean[] land={true};rot.setOnClickListener(x->{land[0]=!land[0];setRequestedOrientation(land[0]?ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE:ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);});LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(dp(44),dp(44));rp.leftMargin=dp(8);top.addView(rot,rp);
        overlay.addView(top);
                    overlay.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout center = new LinearLayout(this);
        center.setGravity(Gravity.CENTER);
        TextView rew = iconBtn("↺10", 16);
        rew.setOnClickListener(x -> seekBy(-10000));
        center.addView(rew, new LinearLayout.LayoutParams(dp(62), dp(62)));
        playBtn = iconBtn("❚❚", 26);
        playBtn.setBackground(round(BLUE, 50));
        playBtn.setOnClickListener(x -> togglePlay());
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(78), dp(78));
        plp.leftMargin = dp(26); plp.rightMargin = dp(26);
        center.addView(playBtn, plp);
        TextView fwd = iconBtn("10↻", 16);
        fwd.setOnClickListener(x -> seekBy(10000));
        center.addView(fwd, new LinearLayout.LayoutParams(dp(62), dp(62)));
        overlay.addView(center);
        overlay.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        timeTv = tv("0:00 / 0:00", 13, Color.WHITE, true);
        bottom.addView(timeTv);
        seek = new SeekBar(this);
        seek.setMax(1000);
        seek.setProgressTintList(android.content.res.ColorStateList.valueOf(BLUE));
        seek.setThumbTintList(android.content.res.ColorStateList.valueOf(BLUE));
                    seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s, int p, boolean user){
                if(user && mp != null) timeTv.setText(fmt((long)p * mp.getDuration() / 1000) + " / " + fmt(mp.getDuration()));
            }
            public void onStartTrackingTouch(SeekBar s){ seeking = true; h.removeCallbacks(hideRun); }
            public void onStopTrackingTouch(SeekBar s){
                seeking = false;
                if(mp != null) mp.seekTo((int)((long)s.getProgress() * mp.getDuration() / 1000));
                scheduleHide();
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, -2, 1);
        slp.leftMargin = dp(10); slp.rightMargin = dp(10);
        bottom.addView(seek, slp);
        speedBtn = tv("1x", 15, Color.WHITE, true);
        speedBtn.setGravity(Gravity.CENTER);
        speedBtn.setBackground(round(Color.argb(110,0,0,0), 50));
        speedBtn.setOnClickListener(x -> speedDialog());
        bottom.addView(speedBtn, new LinearLayout.LayoutParams(dp(52), dp(42)));
        overlay.addView(bottom);
        root.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        hideSystem();
        root.setOnTouchListener((view, e) -> touch(e));
        startMp();
        showControls();
        h.post(updateRun);
    }
        boolean fastHeld = false;
    long lastTap = 0; float lastTapX = 0;
    Runnable fastRun = () -> {
        float w = getResources().getDisplayMetrics().widthPixels;
        if(downX < w * 0.4f || downX > w * 0.6f){
            fastHeld = true; oldSpeed = speed;
            setSpeed(2f);
            badge.setText(downX < w/2 ? "2x <<" : ">> 2x");
            badge.setVisibility(View.VISIBLE);
        }
    };
    boolean touch(MotionEvent e){
        float w = getResources().getDisplayMetrics().widthPixels;
        if(e.getAction() == MotionEvent.ACTION_DOWN){
            downTime = System.currentTimeMillis(); downX = e.getX();
            fastHeld = false;
            h.postDelayed(fastRun, 400);
            return true;
        }
        if(e.getAction() == MotionEvent.ACTION_UP){
            h.removeCallbacks(fastRun);
            long now = System.currentTimeMillis();
            if(fastHeld){
                fastHeld = false; setSpeed(oldSpeed);
                badge.setVisibility(View.GONE);
                return true;
            }
                        if(now - downTime < 250){
                if(now - lastTap < 350 && Math.abs(e.getX() - lastTapX) < dp(80)){
                    if(e.getX() < w * 0.4f) seekBy(-10000);
                    else if(e.getX() > w * 0.6f) seekBy(10000);
                    else togglePlay();
                    lastTap = 0;
                } else {
                    lastTap = now; lastTapX = e.getX();
                    if(controlsOn) hideControls(); else showControls();
                }
            }
            return true;
        }
        if(e.getAction() == MotionEvent.ACTION_CANCEL){
            h.removeCallbacks(fastRun);
            if(fastHeld){ fastHeld = false; setSpeed(oldSpeed); badge.setVisibility(View.GONE); }
        }
        return true;
    }
    Runnable hideRun = () -> hideControls();
    void scheduleHide(){
        h.removeCallbacks(hideRun);
        if(mp != null && mp.isPlaying()) h.postDelayed(hideRun, 3000);
    }
    void showControls(){
        controlsOn = true;
        if(overlay != null) overlay.setVisibility(View.VISIBLE);
        scheduleHide();
    }
    void hideControls(){
        controlsOn = false;
        if(overlay != null) overlay.setVisibility(View.GONE);
    }
        void startMp(){
        stopPlayer();
        mp = new MediaPlayer();
        try{ mp.setDataSource(this, curUri); }catch(Exception e){}
        surface.getHolder().addCallback(new SurfaceHolder.Callback(){
            public void surfaceCreated(SurfaceHolder sh){
                if(mp != null) mp.setSurface(sh.getSurface());
            }
            public void surfaceChanged(SurfaceHolder sh, int f, int w, int ht){
                if(mp != null) mp.setSurface(sh.getSurface());
                fitVideo();
            }
            public void surfaceDestroyed(SurfaceHolder sh){}
        });
        mp.setOnPreparedListener(m -> {
            fitVideo(); m.start(); setSpeed(speed);
            playBtn.setText("❚❚"); scheduleHide();
        });
        mp.setOnVideoSizeChangedListener((m, w, ht) -> fitVideo());
        mp.setOnCompletionListener(m -> {
            playBtn.setText("▶"); showControls();
        });
        mp.prepareAsync();
    }
    void fitVideo(){
        if(mp == null || surface == null) return;
        int vw = mp.getVideoWidth(), vh = mp.getVideoHeight();
        if(vw == 0 || vh == 0) return;
        int sw = getResources().getDisplayMetrics().widthPixels;
        int sh = getResources().getDisplayMetrics().heightPixels;
        float scale = Math.min((float)sw / vw, (float)sh / vh);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            (int)(vw * scale), (int)(vh * scale), Gravity.CENTER);
        surface.setLayoutParams(lp);
    }
        void togglePlay(){
        if(mp == null) return;
        if(mp.isPlaying()){ mp.pause(); playBtn.setText("▶"); showControls(); }
        else { mp.start(); playBtn.setText("❚❚"); scheduleHide(); }
    }
    void seekBy(int ms){
        if(mp == null) return;
        int t = Math.max(0, Math.min(mp.getDuration(), mp.getCurrentPosition() + ms));
        mp.seekTo(t); showControls();
    }
    void setSpeed(float s){
        speed = s;
        if(speedBtn != null) speedBtn.setText(s == (int)s ? (int)s + "x" : s + "x");
        if(mp != null && Build.VERSION.SDK_INT >= 23){
            try{ mp.setPlaybackParams(mp.getPlaybackParams().setSpeed(s)); }catch(Exception e){}
        }
    }
    void speedDialog(){
        String[] names = {"0.5x", "0.75x", "1x", "1.25x", "1.5x", "2x"};
        float[] vals = {0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f};
        new AlertDialog.Builder(this).setTitle("السرعة")
        .setItems(names, (d, w) -> setSpeed(vals[w])).show();
    }
    Runnable updateRun = new Runnable(){
        public void run(){
            if(mp != null && seek != null && !seeking){
                try{
                    int dur = mp.getDuration(), pos = mp.getCurrentPosition();
                    if(dur > 0) seek.setProgress((int)((long)pos * 1000 / dur));
                    timeTv.setText(fmt(pos) + " / " + fmt(dur));
                }catch(Exception e){}
            }
            h.postDelayed(this, 500);
        }
    };
        void enterPip(){
        if(Build.VERSION.SDK_INT >= 26){
            try{
                PictureInPictureParams p = new PictureInPictureParams.Builder()
                    .setAspectRatio(new Rational(16, 9)).build();
                enterPictureInPictureMode(p);
            }catch(Exception e){}
        }
    }
    @Override public void onPictureInPictureModeChanged(boolean inPip){
        super.onPictureInPictureModeChanged(inPip);
        if(overlay != null) overlay.setVisibility(inPip ? View.GONE : View.VISIBLE);
        if(!inPip) showControls();
    }
    void hideSystem(){
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN |
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }
    void stopPlayer(){
        h.removeCallbacks(updateRun);
        h.removeCallbacks(hideRun);
        if(mp != null){
            try{ mp.stop(); }catch(Exception e){}
            mp.release(); mp = null;
        }
    }
    @Override protected void onPause(){
        super.onPause();
        if(mp != null && mp.isPlaying() && !bgPlay && !isInPictureInPictureMode()){
            mp.pause();
            if(playBtn != null) playBtn.setText("▶");
        }
    }
    @Override public void onBackPressed(){
        if(mp != null) showList();
        else super.onBackPressed();
    }
    @Override protected void onDestroy(){
        stopPlayer();
        super.onDestroy();
    }
    boolean isFav(Vid v){
        return getSharedPreferences("favs", 0).getBoolean(v.uri.toString(), false);
    }
    void toggleFav(Vid v){
        boolean f = !isFav(v);
        getSharedPreferences("favs", 0).edit().putBoolean(v.uri.toString(), f).apply();
        Toast.makeText(this, f ? "اتضاف للمفضلة ❤️" : "اتشال من المفضلة", Toast.LENGTH_SHORT).show();
        showList();
    }
    void showAlbums(){
        java.util.LinkedHashMap<String,Integer> map = new java.util.LinkedHashMap<>();
        for(Vid v : vids){
            String b = v.bucket == null ? "أخرى" : v.bucket;
            map.put(b, map.containsKey(b) ? map.get(b) + 1 : 1);
        }
        String[] names = map.keySet().toArray(new String[0]);
        String[] labels = new String[names.length];
        for(int i = 0; i < names.length; i++) labels[i] = names[i] + "  (" + map.get(names[i]) + ")";
        new AlertDialog.Builder(this).setTitle("الألبومات")
            .setItems(labels, (d, w) -> { curAlbum = names[w]; favMode = false; showList(); })
            .show();
    }
    void renameVid(Vid v){
        EditText et = new EditText(this);
        String nm = v.name;
        int dot = nm.lastIndexOf('.');
        et.setText(dot > 0 ? nm.substring(0, dot) : nm);
        new AlertDialog.Builder(this).setTitle("إعادة تسمية").setView(et)
            .setPositiveButton("حفظ", (d, w) -> {
                try{
                    String ext = dot > 0 ? nm.substring(dot) : "";
                    android.content.ContentValues cv = new android.content.ContentValues();
                    cv.put(MediaStore.Video.Media.DISPLAY_NAME, et.getText().toString().trim() + ext);
                    getContentResolver().update(v.uri, cv, null, null);
                    Toast.makeText(this, "اتغير الاسم ✅", Toast.LENGTH_SHORT).show();
                }catch(Exception e){
                    Toast.makeText(this, "معرفتش أغير الاسم", Toast.LENGTH_SHORT).show();
                }
                loadVids(); showList();
            })
            .setNegativeButton("إلغاء", null).show();
    }
    void detailsVid(Vid v){
        long size = 0;
        try{
            android.database.Cursor c = getContentResolver().query(v.uri,
                new String[]{MediaStore.Video.Media.SIZE}, null, null, null);
            if(c != null && c.moveToFirst()) size = c.getLong(0);
            if(c != null) c.close();
        }catch(Exception e){}
        String mb = String.format("%.1f", size / 1048576.0);
        new AlertDialog.Builder(this).setTitle("التفاصيل")
            .setMessage("الاسم: " + v.name + "\nالألبوم: " + v.bucket +
                "\nالمدة: " + fmt(v.dur) + "\nالحجم: " + mb + " ميجا")
            .setPositiveButton("تمام", null).show();
    }
    void deleteVid(Vid v){
        new AlertDialog.Builder(this).setTitle("حذف الفيديو؟")
            .setMessage(v.name)
            .setPositiveButton("حذف", (d, w) -> {
                try{
                    if(android.os.Build.VERSION.SDK_INT >= 30){
                        android.app.PendingIntent pi = MediaStore.createDeleteRequest(
                            getContentResolver(), java.util.Collections.singletonList(v.uri));
                        startIntentSenderForResult(pi.getIntentSender(), 77, null, 0, 0, 0);
                    }else{
                        getContentResolver().delete(v.uri, null, null);
                        loadVids(); showList();
                    }
                }catch(Exception e){
                    Toast.makeText(this, "معرفتش أحذف", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("إلغاء", null).show();
    }
    @Override protected void onActivityResult(int req, int res, Intent data){
        super.onActivityResult(req, res, data);
        if(req == 77){ loadVids(); showList(); }
    }}
