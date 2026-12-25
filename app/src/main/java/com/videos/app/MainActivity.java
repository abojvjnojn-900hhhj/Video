package com.videos.app;

import android.Manifest;
import android.app.Activity;
import android.content.ContentUris;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import java.util.ArrayList;

public class MainActivity extends Activity {

    private ExoPlayer player;
    private PlayerView playerView;
    private TextView title;
    private final ArrayList<Uri> videos = new ArrayList<>();
    private final ArrayList<String> names = new ArrayList<>();
    private int index = 0;
    private float downY = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        player = new ExoPlayer.Builder(this).build();
        player.setRepeatMode(Player.REPEAT_MODE_ONE);

        playerView = new PlayerView(this);
        playerView.setPlayer(player);
        playerView.setUseController(false);
        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
        root.addView(playerView, new FrameLayout.LayoutParams(-1, -1));

        title = new TextView(this);
        title.setTextColor(Color.WHITE);
        title.setTextSize(15);
        title.setShadowLayer(6, 0, 2, Color.BLACK);
        title.setPadding(28, 36, 28, 10);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-1, -2);
        tp.gravity = Gravity.TOP;
        root.addView(title, tp);

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-2, -2);
        sp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        sp.rightMargin = 24;
        root.addView(side, sp);

        TextView next = makeButton("▲");
        TextView prev = makeButton("▼");
        side.addView(prev);
        side.addView(next);
        next.setOnClickListener(v -> play(index + 1));
        prev.setOnClickListener(v -> play(index - 1));

        root.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) downY = e.getY();
            if (e.getAction() == MotionEvent.ACTION_UP) {
                float dy = e.getY() - downY;
                if (dy < -120) play(index + 1);
                else if (dy > 120) play(index - 1);
                else {
                    if (player.isPlaying()) player.pause();
                    else player.play();
                }
            }
            return true;
        });

        setContentView(root);
        checkPermission();
    }

    private TextView makeButton(String text) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setTextSize(28);
        b.setGravity(Gravity.CENTER);
        b.setPadding(20, 20, 20, 20);
        b.setShadowLayer(6, 0, 2, Color.BLACK);
        return b;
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
        } else {
            title.setText("لازم توافق على إذن الفيديوهات");
        }
    }

    private void loadVideos() {
        videos.clear();
        names.clear();
        Uri collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] projection = {
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME
        };
        try (Cursor c = getContentResolver().query(
                collection, projection, null, null,
                MediaStore.Video.Media.DATE_ADDED + " DESC")) {
            if (c != null) {
                int idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
                int nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME);
                while (c.moveToNext()) {
                    long id = c.getLong(idCol);
                    videos.add(ContentUris.withAppendedId(collection, id));
                    names.add(c.getString(nameCol));
                }
            }
        }
        if (videos.isEmpty()) {
            title.setText("مفيش فيديوهات على الجهاز");
            Toast.makeText(this, "مفيش فيديوهات", Toast.LENGTH_LONG).show();
        } else {
            play(0);
        }
    }

    private void play(int i) {
        if (videos.isEmpty()) return;
        if (i < 0) i = videos.size() - 1;
        if (i >= videos.size()) i = 0;
        index = i;
        title.setText(names.get(index));
        player.setMediaItem(MediaItem.fromUri(videos.get(index)));
        player.prepare();
        player.play();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (player != null) player.pause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (player != null) player.release();
    }
}
