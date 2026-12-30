package com.perday.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Talks to Supabase. Every method here must run off the main thread. */
final class Cloud {
    private final Context context;
    private final SharedPreferences session;
    private final String url, key;

    Cloud(Context c) {
        context = c.getApplicationContext();
        session = context.getSharedPreferences("session", Context.MODE_PRIVATE);
        url = context.getString(R.string.supabase_url);
        key = context.getString(R.string.supabase_key);
    }

    boolean configured() { return url.startsWith("https://") && !key.isEmpty(); }
    boolean signedIn() { return session.contains("refresh"); }
    String email() { return session.getString("email", ""); }

    void signUp(String name, String email, String password) throws IOException, JSONException {
        JSONObject body = new JSONObject().put("email", email).put("password", password)
                .put("data", new JSONObject().put("full_name", name));
        send("POST", "/auth/v1/signup", body.toString(), null, null);
    }

    void signIn(String email, String password) throws IOException, JSONException {
        JSONObject body = new JSONObject().put("email", email).put("password", password);
        JSONObject r = new JSONObject(send("POST", "/auth/v1/token?grant_type=password",
                body.toString(), null, null));
        keep(r);
        started(r.getJSONObject("user").getString("id"), email);
    }

    private void started(String id, String email) throws IOException, JSONException {
        session.edit().putString("email", email).apply();
        Store s = new Store(context);
        String owner = s.string("local.owner", "");
        // Never mix one account's private data into another. Guest data has no owner and is kept.
        if (!owner.isEmpty() && !owner.equals(id)) s.wipeUser();
        s.set("local.owner", id);
        refreshStatus();
    }

    /** Emails a one-time sign-in link. A new address also becomes an access request. */
    void sendLink(String name, String email) throws IOException, JSONException {
        JSONObject body = new JSONObject().put("email", email).put("create_user", true);
        if (!name.isEmpty()) body.put("data", new JSONObject().put("full_name", name));
        send("POST", "/auth/v1/otp?redirect_to=" + URLEncoder.encode("perday://login", "UTF-8"),
                body.toString(), null, null);
        session.edit().putString("linkEmail", email).putLong("linkAt", System.currentTimeMillis()).apply();
    }

    /**
     * Finishes sign in from perday://login#access_token=...
     * Any app can open such a link, so it is only accepted if this phone asked for one
     * in the last hour and the account is the same email address.
     */
    String acceptLink(String fragment) throws IOException, JSONException {
        Map<String, String> values = new HashMap<>();
        for (String pair : (fragment == null ? "" : fragment).split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) values.put(pair.substring(0, eq), URLDecoder.decode(pair.substring(eq + 1), "UTF-8"));
        }
        String access = values.get("access_token"), refresh = values.get("refresh_token");
        if (access == null || refresh == null) {
            throw new IOException("This link did not work or has expired. Ask for a new one.");
        }
        String asked = session.getString("linkEmail", "");
        if (asked.isEmpty() || System.currentTimeMillis() - session.getLong("linkAt", 0) > 3_600_000L) {
            throw new IOException("Ask for a new sign-in link from this phone.");
        }
        JSONObject user = new JSONObject(send("GET", "/auth/v1/user", null, access, null));
        if (!user.getString("email").equalsIgnoreCase(asked)) {
            throw new IOException("This link is for a different email address.");
        }
        session.edit().putString("access", access).putString("refresh", refresh).remove("linkEmail").apply();
        started(user.getString("id"), asked);
        return sync();
    }

    private void keep(JSONObject r) throws JSONException {
        session.edit().putString("access", r.getString("access_token"))
                .putString("refresh", r.getString("refresh_token")).apply();
    }

    /** pending, approved, rejected or suspended. Also remembers the admin flag. */
    String refreshStatus() throws IOException, JSONException {
        Store s = new Store(context);
        JSONArray rows = new JSONArray(call("GET", "/rest/v1/profiles?select=status,is_admin,full_name&id=eq."
                + s.string("local.owner", ""), null, null));
        if (rows.length() == 0) throw new IOException("Profile not found. Was schema.sql run?");
        JSONObject me = rows.getJSONObject(0);
        s.set("local.status", me.getString("status"));
        s.set("local.name", me.optString("full_name"));
        s.set("local.admin", me.getBoolean("is_admin") ? "1" : "0");
        return me.getString("status");
    }

    /** Downloads the shared library and settings, then merges user data both ways. */
    String sync() throws IOException, JSONException {
        String status = refreshStatus();
        if (!status.equals("approved")) return "Account is " + status + ". Sync needs approval.";
        Store s = new Store(context);

        StringBuilder lines = new StringBuilder();
        for (int from = 0; ; from += 1000) {
            JSONArray rows = new JSONArray(call("GET",
                    "/rest/v1/content?select=*&published=is.true&order=id&limit=1000&offset=" + from, null, null));
            for (int n = 0; n < rows.length(); n++) lines.append(line(rows.getJSONObject(n))).append('\n');
            if (rows.length() < 1000) break;
        }
        s.saveLibrary(lines.toString());

        JSONArray settings = new JSONArray(call("GET", "/rest/v1/app_settings?select=*", null, null));
        for (int n = 0; n < settings.length(); n++) {
            JSONObject row = settings.getJSONObject(n);
            s.set(row.getString("key"), row.getString("value"));
        }

        String owner = s.string("local.owner", "");
        JSONArray mine = new JSONArray(call("GET", "/rest/v1/user_data?select=data&user_id=eq." + owner, null, null));
        String remote = mine.length() == 0 ? "" : mine.getJSONObject(0).getString("data");
        String merged = Sync.merge(s.export(), remote);
        s.apply(merged);
        JSONObject row = new JSONObject().put("user_id", owner).put("data", merged);
        call("POST", "/rest/v1/user_data", row.toString(), "resolution=merge-duplicates");
        s.set("local.synced", String.valueOf(System.currentTimeMillis()));
        return "Synced";
    }

    static String line(JSONObject r) throws JSONException {
        StringBuilder s = new StringBuilder(r.getString("id") + "~" + r.getString("category")
                + "~" + r.getInt("level"));
        for (String f : new String[] {"title", "kind", "main", "second", "third", "example"}) {
            s.append('~').append(Core.clean(r.getString(f)));
        }
        return s.toString();
    }

    /** Syncs first, so nothing is lost. If that fails, the user stays signed in. */
    void signOut() throws IOException, JSONException {
        Store s = new Store(context);
        if (!s.guest()) sync();
        boolean approved = !s.guest();
        session.edit().clear().apply();
        if (approved) s.wipeUser();
        else {
            s.set("local.status", "");
            s.set("local.name", "");
            s.set("local.admin", "0");
        }
    }

    /** A signed-in request. Renews an expired login once. */
    String call(String method, String path, String body, String prefer) throws IOException, JSONException {
        try {
            return send(method, path, body, session.getString("access", null), prefer);
        } catch (Expired e) {
            JSONObject b = new JSONObject().put("refresh_token", session.getString("refresh", ""));
            keep(new JSONObject(send("POST", "/auth/v1/token?grant_type=refresh_token", b.toString(), null, null)));
            return send(method, path, body, session.getString("access", null), prefer);
        }
    }

    private static final class Expired extends IOException {
        Expired() { super("Please sign in again"); }
    }

    private String send(String method, String path, String body, String token, String prefer) throws IOException {
        if (!configured()) throw new IOException("Accounts are not set up yet. See README.");
        HttpURLConnection c = (HttpURLConnection) new URL(url + path).openConnection();
        try {
            c.setRequestMethod(method);
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setRequestProperty("apikey", key);
            if (token != null) c.setRequestProperty("Authorization", "Bearer " + token);
            if (prefer != null) c.setRequestProperty("Prefer", prefer);
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                try (OutputStream out = c.getOutputStream()) {
                    out.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = c.getResponseCode();
            if (code == 401 && token != null) throw new Expired();
            String text = readAll(code < 400 ? c.getInputStream() : c.getErrorStream());
            if (code >= 400) throw new IOException("Server said " + code + ": " + text);
            return text;
        } finally {
            c.disconnect();
        }
    }

    private static String readAll(InputStream in) throws IOException {
        if (in == null) return "";
        try (InputStream stream = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = stream.read(buffer)) != -1; ) out.write(buffer, 0, n);
            return out.toString("UTF-8");
        }
    }
}
