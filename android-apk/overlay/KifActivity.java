package com.hatkid.mkxpz.kif;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.WindowManager;
import android.widget.*;

import com.hatkid.mkxpz.AppPaths;
import com.hatkid.mkxpz.MainActivity;
import com.hatkid.mkxpz.filemanager.FileManagerActivity;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Start screen: download/update the game, manage mods, play. */
public class KifActivity extends Activity
{
    private static final String GAME_URL =
        "https://github.com/kurayamiblackheart/kurayshinyrevamp/archive/refs/heads/release.zip";
    private static final int PICK_MOD = 1;
    private static final int PICK_SPRITES = 2;

    // Static so a download survives the screen being recreated
    private static volatile boolean sBusy;
    private static volatile String sStatus = "";
    private static KifActivity sShown;

    private File game;
    private LinearLayout box;
    private TextView status;

    @Override
    protected void onCreate(Bundle b)
    {
        super.onCreate(b);
        game = new File(AppPaths.games(this), "kif");
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 96, 48, 96);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
    }

    @Override
    protected void onResume()
    {
        super.onResume();
        sShown = this;
        KifFiles.restoreAfterSafeStart(game);
        draw();
    }

    @Override
    protected void onPause()
    {
        sShown = null;
        super.onPause();
    }

    private boolean installed()
    {
        return new File(game, ".kif-installed").isFile();
    }

    private void button(String text, Runnable action)
    {
        Button b = new Button(this);
        b.setText(text);
        b.setEnabled(!sBusy);
        b.setOnClickListener(v -> action.run());
        box.addView(b);
    }

    private void text(String s, int size)
    {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setPadding(0, 16, 0, 16);
        box.addView(t);
    }

    private void draw()
    {
        box.removeAllViews();
        if (sBusy) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        text("Kuray Infinite Fusion", 24);
        status = new TextView(this);
        status.setText(sStatus);
        box.addView(status);

        if (!installed()) {
            text("The game data is about 1 GB. Use Wi-Fi, keep at least 2 GB free "
                + "and keep this screen open until it finishes.", 16);
            button("Download game", this::download);
            return;
        }
        button("Play", () -> play(false));
        button("Play without mods (safe start)", () -> play(true));

        text("Sprites", 18);
        button("Sprite viewer", () -> startActivity(new Intent(this, SpriteActivity.class)));
        button("Import sprite pack (.zip)", () -> pick(PICK_SPRITES));

        text("Mods (changes apply at the next start)", 18);
        for (String mod : KifFiles.mods(game)) {
            LinearLayout row = new LinearLayout(this);
            CheckBox on = new CheckBox(this);
            on.setText(mod);
            on.setChecked(KifFiles.isEnabled(game, mod));
            on.setOnCheckedChangeListener((v, c) -> KifFiles.setEnabled(game, mod, c));
            row.addView(on, new LinearLayout.LayoutParams(0, -2, 1));
            Button del = new Button(this);
            del.setText("Delete");
            del.setOnClickListener(v -> confirm("Delete " + mod + "?", () -> {
                KifFiles.delete(game, mod);
                draw();
            }));
            row.addView(del);
            box.addView(row);
        }
        button("Import mod (.rb or .zip)", () -> confirm(
            "Mods are code that runs inside the game and can damage your save. "
            + "Only import mods you trust.", () -> pick(PICK_MOD)));
        text("Maintenance", 18);
        button("Update game", () -> confirm("Download about 1 GB again?", this::download));
        button("Files and save backup", () -> startActivity(new Intent(this, FileManagerActivity.class)));
    }

    private void confirm(String message, Runnable yes)
    {
        new AlertDialog.Builder(this).setMessage(message)
            .setPositiveButton("OK", (d, w) -> yes.run())
            .setNegativeButton("Cancel", null).show();
    }

    private void play(boolean safe)
    {
        if (safe) KifFiles.hideForSafeStart(game);
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra(MainActivity.EXTRA_GAME_PATH, game.getAbsolutePath());
        i.putExtra(MainActivity.EXTRA_GAME_TITLE, "Kuray Infinite Fusion");
        i.putExtra(MainActivity.EXTRA_GAME_ID, "kif");
        i.putExtra(MainActivity.EXTRA_RGSS, 1);
        startActivity(i);
    }

    private void pick(int request)
    {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, request);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data)
    {
        if ((request != PICK_MOD && request != PICK_SPRITES) || result != RESULT_OK || data == null)
            return;
        Uri uri = data.getData();
        String name = "mod";
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst())
                name = c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME));
        }
        final String file = name;
        if (request == PICK_SPRITES) {
            work("Importing sprites from " + file + "...", () -> {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    int n = SpriteFiles.importPack(in, game,
                        done -> report("Imported " + done + " sprites... keep this screen open"));
                    return "Imported " + n + " sprites.";
                }
            });
            return;
        }
        work("Importing " + file + "...", () -> {
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                return "Imported " + KifFiles.importMod(in, file, game) + " file(s).";
            }
        });
    }

    private void download()
    {
        work("Connecting...", () -> {
            File marker = new File(game, ".kif-installed");
            marker.delete();   // a half-finished update must not look installed
            HttpURLConnection c = (HttpURLConnection) new URL(GAME_URL).openConnection();
            c.setConnectTimeout(30000);
            c.setReadTimeout(60000);
            if (c.getResponseCode() != 200)
                throw new java.io.IOException("Server answered " + c.getResponseCode());
            final long[] shown = {0};
            try (InputStream in = c.getInputStream()) {
                KifFiles.installGame(in, game, bytes -> {
                    if (bytes - shown[0] >= 2_000_000) {
                        shown[0] = bytes;
                        report("Downloading and unpacking: " + (bytes / 1_000_000) + " MB");
                    }
                });
            }
            if (!marker.createNewFile())
                throw new java.io.IOException("Cannot finish the install");
            return "Game is ready.";
        });
    }

    private interface Job { String run() throws Exception; }

    private void work(String start, Job job)
    {
        if (sBusy) return;
        sBusy = true;
        sStatus = start;
        draw();
        new Thread(() -> {
            String result;
            try {
                result = job.run();
            } catch (Exception e) {
                result = "Failed: " + e.getMessage() + ". Please try again.";
            }
            sBusy = false;
            sStatus = result;
            KifActivity a = sShown;
            if (a != null) a.runOnUiThread(a::draw);
        }).start();
    }

    private static void report(String s)
    {
        sStatus = s;
        KifActivity a = sShown;
        if (a != null) a.runOnUiThread(() -> a.status.setText(s));
    }
}
