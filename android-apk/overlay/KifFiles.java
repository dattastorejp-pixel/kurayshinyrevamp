package com.hatkid.mkxpz.kif;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** File work for the KIF installer and Mod Manager. Plain Java, no Android. */
public final class KifFiles
{
    private KifFiles() {}

    public interface Progress { void update(long bytes); }

    private static final String OFF = ".off";    // disabled by the player
    private static final String SAFE = ".safe";  // hidden for one safe start

    /** Windows-only files that are useless on a phone. */
    static boolean skip(String name)
    {
        String n = name.toLowerCase(Locale.ROOT);
        return n.startsWith("required_by_installer_updater/") || n.startsWith(".git")
            || n.endsWith(".exe") || n.endsWith(".dll") || n.endsWith(".bat")
            || n.endsWith(".lnk") || n.endsWith(".pck");
    }

    private static File child(File dir, String name) throws IOException
    {
        File out = new File(dir, name);
        if (!out.getCanonicalPath().startsWith(dir.getCanonicalPath() + File.separator))
            throw new IOException("Unsafe path in ZIP: " + name);
        return out;
    }

    private static void copy(InputStream in, File out) throws IOException
    {
        File parent = out.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs())
            throw new IOException("Cannot create " + parent);
        try (OutputStream os = new FileOutputStream(out)) {
            byte[] buf = new byte[65536];
            int r;
            while ((r = in.read(buf)) > 0)
                os.write(buf, 0, r);
        }
    }

    /**
     * Unpacks a GitHub source ZIP while it downloads, dropping its single top
     * folder. Existing files are overwritten; extra files (mods, downloaded
     * sprites) are left alone.
     */
    public static void installGame(InputStream raw, File dest, Progress p) throws IOException
    {
        final long[] read = {0};
        InputStream counted = new FilterInputStream(raw) {
            @Override public int read(byte[] b, int off, int len) throws IOException {
                int r = super.read(b, off, len);
                if (r > 0) { read[0] += r; if (p != null) p.update(read[0]); }
                return r;
            }
        };
        if (!dest.isDirectory() && !dest.mkdirs())
            throw new IOException("Cannot create " + dest);
        try (ZipInputStream zin = new ZipInputStream(new BufferedInputStream(counted, 65536))) {
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                String n = e.getName();
                n = n.substring(n.indexOf('/') + 1);
                if (n.isEmpty() || e.isDirectory() || skip(n))
                    continue;
                copy(zin, child(dest, n));
            }
        }
        if (!new File(dest, "Data/Scripts.rxdata").isFile())
            throw new IOException("Download is incomplete or is not the game");
    }

    /**
     * Adds a mod. A .rb goes into Mods/. In a .zip, Mods/, Graphics/, Audio/,
     * Data/ and Fonts/ folders keep their place (one wrapper folder is
     * allowed); loose .rb files go into Mods/. Returns the number of files.
     */
    public static int importMod(InputStream in, String name, File game) throws IOException
    {
        File mods = new File(game, "Mods");
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".rb")) {
            copy(in, child(mods, new File(name).getName()));
            return 1;
        }
        if (!lower.endsWith(".zip"))
            throw new IOException("Pick a .rb or .zip file");
        int count = 0;
        try (ZipInputStream zin = new ZipInputStream(new BufferedInputStream(in))) {
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                String n = e.getName().replace('\\', '/');
                if (e.isDirectory() || n.startsWith("__MACOSX/"))
                    continue;
                String[] parts = n.split("/");
                String target = null;
                for (int i = 0; i < Math.min(2, parts.length - 1) && target == null; i++)
                    if (parts[i].matches("Mods|Graphics|Audio|Data|Fonts"))
                        target = String.join("/", Arrays.copyOfRange(parts, i, parts.length));
                if (target == null && n.toLowerCase(Locale.ROOT).endsWith(".rb"))
                    target = "Mods/" + parts[parts.length - 1];
                if (target == null)
                    continue;
                copy(zin, child(game, target));
                count++;
            }
        }
        if (count == 0)
            throw new IOException("No mod files found in that ZIP");
        return count;
    }

    /** Mod file names as shown to the player, without the ".off" marker. */
    public static List<String> mods(File game)
    {
        List<String> out = new ArrayList<>();
        String[] names = new File(game, "Mods").list();
        if (names != null)
            for (String n : names)
                if (n.endsWith(".rb")) out.add(n);
                else if (n.endsWith(".rb" + OFF)) out.add(n.substring(0, n.length() - OFF.length()));
        Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    public static boolean isEnabled(File game, String mod)
    {
        return new File(game, "Mods/" + mod).isFile();
    }

    public static void setEnabled(File game, String mod, boolean on)
    {
        File a = new File(game, "Mods/" + mod), b = new File(game, "Mods/" + mod + OFF);
        if (on && b.isFile()) { a.delete(); b.renameTo(a); }
        else if (!on && a.isFile()) { b.delete(); a.renameTo(b); }
    }

    public static void delete(File game, String mod)
    {
        new File(game, "Mods/" + mod).delete();
        new File(game, "Mods/" + mod + OFF).delete();
    }

    public static void hideForSafeStart(File game)
    {
        for (String m : mods(game)) {
            File a = new File(game, "Mods/" + m);
            if (a.isFile()) a.renameTo(new File(game, "Mods/" + m + SAFE));
        }
    }

    public static void restoreAfterSafeStart(File game)
    {
        File[] files = new File(game, "Mods").listFiles();
        if (files != null)
            for (File f : files)
                if (f.getName().endsWith(SAFE))
                    f.renameTo(new File(f.getPath().substring(0, f.getPath().length() - SAFE.length())));
    }
}
