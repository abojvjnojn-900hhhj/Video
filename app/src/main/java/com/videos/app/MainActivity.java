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
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {

    private ExoPlayer player;
    private PlayerView playerView;
    private TextView title, timeText;
    private SeekBar seekBar;
    private GridView grid;
    private boolean inPlayer = false;
    private boolean seeking = false;
    private float downY = 0;
    private long lastTap = 0;
    private float lastTapX = 0;

    private final ArrayList<Uri> videos = new ArrayList<>();
    private final ArrayList<String> names = new ArrayList<>();
    private int index = 0;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable updater = new Runnable() {
        @Override public void run() {
            if (player != null && inPlayer && !seeking) {
                long dur = player.getDuration();
                long pos = player.getCurrentPosition();
                if (dur > 0) {
                    seekBar.setProgress((int) (pos * 1000 / dur));
                    timeText.setText(format(pos) + " / " + format(dur));
                }
            }
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);

        player = new ExoPlayer.Builder(this).build();
        player.setRepeatMode(Player.REPEAT_MODE_ONE);

        checkPermission();
    }

    private void showGallery() {
        inPlayer = false;
        if (player != null) player.pause();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);

        TextView header = new TextView(this);
        header.setText("فيديوهاتي (" + videos.size() + ")");
        header.setTextColor(Color.WHITE);
        header.setTextSize(20);
        header.setPadding(32, 40, 32, 24);
        root.addView(header);

        grid = new GridView(this);
        grid.setNumColumns(3);
        grid.setHorizontalSpacing(4);
        grid.setVerticalSpacing(4);
        grid.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return videos.size(); }
            @Override public Object getItem(int p) { return videos.get(p); }
            @Override public long getItemId(int p) { return p; }
            @Override public View getView(int p, View convertView, ViewGroup parent) {
                ImageView iv;
                if (convertView instanceof ImageView) {
                    iv = (ImageView) convertView;
                } else {
                    iv = new ImageView(MainActivity.this);
                    iv.setLayoutParams(new GridView.LayoutParams(-1, 420));
                    iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    iv.setBackgroundColor(Color.DKGRAY);
                }
                iv.setImageBitmap(null);
                new Thread(() -> {
                    try {
                        Bitmap bmp;
                        if (Build.VERSION.SDK_INT >= 29) {
                            bmp = getContentResolver().loadThumbnail(videos.get(p), new Size(360, 420), null);
                        } else {
                            long id = ContentUris.parseId(videos.get(p));
                            bmp = MediaStore.Video.Thumbnails.getThumbnail(getContentResolver(), id,
                                    MediaStore.Video.Thumbnails.MINI_KIND, null);
                        }
                        runOnUiThread(() -> iv.setImageBitmap(bmp));
                    } catch (Exception ignored) {}
                }).start();
                return iv;
            }
        });
        grid.setOnItemClickListener((parent, view, position, id) -> showPlayer(position));
        root.addView(grid, new LinearLayout.LayoutParams(-1, -1));

        setContentView(root);
    }

    private void showPlayer(int startIndex) {
        inPlayer = true;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        playerView = new PlayerView(this);
        playerView.setPlayer(player);
        playerView.setUseController(false);
        // FIT = الفيديو كامل من غير قص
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
        bottom.setPadding(24, 10, 24, 36);

        timeText = new TextView(this);
        timeText.setTextColor(Color.WHITE);
        timeText.setTextSize(13);
        timeText.setText("0:00 / 0:00");
        bottom.addView(timeText);

        seekBar = new SeekBar(this);
        seekBar.setMax(1000);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (fromUser && player.getDuration() > 0) {
                    long pos = player.getDuration() * progress / 1000;
                    timeText.setText(format(pos) + " / " + format(player.getDuration()));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar s) { seeking = true; }
            @Override public void onStopTrackingTouch(SeekBar s) {
                if (player.getDuration() > 0) {
                    player.seekTo(player.getDuration() * s.getProgress() / 1000);
                }
                seeking = false;
            }
        });
        bottom.addView(seekBar, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout.LayoutParams botP = new FrameLayout.LayoutParams(-1, -2);
        botP.gravity = Gravity.BOTTOM;
        root.addView(bottom, botP);

        playerView.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) downY = e.getY();
            if (e.getAction() == MotionEvent.ACTION_UP) {
                float dy = e.getY() - downY;
                if (dy < -120) {
                    play(index + 1);
                } else if (dy > 120) {
                    play(index - 1);
                } else {
                    long now = System.currentTimeMillis();
                    if (now - lastTap < 300) {
                        // دوسة مزدوجة: يمين تقديم، شمال ترجيع
                        if (e.getX() > v.getWidth() / 2f) {
                            player.seekTo(Math.min(player.getDuration(), player.getCurrentPosition() + 10000));
                        } else {
                            player.seekTo(Math.max(0, player.getCurrentPosition() - 10000));
                        }
                        lastTap = 0;
                    } else {
                        lastTap = now;
                        lastTapX = e.getX();
                        handler.postDelayed(() -> {
                            if (lastTap != 0 && System.currentTimeMillis() - lastTap >= 300) {
                                if (player.isPlaying()) player.pause(); else player.play();
                                lastTap = 0;
                            }
                        }, 320);
                    }
                }
            }
            return true;
        });

        setContentView(root);
        play(startIndex);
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

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            loadVideos();
        }
    }

    private void loadVideos() {
        videos.clear();
        names.clear();
        Uri collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] projection = {MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME};
        try (Cursor c = getContentResolver().query(collection, projection, null, null,
                MediaStore.Video.Media.DATE_ADDED + " DESC")) {
            if (c != null) {
                int idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
                int nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME);
                while (c.moveToNext()) {
                    videos.add(ContentUris.withAppendedId(collection, c.getLong(idCol)));
                    names.add(c.getString(nameCol));
                }
            }
        }
        showGallery();
    }

    private void play(int i) {
        if (videos.isEmpty()) return;
        if (i < 0) i = videos.size() - 1;
        if (i >= videos.size()) i = 0;
        index = i;
        title.setText(names.get(index));
        seekBar.setProgress(0);
        player.setMediaItem(MediaItem.fromUri(videos.get(index)));
        player.prepare();
        player.play();
    }

    @Override
    public void onBackPressed() {
        if (inPlayer) showGallery();
        else super.onBackPressed();
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(updater);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(updater);
        if (player != null) player.pause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (player != null) player.release();
    }
}
