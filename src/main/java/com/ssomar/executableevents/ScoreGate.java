package com.ssomar.executableevents;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks that SCore is installed before the plugin touches any of its classes.
 *
 * <p>This class only uses Bukkit and the JDK, so it loads when SCore is missing. When SCore is missing it prints
 * where to get it and downloads the latest SCore for this Minecraft version from Modrinth into plugins/ (checked
 * against the SHA-512 that Modrinth publishes); the server must then be restarted. The download can be turned off
 * with {@code auto-download-score: false} in the plugin's config.yml. Copied from sbuilder/qa/score_gate: keep the
 * copies of every plugin identical.
 */
public final class ScoreGate {

    private static final String SCORE_PAGE = "https://splugins.net/plugins/score/free";
    private static final String MODRINTH_PAGE = "https://modrinth.com/plugin/score";
    private static final String DISCORD = "https://discord.gg/splugins";
    private static final String MODRINTH_API = "https://api.modrinth.com/v2/project/ZfcV7L06/version";
    /** JVM-wide claim, so only one of our plugins downloads SCore when several of them start without it */
    private static final String CLAIM = "splugins.score.download";
    private static final String LINE = "================================================================";

    private ScoreGate() {
    }

    /** True when SCore is loaded on this server. */
    public static boolean isPresent() {
        return Bukkit.getPluginManager().getPlugin("SCore") != null;
    }

    /**
     * Returns true when SCore is installed. Otherwise prints the message, starts the download (unless it is turned
     * off or a SCore jar is already in plugins/) and returns false: the caller must disable itself.
     */
    public static boolean check(JavaPlugin plugin) {
        if (isPresent()) return true;
        Logger log = plugin.getLogger();
        String name = plugin.getName();
        log.severe(LINE);
        log.severe(name + " needs SCore, our free library, and SCore is not installed.");
        log.severe(name + " stays disabled until SCore is installed.");

        File pluginsDir = plugin.getDataFolder().getParentFile();
        File existing = findScoreJar(pluginsDir);
        boolean auto = true;
        try {
            auto = plugin.getConfig().getBoolean("auto-download-score", true);
        } catch (Throwable ignored) {
        }

        if (existing != null) {
            log.severe("A SCore jar is in plugins/ (" + existing.getName() + ") but SCore did not start:");
            log.severe("look for its error above in this log, or replace it with the latest SCore.");
        } else if (!auto) {
            log.severe("The automatic download is off (auto-download-score: false in config.yml).");
        } else if (System.getProperties().putIfAbsent(CLAIM, name) != null) {
            log.severe("SCore is being downloaded by " + System.getProperty(CLAIM) + ". Restart the server when it is done.");
        } else {
            log.severe("Downloading SCore from Modrinth into plugins/ ...");
            startDownload(plugin, pluginsDir);
        }
        log.severe("Download SCore yourself: " + SCORE_PAGE);
        log.severe("                      or " + MODRINTH_PAGE);
        log.severe("Help: " + DISCORD);
        log.severe(LINE);
        return false;
    }

    private static File findScoreJar(File dir) {
        File[] files = dir == null ? null : dir.listFiles();
        if (files == null) return null;
        for (File f : files) {
            String n = f.getName().toLowerCase();
            if (f.isFile() && n.startsWith("score") && n.endsWith(".jar")) return f;
        }
        return null;
    }

    private static void startDownload(final JavaPlugin plugin, final File pluginsDir) {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                download(plugin, pluginsDir);
            }
        }, plugin.getName() + "-SCore-download");
        t.setDaemon(true);
        t.start();
    }

    private static void download(JavaPlugin plugin, File pluginsDir) {
        Logger log = plugin.getLogger();
        String agent = "SPlugins/" + plugin.getName() + "/" + plugin.getDescription().getVersion() + " (splugins.net)";
        File part = null;
        try {
            // "1.21.11-R0.1-SNAPSHOT" or "26.3.build.34-alpha": keep the leading numbers
            Matcher v = Pattern.compile("^\\d+(?:\\.\\d+)*").matcher(Bukkit.getBukkitVersion());
            String mc = v.find() ? v.group() : Bukkit.getBukkitVersion();
            String json = new String(get(MODRINTH_API + "?game_versions=" + URLEncoder.encode("[\"" + mc + "\"]", "UTF-8"), agent), "UTF-8");
            if (json.indexOf("\"files\"") < 0) {
                log.warning("No SCore build is listed for Minecraft " + mc + " on Modrinth: taking the latest one.");
                json = new String(get(MODRINTH_API, agent), "UTF-8");
            }
            String version = field(json, "version_number", 0);
            int files = json.indexOf("\"files\":[");
            if (version == null || files < 0) throw new IllegalStateException("unexpected answer from Modrinth");
            String url = field(json, "url", files);
            String sha512 = field(json, "sha512", files);
            if (url == null || sha512 == null) throw new IllegalStateException("unexpected answer from Modrinth");

            String safe = version.replaceAll("[^A-Za-z0-9._-]", "_");
            File target = new File(pluginsDir, "SCore-" + safe + ".jar");
            part = new File(pluginsDir, "SCore-" + safe + ".jar.part");
            MessageDigest digest = MessageDigest.getInstance("SHA-512");
            HttpURLConnection c = open(url, agent);
            InputStream in = c.getInputStream();
            OutputStream out = new FileOutputStream(part);
            try {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) {
                    digest.update(buf, 0, n);
                    out.write(buf, 0, n);
                }
            } finally {
                out.close();
                in.close();
            }
            if (!hex(digest.digest()).equalsIgnoreCase(sha512)) throw new IllegalStateException("the file does not match its SHA-512");
            if (!part.renameTo(target)) throw new IllegalStateException("cannot rename " + part.getName());
            part = null;
            log.severe(LINE);
            log.severe("SCore " + version + " was downloaded to plugins/" + target.getName() + ".");
            log.severe("Restart the server to finish installing " + plugin.getName() + ".");
            log.severe(LINE);
        } catch (Throwable e) {
            if (part != null && part.exists() && !part.delete()) part.deleteOnExit();
            log.severe(LINE);
            log.severe("SCore could not be downloaded automatically: " + e);
            log.severe("Download it from " + SCORE_PAGE + " (or " + MODRINTH_PAGE + ") and put it in plugins/.");
            log.severe(LINE);
        }
    }

    private static HttpURLConnection open(String url, String agent) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestProperty("User-Agent", agent);
        c.setConnectTimeout(10000);
        c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(true);
        int code = c.getResponseCode();
        if (code / 100 != 2) throw new IllegalStateException("HTTP " + code + " from " + url);
        return c;
    }

    private static byte[] get(String url, String agent) throws Exception {
        HttpURLConnection c = open(url, agent);
        InputStream in = c.getInputStream();
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    /** First "key":"value" of the JSON text after the index from; keys inside strings are escaped, so they do not match. */
    private static String field(String json, String key, int from) {
        String k = "\"" + key + "\":\"";
        int i = json.indexOf(k, from);
        if (i < 0) return null;
        int start = i + k.length();
        int end = json.indexOf('"', start);
        return end < 0 ? null : json.substring(start, end);
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
