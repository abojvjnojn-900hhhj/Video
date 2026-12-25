package com.videos.app;
import android.Manifest;
import android.app.Activity;
import android.content.ContentUris;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Size;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.*;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;

public class MainActivity extends Activity {
    private ExoPlayer player;
    private TextView title, timeText;
    private SeekBar seekBar;
    private int screen = 0, index = 0;
    private boolean seeking = false, landscape = false;
    private float downY = 0;
    private long lastTap = 0;
    private String currentAlbum = "كل الفيديوهات";
    private final ArrayList<Uri> allVideos = new ArrayList<>();
    private final ArrayList<String> allNames = new ArrayList<>();
    private final ArrayList<String> allBuckets = new ArrayList<>();
    private final ArrayList<Uri> videos = new ArrayList<>();
    private final ArrayList<String> names = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable updater = new Runnable() {
        @Override public void run() {
            if (player != null && screen == 2 && !seeking) {
                long dur = player.getDuration(), pos = player.getCurrentPosition();
                if (dur > 0) {
                    seekBar.setProgress((int) (pos * 1000 / dur));
                    timeText.setText(format(pos) + " / " + format(dur));
                }
            }
            handler.postDelayed(this, 500);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        player = new ExoPlayer.Builder(this).build();
        player.setRepeatMode(Player.REPEAT_MODE_ONE);
        checkPermission();
    }

    private void loadThumb(ImageView iv, Uri uri) {
        iv.setImageBitmap(null);
        new Thread(() -> {
            try {
                Bitmap bmp;
                if (Build.VERSION.SDK_INT >= 29) {
                    bmp = getContentResolver().loadThumbnail(uri, new Size(360, 420), null);
                } else {
                    bmp = MediaStore.Video.Thumbnails.getThumbnail(getContentResolver(),
                        ContentUris.parseId(uri), MediaStore.Video.Thumbnails.MINI_KIND, null);
                }
                runOnUiThread(() -> iv.setImageBitmap(bmp));
            } catch (Exception ignored) {}
        }).start();
    }
        private void showAlbums() {
        screen = 0;
        landscape = false;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        if (player != null) player.pause();
        LinkedHashMap<String, Integer> counts = new LinkedHashMap<>();
        LinkedHashMap<String, Uri> covers = new LinkedHashMap<>();
        counts.put("كل الفيديوهات", allVideos.size());
        if (!allVideos.isEmpty()) covers.put("كل الفيديوهات", allVideos.get(0));
        for (int i = 0; i < allVideos.size(); i++) {
            String b = allBuckets.get(i);
            counts.put(b, counts.containsKey(b) ? counts.get(b) + 1 : 1);
            if (!covers.containsKey(b)) covers.put(b, allVideos.get(i));
        }
        ArrayList<String> albums = new ArrayList<>(counts.keySet());
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        TextView header = new TextView(this);
        header.setText("الألبومات");
        header.setTextColor(Color.WHITE);
        header.setTextSize(22);
        header.setPadding(32, 40, 32, 24);
        root.addView(header);
        GridView grid = new GridView(this);
        grid.setNumColumns(2);
        grid.setHorizontalSpacing(6);
        grid.setVerticalSpacing(6);
        grid.setPadding(6, 0, 6, 6);
        grid.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return albums.size(); }
            @Override public Object getItem(int p) { return albums.get(p); }
            @Override public long getItemId(int p) { return p; }
            @Override public View getView(int p, View cv, ViewGroup parent) {
                FrameLayout cell = new FrameLayout(MainActivity.this);
                cell.setLayoutParams(new GridView.LayoutParams(-1, 460));
                cell.setBackgroundColor(Color.DKGRAY);
                ImageView iv = new ImageView(MainActivity.this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                cell.addView(iv, new FrameLayout.LayoutParams(-1, -1));
                Uri cover = covers.get(albums.get(p));
                if (cover != null) loadThumb(iv, cover);
                TextView label = new TextView(MainActivity.this);
                label.setText(albums.get(p) + "\n" + counts.get(albums.get(p)) + " فيديو");
                label.setTextColor(Color.WHITE);
                label.setTextSize(16);
                label.setPadding(20, 14, 20, 14);
                label.setBackgroundColor(0xAA000000);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2);
                lp.gravity = Gravity.BOTTOM;
                cell.addView(label, lp);
                return cell;
            }
        });
        grid.setOnItemClickListener((a, v, pos, id) -> openAlbum(albums.get(pos)));
        root.addView(grid, new LinearLayout.LayoutParams(-1, -1));
        setContentView(root);
    }

    private void openAlbum(String album) {
        currentAlbum = album;
        videos.clear();
        names.clear();
        for (int i = 0; i < allVideos.size(); i++) {
            if (album.equals("كل الفيديوهات") || album.equals(allBuckets.get(i))) {
                videos.add(allVideos.get(i));
                names.add(allNames.get(i));
            }
        }
        showGallery();
    }

    private void showGallery() {
        screen = 1;
        landscape = false;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        if (player != null) player.pause();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        TextView header = new TextView(this);
        header.setText("‹ " + currentAlbum + " (" + videos.size() + ")");
        header.setTextColor(Color.WHITE);
        header.setTextSize(20);
        header.setPadding(32, 40, 32, 24);
        header.setOnClickListener(v -> showAlbums());
        root.addView(header);
        GridView grid = new GridView(this);
        grid.setNumColumns(3);
        grid.setHorizontalSpacing(4);
        grid.setVerticalSpacing(4);
        grid.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return videos.size(); }
            @Override public Object getItem(int p) { return videos.get(p); }
            @Override public long getItemId(int p) { return p; }
            @Override public View getView(int p, View cv, ViewGroup parent) {
                ImageView iv;
                if (cv instanceof ImageView) iv = (ImageView) cv;
                else {
                    iv = new ImageView(MainActivity.this);
                    iv.setLayoutParams(new GridView.LayoutParams(-1, 420));
                    iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    iv.setBackgroundColor(Color.DKGRAY);
                }
                loadThumb(iv, videos.get(p));
                return iv;
            }
        });
        grid.setOnItemClickListener((a, v, pos, id) -> showPlayer(pos));
        root.addView(grid, new LinearLayout.LayoutParams(-1, -1));
        setContentView(root);
    }
        private void showPlayer(int startIndex) {
        screen = 2;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        PlayerView playerView = new PlayerView(this);
        playerView.setPlayer(player);
        playerView.setUseController(false);
        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        root.addView(playerView, new FrameLayout.LayoutParams(-1, -1));

        TextView back = new TextView(this);
        back.setText("‹ رجوع");
        back.setTextColor(Color.WHITE);
        back.setTextSize(18);
        back.setPadding(28, 36, 28, 16);
        back.setShadowLayer(6, 0, 2, Color.BLACK);
        back.setOnClickListener(v -> showGallery());
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-2, -2);
        bp.gravity = Gravity.TOP | Gravity.START;
        root.addView(back, bp);

        TextView rotate = new TextView(this);
        rotate.setText("⟳ قلب الشاشة");
        rotate.setTextColor(Color.WHITE);
        rotate.setTextSize(16);
        rotate.setPadding(28, 36, 28, 16);
        rotate.setShadowLayer(6, 0, 2, Color.BLACK);
        rotate.setOnClickListener(v -> {
            landscape = !landscape;
            setRequestedOrientation(landscape
                ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        });
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(-2, -2);
        rp.gravity = Gravity.TOP | Gravity.END;
        root.addView(rotate, rp);

        title = new TextView(this);
        title.setTextColor(Color.WHITE);
        title.setTextSize(14);
        title.setSingleLine(true);
        title.setPadding(28, 90, 28, 10);
        title.setShadowLayer(6, 0, 2, Color.BLACK);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-1, -2);
        tp.gravity = Gravity.TOP;
        root.addView(title, tp);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(24, 10, 24, 30);
        timeText = new TextView(this);
        timeText.setTextColor(Color.WHITE);
        timeText.setTextSize(13);
        bottom.addView(timeText);
        seekBar = new SeekBar(this);
        seekBar.setMax(1000);
                    seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (fromUser && player.getDuration() > 0) {
                    timeText.setText(format(player.getDuration() * p / 1000)
                        + " / " + format(player.getDuration()));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar s) { seeking = true; }
            @Override public void onStopTrackingTouch(SeekBar s) {
                seeking = false;
                if (player.getDuration() > 0) {
                    player.seekTo(player.getDuration() * s.getProgress() / 1000);
                }
            }
        });});
        bottom.addView(seekBar);
        FrameLayout.LayoutParams botp = new FrameLayout.LayoutParams(-1, -2);
        botp.gravity = Gravity.BOTTOM;
        root.addView(bottom, botp);
        playerView.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                downY = e.getY();
            } else if (e.getAction() == MotionEvent.ACTION_UP) {
                float dy = e.getY() - downY;
                if (dy < -120) play(index + 1);
                else if (dy > 120) play(index - 1);
                else {
                    long now = System.currentTimeMillis();
                    if (now - lastTap < 300) {
                        if (player.isPlaying()) player.pause(); else player.play();
                    }
                    lastTap = now;
                }
            }
            return true;
        }); setContentView(root);
        handler.removeCallbacks(updater);
        handler.post(updater);
        play(startIndex);
    }

    private void play(int i) {
        if (videos.isEmpty()) return;
        index = (i + videos.size()) % videos.size();
        title.setText(names.get(index));
        player.setMediaItem(MediaItem.fromUri(videos.get(index)));
        player.prepare();
        player.play();
    }
    private String format(long ms) {
        long s = ms / 1000;
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    private void checkPermission() {
        String perm = Build.VERSION.SDK_INT >= 33
            ? Manifest.permission.READ_MEDIA_VIDEO
            : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED) {
            loadVideos();
        } else {
            requestPermissions(new String[]{perm}, 1);
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        loadVideos();
    }
    private void loadVideos() {
        allVideos.clear();
        allNames.clear();
        allBuckets.clear();
        String[] cols = {
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME
        };
        Cursor c = getContentResolver().query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cols, null, null,
            MediaStore.Video.Media.DATE_ADDED + " DESC");
        if (c != null) {
            while (c.moveToNext()) {
                long id = c.getLong(0);
                allVideos.add(ContentUris.withAppendedId(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id));
                allNames.add(c.getString(1));
                String bucket = c.getString(2);
                allBuckets.add(bucket == null ? "أخرى" : bucket);
            }
            c.close();
        }
        showAlbums();
    }

    @Override public void onBackPressed() {
        if (screen == 2) showGallery();
        else if (screen == 1) showAlbums();
        else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(updater);
        if (player != null) player.release();
        super.onDestroy();
    }
}
