package ru.perry.visuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Local configs in ~/.perryvisuals/configs/ and cloud sharing by 6-digit numeric codes.
 *
 * The code -> blob mapping lives in a public key-value registry (keyval.org), so a code
 * generated on one computer can be activated on any other computer. A local registry is
 * kept as a fallback cache. Config payloads are stored on paste.rs with jsonblob.com as fallback.
 */
public final class ConfigManager {
    private static final Gson GSON = new GsonBuilder().create();
    private static final Path DIR = Paths.get(System.getProperty("user.home"), ".perryvisuals", "configs");
    private static final Path REGISTRY = DIR.resolve("_cloud_registry.json");

    private static final String REGISTRY_BASE = "https://api.keyval.org/";
    private static final String REGISTRY_PREFIX = "pv7f3a-";
    private static final String JSONBLOB = "https://jsonblob.com/api/jsonBlob";
    private static final String PASTER = "https://paste.rs/";

    private ConfigManager() {}

    public static List<String> listLocal() {
        try {
            Files.createDirectories(DIR);
            List<String> out = new ArrayList<String>();
            try (DirectoryStream<Path> ds = Files.newDirectoryStream(DIR, "*.json")) {
                for (Path p : ds) {
                    String n = p.getFileName().toString();
                    if (n.equals("_cloud_registry.json")) continue;
                    out.add(n.substring(0, n.length() - 5));
                }
            }
            Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
            return out;
        } catch (Exception e) { return Collections.emptyList(); }
    }

    public static void saveLocal(String name, PerryVisualsClient.Settings s) throws IOException {
        Files.createDirectories(DIR);
        Files.write(DIR.resolve(sanitize(name) + ".json"), GSON.toJson(s).getBytes(StandardCharsets.UTF_8));
    }

    public static PerryVisualsClient.Settings loadLocal(String name) throws IOException {
        String raw = new String(Files.readAllBytes(DIR.resolve(sanitize(name) + ".json")), StandardCharsets.UTF_8);
        PerryVisualsClient.Settings s = GSON.fromJson(raw, PerryVisualsClient.Settings.class);
        if (s == null) s = new PerryVisualsClient.Settings();
        if (s.recentNicks == null) s.recentNicks = new ArrayList<String>();
        return s;
    }

    public static void deleteLocal(String name) throws IOException {
        Files.deleteIfExists(DIR.resolve(sanitize(name) + ".json"));
    }

    private static String sanitize(String name) {
        String n = name == null ? "" : name.trim().replaceAll("[^A-Za-z0-9_\\-а-яА-Я ]", "");
        if (n.isEmpty()) n = "config";
        if (n.length() > 32) n = n.substring(0, 32);
        return n;
    }

    public static class CloudResult {
        public final String code;
        public final int usesLeft;
        public final String message; // OK, APPLIED, APPLIED_LAST, LIMIT
        public CloudResult(String code, int usesLeft, String message) {
            this.code = code; this.usesLeft = usesLeft; this.message = message;
        }
    }

    public static CloudResult createCloudCode(PerryVisualsClient.Settings settings, int usesLimit) throws Exception {
        Files.createDirectories(DIR);
        JsonObject wrapper = new JsonObject();
        wrapper.add("config", GSON.toJsonTree(settings));
        String payload = GSON.toJson(wrapper);
        String blob = uploadPayload(payload);

        String code = null;
        for (int attempt = 0; attempt < 25; attempt++) {
            String candidate = String.format(Locale.ROOT, "%06d", ThreadLocalRandom.current().nextInt(0, 1000000));
            JsonObject existing = fetchRegistry(candidate);
            if (existing != null && existing.has("id")) continue;
            JsonObject entry = new JsonObject();
            entry.addProperty("id", blob);
            entry.addProperty("uses", usesLimit < 0 ? -1 : usesLimit);
            if (remoteSet(candidate, entry)) {
                code = candidate;
                break;
            }
            // Public registry may be temporarily unavailable: keep the code in the local
            // registry so it still works on this computer and never returns a duplicate.
            if (localSet(candidate, entry)) {
                code = candidate;
                break;
            }
        }
        if (code == null) throw new IOException("Не удалось зарегистрировать код. Попробуйте ещё раз.");

        JsonObject entry = new JsonObject();
        entry.addProperty("id", blob);
        entry.addProperty("uses", usesLimit < 0 ? -1 : usesLimit);
        localSet(code, entry);
        return new CloudResult(code, usesLimit < 0 ? -1 : usesLimit, "OK");
    }

    public static CloudResult applyCloudCode(String code) throws Exception {
        if (code == null || !code.matches("\\d{6}")) {
            throw new IllegalArgumentException("Код должен содержать ровно 6 цифр.");
        }
        JsonObject entry = fetchRegistry(code);
        if (entry == null || !entry.has("id") || optString(entry, "id").isEmpty()) {
            throw new IllegalStateException("Код не найден или срок его действия истёк.");
        }
        int uses = entry.has("uses") ? entry.get("uses").getAsInt() : 0;
        if (uses == 0) return new CloudResult(code, 0, "LIMIT");

        String id = optString(entry, "id");
        String body = downloadPayload(id);
        JsonObject parsed = safeJson(body);
        if (parsed == null) throw new IllegalStateException("Повреждённые данные конфига в облаке.");
        JsonObject cfgJson = parsed.has("config") && parsed.get("config").isJsonObject()
            ? parsed.getAsJsonObject("config") : parsed;
        PerryVisualsClient.Settings cfg = GSON.fromJson(cfgJson, PerryVisualsClient.Settings.class);
        if (cfg == null) throw new IllegalStateException("Повреждённые данные конфига в облаке.");
        if (cfg.recentNicks == null) cfg.recentNicks = new ArrayList<String>();
        PerryVisualsClient.settings = cfg;
        PerryVisualsClient.settings.save();

        int remaining = uses < 0 ? -1 : uses - 1;
        entry.addProperty("uses", remaining);
        // Update both cloud and local registries; remote failure must not lose the local decrement.
        remoteSet(code, entry);
        localSet(code, entry);
        return new CloudResult(code, remaining, remaining == 0 ? "APPLIED_LAST" : "APPLIED");
    }

    private static JsonObject fetchRegistry(String code) {
        JsonObject remote = remoteGet(code);
        if (remote != null) return remote;
        return localGet(code);
    }

    private static JsonObject remoteGet(String code) {
        try {
            String resp = httpGet(REGISTRY_BASE + "get/" + REGISTRY_PREFIX + code);
            JsonObject o = safeJson(resp);
            if (o == null || !"SUCCESS".equals(optString(o, "status"))) return null;
            String val = optString(o, "val");
            if (val.isEmpty()) return null;
            byte[] raw = Base64.getUrlDecoder().decode(val.trim());
            return safeJson(new String(raw, StandardCharsets.UTF_8));
        } catch (Exception e) { return null; }
    }

    private static boolean remoteSet(String code, JsonObject entry) {
        try {
            String encoded = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(GSON.toJson(entry).getBytes(StandardCharsets.UTF_8));
            String resp = httpGet(REGISTRY_BASE + "set/" + REGISTRY_PREFIX + code + "/" + encoded);
            JsonObject status = safeJson(resp);
            return status != null && "SUCCESS".equals(optString(status, "status"));
        } catch (Exception e) { return false; }
    }

    private static JsonObject localGet(String code) {
        JsonObject o = readLocalRegistry();
        return o.has(code) && o.get(code).isJsonObject() ? o.getAsJsonObject(code) : null;
    }

    private static boolean localSet(String code, JsonObject entry) {
        try {
            JsonObject cache = readLocalRegistry();
            cache.add(code, entry);
            writeLocalRegistry(cache);
            return true;
        } catch (Exception e) { return false; }
    }

    private static JsonObject readLocalRegistry() {
        try {
            if (!Files.exists(REGISTRY)) return new JsonObject();
            JsonObject o = safeJson(new String(Files.readAllBytes(REGISTRY), StandardCharsets.UTF_8));
            return o == null ? new JsonObject() : o;
        } catch (Exception e) { return new JsonObject(); }
    }

    private static void writeLocalRegistry(JsonObject o) {
        try { Files.createDirectories(DIR); Files.write(REGISTRY, GSON.toJson(o).getBytes(StandardCharsets.UTF_8)); }
        catch (Exception ignored) {}
    }

    private static String uploadPayload(String json) throws Exception {
        try {
            String url = httpRequest("POST", PASTER, json, "text/plain; charset=utf-8", false);
            if (url != null && !url.trim().isEmpty()) {
                String trimmed = url.trim();
                String id = trimmed.substring(trimmed.lastIndexOf('/') + 1).trim();
                if (!id.isEmpty()) return "paste:" + id;
            }
        } catch (Exception ignored) {}
        String loc = httpRequest("POST", JSONBLOB, json, "application/json; charset=utf-8", true);
        if (loc == null || loc.trim().isEmpty()) throw new IOException("Облачное хранилище недоступно.");
        String id = loc.trim().substring(loc.trim().lastIndexOf('/') + 1).trim();
        if (id.isEmpty()) throw new IOException("Облачное хранилище вернуло пустой идентификатор.");
        return "jsonblob:" + id;
    }

    private static String downloadPayload(String id) throws Exception {
        if (id.startsWith("paste:")) return httpGet(PASTER + id.substring("paste:".length()));
        if (id.startsWith("jsonblob:")) return httpGet(JSONBLOB + "/" + id.substring("jsonblob:".length()));
        return httpGet(PASTER + id);
    }

    private static String httpGet(String url) throws Exception {
        return httpRequest("GET", url, null, null, false);
    }

    /** Returns response body, or Location header when returnLocation is true. */
    private static String httpRequest(String method, String url, String body, String contentType, boolean returnLocation) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(9000);
        c.setReadTimeout(12000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "PERRYVisuals/1.3");
        if (body != null) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", contentType);
            try (OutputStream os = c.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }
        }
        int code = c.getResponseCode();
        if (returnLocation) {
            String loc = c.getHeaderField("Location");
            if (loc == null) loc = c.getHeaderField("location");
            c.disconnect();
            if (code < 200 || code >= 300) throw new IOException("HTTP " + code);
            return loc;
        }
        InputStream is = null;
        try { is = c.getInputStream(); } catch (IOException e) { is = c.getErrorStream(); }
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        if (is != null) {
            try {
                byte[] buf = new byte[4096]; int r;
                while ((r = is.read(buf)) >= 0) bos.write(buf, 0, r);
            } finally { is.close(); }
        }
        c.disconnect();
        String resp = new String(bos.toByteArray(), StandardCharsets.UTF_8);
        if (code < 200 || code >= 300) throw new IOException("HTTP " + code + ": " + resp);
        return resp;
    }

    private static JsonObject safeJson(String s) {
        if (s == null) return null;
        try { return JsonParser.parseString(s).getAsJsonObject(); } catch (Exception e) { return null; }
    }

    private static String optString(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
    }
}
