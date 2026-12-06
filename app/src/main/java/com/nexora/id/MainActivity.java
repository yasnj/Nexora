package com.nexora.id;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.AsyncTask;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.Security;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.jsse.provider.BouncyCastleJsseProvider;

public class MainActivity extends Activity {
    private static final String API = "https://nexorano.xo.je/api/";
    private static final String PREFS = "nexora_session";
    private LinearLayout root;
    private EditText firstName, lastName, username, email, password, confirmPassword;
    private int step = 0;
    private String savedFirst, savedLast, savedUsername, savedEmail, savedPassword;
    private Button nextButton;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        String token = getPreferences(0).getString("token", null);
        if (token != null) new ApiTask("profile", null, null).execute();
        else showWelcome();
    }

    private void base(String heading, String detail) {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(22, 24, 22, 18);
        root.setBackgroundColor(0xfff4f4f4);
        TextView brand = new TextView(this);
        brand.setText("NEXORA ID");
        brand.setTextColor(0xff558b2f);
        brand.setTextSize(17);
        brand.setGravity(Gravity.CENTER);
        brand.setPadding(0, 8, 0, 22);
        root.addView(brand, new LinearLayout.LayoutParams(-1, -2));
        TextView title = new TextView(this);
        title.setText(heading);
        title.setTextColor(0xff222222);
        title.setTextSize(22);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));
        TextView subtitle = new TextView(this);
        subtitle.setText(detail);
        subtitle.setTextColor(0xff555555);
        subtitle.setTextSize(15);
        subtitle.setPadding(0, 8, 0, 18);
        root.addView(subtitle, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
    }

    private TextView text(String value) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextColor(0xff333333);
        v.setTextSize(15);
        v.setPadding(0, 9, 0, 5);
        root.addView(v, new LinearLayout.LayoutParams(-1, -2));
        return v;
    }

    private EditText field(String hint, int inputType) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setTextSize(16);
        e.setInputType(inputType);
        root.addView(e, new LinearLayout.LayoutParams(-1, -2));
        return e;
    }

    private Button button(String label, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(click);
        return b;
    }

    private void showWelcome() {
        base("Welcome to Nexora ID", "One account for Nexora services.");
        root.addView(button("Create account", new View.OnClickListener() {
            @Override public void onClick(View v) { step = 0; showStep(); }
        }));
        root.addView(button("Sign in", new View.OnClickListener() {
            @Override public void onClick(View v) { showLogin(); }
        }));
    }

    private void showStep() {
        String[] headings = {"Your name", "Choose a username", "Email address", "Create a password", "Profile picture", "Review your account"};
        String[] details = {
            "Enter your first and last name.",
            "Choose a unique username. Use 3 to 32 letters, numbers or underscores.",
            "Enter the email address for your account.",
            "Your password must contain at least 10 characters.",
            "A default profile picture will be used for now. You can change it later.",
            "Review your information before creating your Nexora ID."
        };
        base(headings[step], details[step]);
        text("Step " + (step + 1) + " of 6");
        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(6);
        progress.setProgress(step + 1);
        root.addView(progress, new LinearLayout.LayoutParams(-1, 8));
        if (step == 0) {
            firstName = field("First name", 1);
            lastName = field("Last name", 1);
            if (savedFirst != null) firstName.setText(savedFirst);
            if (savedLast != null) lastName.setText(savedLast);
        } else if (step == 1) {
            username = field("Username", 1);
            if (savedUsername != null) username.setText(savedUsername);
        } else if (step == 2) {
            email = field("Email address", 33);
            if (savedEmail != null) email.setText(savedEmail);
        } else if (step == 3) {
            password = field("Password (10 characters minimum)", 129);
            confirmPassword = field("Confirm password", 129);
            if (savedPassword != null) {
                password.setText(savedPassword);
                confirmPassword.setText(savedPassword);
            }
        } else if (step == 4) {
            text("Default avatar selected.");
        } else {
            text("Name: " + safe(savedFirst) + " " + safe(savedLast));
            text("Username: " + safe(savedUsername));
            text("Email: " + safe(savedEmail));
            text("Profile picture: Default avatar");
        }
        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        Button back = button("Back", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (step == 0) showWelcome(); else { step--; showStep(); }
            }
        });
        nextButton = button(step == 5 ? "Create account" : "Next", new View.OnClickListener() {
            @Override public void onClick(View v) { advance(); }
        });
        buttons.addView(back, new LinearLayout.LayoutParams(0, -2, 1));
        buttons.addView(nextButton, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = 24;
        root.addView(buttons, bp);
    }

    private String safe(String value) { return value == null ? "" : value; }

    private void advance() {
        if (step == 0) {
            savedFirst = firstName.getText().toString().trim();
            savedLast = lastName.getText().toString().trim();
            if (savedFirst.length() == 0 || savedLast.length() == 0) { alert("Enter both names."); return; }
        } else if (step == 1) {
            savedUsername = username.getText().toString().trim();
            if (!savedUsername.matches("[A-Za-z][A-Za-z0-9_]{2,31}")) { alert("Username must start with a letter and contain 3 to 32 letters, numbers or underscores."); return; }
        } else if (step == 2) {
            savedEmail = email.getText().toString().trim();
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(savedEmail).matches()) { alert("Enter a valid email address."); return; }
        } else if (step == 3) {
            savedPassword = password.getText().toString();
            if (savedPassword.length() < 10) { alert("Password must contain at least 10 characters."); return; }
            if (!savedPassword.equals(confirmPassword.getText().toString())) { alert("Passwords do not match."); return; }
        }
        if (step < 5) { step++; showStep(); }
        else {
            nextButton.setEnabled(false);
            new ApiTask("register", null, null).execute();
        }
    }

    private void showLogin() {
        base("Sign in", "Use your Nexora ID email and password.");
        final EditText loginEmail = field("Email address", 33);
        final EditText loginPassword = field("Password", 129);
        root.addView(button("Sign in", new View.OnClickListener() {
            @Override public void onClick(View v) {
                new ApiTask("login", loginEmail.getText().toString().trim(), loginPassword.getText().toString()).execute();
            }
        }));
        root.addView(button("Back", new View.OnClickListener() {
            @Override public void onClick(View v) { showWelcome(); }
        }));
    }

    private void showAccount(JSONObject user) {
        String name = user.optString("first_name", "") + " " + user.optString("last_name", "");
        base("Your Nexora ID", "You are signed in.");
        text(name.trim());
        text("@" + user.optString("username", ""));
        text(user.optString("email", ""));
        root.addView(button("Sign out", new View.OnClickListener() {
            @Override public void onClick(View v) { new ApiTask("logout", null, null).execute(); }
        }));
    }

    private void alert(String message) {
        new AlertDialog.Builder(this).setTitle("Nexora ID").setMessage(message).setPositiveButton("OK", null).show();
    }

    // Install an independent TLS 1.2-capable provider without disabling certificate checks.
    private void configureLegacyTls(HttpsURLConnection connection) throws Exception {
        try {
            if (Security.getProvider("BC") == null)
                Security.addProvider(new BouncyCastleProvider());
            if (Security.getProvider("BCJSSE") == null)
                Security.addProvider(new BouncyCastleJsseProvider());
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(
                TrustManagerFactory.getDefaultAlgorithm());
            tmf.init((java.security.KeyStore) null);
            SSLContext context = SSLContext.getInstance("TLS", "BCJSSE");
            context.init(null, tmf.getTrustManagers(), new java.security.SecureRandom());
            connection.setSSLSocketFactory(context.getSocketFactory());
        } catch (Throwable providerError) {
            // Keep the app alive if the optional provider is incompatible with this Android release.
            // The platform TLS stack remains the secure fallback.
        }
    }

    private class ApiTask extends AsyncTask<Void, Void, String> {
        private String action, loginMail, loginPass;
        private int status = 0;
        ApiTask(String action, String mail, String pass) { this.action = action; loginMail = mail; loginPass = pass; }

        @Override protected String doInBackground(Void... params) {
            HttpURLConnection connection = null;
            try {
                String endpoint = action.equals("register") ? "register.php" :
                    action.equals("login") ? "login.php" :
                    action.equals("profile") ? "profile.php" : "logout.php";
                URL url = new URL(API + endpoint);
                connection = (HttpURLConnection) url.openConnection();
                if (connection instanceof HttpsURLConnection)
                    configureLegacyTls((HttpsURLConnection) connection);
                connection.setRequestMethod(action.equals("profile") ? "GET" : "POST");
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(20000);
                if (action.equals("register") || action.equals("login") || action.equals("logout")) {
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                }
                String token = getPreferences(0).getString("token", null);
                if (token != null && (action.equals("profile") || action.equals("logout")))
                    connection.setRequestProperty("Authorization", "Bearer " + token);
                if (action.equals("register") || action.equals("login")) {
                    JSONObject body = new JSONObject();
                    if (action.equals("register")) {
                        body.put("first_name", savedFirst);
                        body.put("last_name", savedLast);
                        body.put("username", savedUsername);
                        body.put("email", savedEmail);
                        body.put("password", savedPassword);
                        body.put("app_name", "nexora_id");
                        body.put("device_name", "Android device");
                        body.put("platform", "Android");
                    } else {
                        body.put("email", loginMail);
                        body.put("password", loginPass);
                        body.put("app_name", "nexora_id");
                    }
                    OutputStream out = connection.getOutputStream();
                    out.write(body.toString().getBytes("UTF-8"));
                    out.close();
                }
                status = connection.getResponseCode();
                InputStream stream = status >= 200 && status < 400 ? connection.getInputStream() : connection.getErrorStream();
                BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
                StringBuilder result = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) result.append(line);
                reader.close();
                return result.toString();
            } catch (Throwable e) {
                String detail = e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage());
                Throwable cause = e.getCause();
                if (cause != null) detail += " | Cause: " + cause.getClass().getSimpleName() + ": " + String.valueOf(cause.getMessage());
                detail = detail.replace("\\", "/").replace("\"", "'").replace("\n", " ");
                return "{\"ok\":false,\"message\":\"Network error: " + detail + "\"}";
            } finally {
                if (connection != null) connection.disconnect();
            }
        }

        @Override protected void onPostExecute(String result) {
            try {
                JSONObject json = new JSONObject(result);
                if (action.equals("logout")) {
                    getPreferences(0).edit().remove("token").commit();
                    showWelcome();
                    return;
                }
                if (status >= 200 && status < 300 && json.optBoolean("ok")) {
                    JSONObject data = json.optJSONObject("data");
                    if (data == null) data = new JSONObject();
                    if (action.equals("profile")) {
                        JSONObject user = data.optJSONObject("user");
                        if (user == null) user = new JSONObject();
                        showAccount(user);
                    } else {
                        String token = data.optString("access_token", "");
                        if (token.length() > 0) getPreferences(0).edit().putString("token", token).commit();
                        JSONObject user = data.optJSONObject("user");
                        if (user == null) user = new JSONObject();
                        showAccount(user);
                    }
                } else {
                    String message = json.optString("message", "Request failed. Please try again.");
                    alert(message);
                    if (action.equals("register") && nextButton != null) nextButton.setEnabled(true);
                    else if (action.equals("profile")) {
                        getPreferences(0).edit().remove("token").commit();
                        showWelcome();
                    }
                }
            } catch (Exception e) {
                alert("Could not read the server response. HTTP " + status);
                if (action.equals("register") && nextButton != null) nextButton.setEnabled(true);
                if (action.equals("profile")) showWelcome();
            }
        }
    }
}
