package com.hatkid.mkxpz.kif;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import com.hatkid.mkxpz.AppPaths;
import com.hatkid.mkxpz.analyzer.RubyMarshal;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Portrait Pokedex: every species, and every sprite of it on this phone. */
public class SpriteActivity extends Activity
{
    private static final class Cell
    {
        final File file; final String label; final int number;
        Cell(File f, String l, int n) { file = f; label = l; number = n; }
    }

    private final Map<Integer, String> names = new TreeMap<>();
    private final ExecutorService loader = Executors.newFixedThreadPool(3);
    private final LruCache<String, Bitmap> cache =
        new LruCache<String, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 8)) {
            @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
        };
    private final List<Cell> cells = new ArrayList<>();
    private SpriteFiles.Index index;
    private File game;
    private int open;          // Pokedex number being viewed, 0 = the list
    private int tab;           // 0 base, 1 as head, 2 as body
    private int listPosition;
    private TextView title;
    private EditText search;
    private LinearLayout tabs;
    private GridView grid;
    private BaseAdapter adapter;

    @Override
    protected void onCreate(Bundle b)
    {
        super.onCreate(b);
        game = new File(AppPaths.games(this), "kif");
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(16, 64, 16, 16);
        title = new TextView(this);
        title.setTextSize(20);
        title.setText("Reading sprites...");
        box.addView(title);
        search = new EditText(this);
        search.setHint("Search name or number");
        search.setSingleLine(true);
        box.addView(search);
        tabs = new LinearLayout(this);
        String[] labels = {"Base", "As head", "As body"};
        for (int i = 0; i < labels.length; i++) {
            final int which = i;
            Button t = new Button(this);
            t.setText(labels[i]);
            t.setOnClickListener(v -> { tab = which; show(); });
            tabs.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        tabs.setVisibility(View.GONE);
        box.addView(tabs);
        grid = new GridView(this);
        grid.setNumColumns(3);
        box.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(box);

        adapter = new BaseAdapter() {
            @Override public int getCount() { return cells.size(); }
            @Override public Object getItem(int i) { return cells.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View old, ViewGroup parent) { return cell(cells.get(i), old); }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, i, id) -> tapped(cells.get(i)));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b2, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b2, int c) { if (open == 0) show(); }
            @Override public void afterTextChanged(Editable e) {}
        });

        new Thread(() -> {
            Map<Integer, String> read = readNames();
            SpriteFiles.Index found = SpriteFiles.scan(game);
            runOnUiThread(() -> {
                names.putAll(read);
                // Without readable names, still list every number that has sprites
                for (Set<Integer> numbers : Arrays.asList(found.base.keySet(), found.asHead.keySet()))
                    for (int n : numbers)
                        if (!names.containsKey(n)) names.put(n, "#" + n);
                index = found;
                show();
            });
        }).start();
    }

    private Map<Integer, String> readNames()
    {
        Map<Integer, String> out = new HashMap<>();
        try (InputStream in = new FileInputStream(new File(game, "Data/species.dat"))) {
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int r;
            while ((r = in.read(buf)) > 0) all.write(buf, 0, r);
            Object data = RubyMarshal.load(all.toByteArray());
            for (Object value : ((Map<?, ?>) data).values()) {
                Map<?, ?> species = (Map<?, ?>) value;
                Object number = species.get("@id_number"), name = species.get("@real_name");
                if (number instanceof Long && name instanceof byte[])
                    out.put(((Long) number).intValue(), new String((byte[]) name, "UTF-8"));
            }
        } catch (Exception e) {
            android.util.Log.w("kif", "Cannot read species names", e);
        }
        return out;
    }

    private File icon(int number)
    {
        List<File> own = index.base.get(number);
        if (own != null)
            for (File f : own)
                if (f.getName().equalsIgnoreCase(number + ".png")) return f;
        if (own != null) return own.get(0);
        File generated = new File(game, "Graphics/Battlers/" + number + "/" + number + ".png");
        return generated.isFile() ? generated : null;
    }

    private String name(String number)
    {
        String n = number.length() > 6 ? null : names.get(Integer.parseInt(number));
        return n == null ? "#" + number : n;
    }

    private String label(File f)
    {
        String n = f.getName().substring(0, f.getName().length() - 4);
        if (tab == 0) return n;
        String[] parts = n.split("\\.");
        String body = parts[1].replaceAll("[a-z]+$", "");
        return name(parts[0]) + " + " + name(body) + " " + parts[1].substring(body.length());
    }

    private void show()
    {
        if (index == null) return;
        cells.clear();
        if (open == 0) {
            String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
            for (Map.Entry<Integer, String> e : names.entrySet())
                if (q.isEmpty() || e.getValue().toLowerCase(Locale.ROOT).contains(q) || String.valueOf(e.getKey()).equals(q))
                    cells.add(new Cell(icon(e.getKey()), e.getKey() + " " + e.getValue(), e.getKey()));
            title.setText("Pokedex (" + cells.size() + ")");
        } else {
            Map<Integer, List<File>> source = tab == 0 ? index.base : tab == 1 ? index.asHead : index.asBody;
            List<File> files = source.get(open);
            if (files != null)
                for (File f : files) cells.add(new Cell(f, label(f), 0));
            title.setText(open + " " + names.get(open) + ": " + cells.size() + " sprite(s) on this phone");
        }
        search.setVisibility(open == 0 ? View.VISIBLE : View.GONE);
        tabs.setVisibility(open == 0 ? View.GONE : View.VISIBLE);
        for (int i = 0; i < tabs.getChildCount(); i++)
            tabs.getChildAt(i).setAlpha(i == tab ? 1f : 0.5f);
        adapter.notifyDataSetChanged();
    }

    private View cell(Cell c, View old)
    {
        LinearLayout box = (LinearLayout) old;
        if (box == null) {
            box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            int side = getResources().getDisplayMetrics().widthPixels / 3 - 16;
            ImageView image = new ImageView(this);
            box.addView(image, new LinearLayout.LayoutParams(-1, side));
            TextView text = new TextView(this);
            text.setGravity(Gravity.CENTER);
            text.setTextSize(12);
            text.setLines(2);
            box.addView(text);
        }
        load((ImageView) box.getChildAt(0), c.file);
        ((TextView) box.getChildAt(1)).setText(c.label);
        return box;
    }

    private void show(ImageView view, Bitmap bitmap)
    {
        BitmapDrawable d = new BitmapDrawable(getResources(), bitmap);
        d.setFilterBitmap(false);    // keep pixel art sharp
        view.setImageDrawable(d);
    }

    private void load(ImageView view, File file)
    {
        String key = file == null ? "" : file.getPath();
        view.setTag(key);
        view.setImageDrawable(null);
        if (file == null) return;
        Bitmap ready = cache.get(key);
        if (ready != null) { show(view, ready); return; }
        loader.execute(() -> {
            if (!key.equals(view.getTag())) return;   // scrolled away
            Bitmap b = BitmapFactory.decodeFile(key);
            if (b == null) return;
            cache.put(key, b);
            runOnUiThread(() -> { if (key.equals(view.getTag())) show(view, b); });
        });
    }

    private void tapped(Cell c)
    {
        if (open == 0) {
            listPosition = grid.getFirstVisiblePosition();
            open = c.number;
            tab = 0;
            show();
            grid.setSelection(0);
            return;
        }
        Dialog big = new Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.rgb(40, 40, 40));
        ImageView image = new ImageView(this);
        int side = (int) (getResources().getDisplayMetrics().widthPixels * 0.85f);
        box.addView(image, new LinearLayout.LayoutParams(side, side));
        TextView text = new TextView(this);
        text.setText(c.label);
        text.setTextColor(Color.WHITE);
        text.setGravity(Gravity.CENTER);
        text.setPadding(8, 8, 8, 24);
        box.addView(text);
        load(image, c.file);
        box.setOnClickListener(v -> big.dismiss());
        big.setContentView(box);
        big.show();
    }

    @Override
    public void onBackPressed()
    {
        if (open != 0) {
            open = 0;
            show();
            grid.setSelection(listPosition);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy()
    {
        loader.shutdownNow();
        super.onDestroy();
    }
}
