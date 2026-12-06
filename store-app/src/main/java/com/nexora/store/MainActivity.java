package com.nexora.store;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.AsyncTask;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {
    private static final String API = "https://nexorano.xo.je/api/";
    private static final String PREFS = "nexora_store_session";
    private LinearLayout root;
    private EditText emailField;
    private EditText passwordField;
    private Button signInButton;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        String token = getSharedPreferences(PREFS, MODE_PRIVATE).getString("token", null);
        if (token != null && token.length() > 0) new ApiTask("profile", null, null).execute();
        else showLogin();
    }

    private void base(String title, String subtitle) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 28, 24, 22);
        root.setBackgroundColor(0xfff4f4f4);
        scroll.addView(root);

        TextView brand = new TextView(this);
        brand.setText("NEXORA");
        brand.setTextColor(0xff1976d2);
        brand.setTextSize(25);
        brand.setGravity(Gravity.CENTER);
        brand.setPadding(0, 8, 0, 5);
        root.addView(brand, new LinearLayout.LayoutParams(-1, -2));

        TextView product = new TextView(this);
        product.setText("STORE");
        product.setTextColor(0xff666666);
        product.setTextSize(12);
        product.setGravity(Gravity.CENTER);
        product.setPadding(0, 0, 0, 28);
        root.addView(product, new LinearLayout.LayoutParams(-1, -2));

        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextColor(0xff222222);
        heading.setTextSize(22);
        root.addView(heading, new LinearLayout.LayoutParams(-1, -2));

        TextView detail = new TextView(this);
        detail.setText(subtitle);
        detail.setTextColor(0xff666666);
        detail.setTextSize(14);
        detail.setPadding(0, 8, 0, 20);
        root.addView(detail, new LinearLayout.LayoutParams(-1, -2));
        setContentView(scroll);
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setPadding(0, 9, 0, 7);
        root.addView(view, new LinearLayout.LayoutParams(-1, -2));
        return view;
    }

    private EditText field(String hint, int inputType) {
        EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setHint(hint);
        edit.setTextSize(16);
        edit.setInputType(inputType);
        root.addView(edit, new LinearLayout.LayoutParams(-1, -2));
        return edit;
    }

    private Button button(String label, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(listener);
        return b;
    }

    private void showLogin() {
        base("Sign in", "Sign in with your Nexora ID to continue.");
        text("Email", 14, 0xff333333);
        emailField = field("Email address", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        text("Password", 14, 0xff333333);
        passwordField = field("Password", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        signInButton = button("Sign in", new View.OnClickListener() {
            @Override public void onClick(View v) {
                String email = emailField.getText().toString().trim();
                String password = passwordField.getText().toString();
                if (email.length() == 0 || password.length() == 0) {
                    alert("Enter your email and password.");
                    return;
                }
                signInButton.setEnabled(false);
                new ApiTask("login", email, password).execute();
            }
        });
        root.addView(signInButton, new LinearLayout.LayoutParams(-1, -2));

        TextView forgot = text("Forgot password?", 14, 0xff1976d2);
        forgot.setGravity(Gravity.RIGHT);
        forgot.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showForgotPassword(); }
        });
    }

    private void showForgotPassword() {
        base("Forgot password?", "Enter the email address linked to your Nexora ID.");
        final EditText resetEmail = field("Email address", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        root.addView(button("Send recovery link", new View.OnClickListener() {
            @Override public void onClick(View v) {
                String email = resetEmail.getText().toString().trim();
                if (email.length() == 0 || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    alert("Enter a valid email address.");
                    return;
                }
                new ApiTask("forgot", email, null).execute();
            }
        }), new LinearLayout.LayoutParams(-1, -2));
        root.addView(button("Back to sign in", new View.OnClickListener() {
            @Override public void onClick(View v) { showLogin(); }
        }), new LinearLayout.LayoutParams(-1, -2));
    }

    private void showStoreHome(JSONObject user) {
        String display = user.optString("first_name", "");
        base("Welcome to Nexora Store", display.length() == 0 ? "You are signed in to Nexora ID." : "Hello, " + display + ".");
        text("Your account", 16, 0xff222222);
        text("@" + user.optString("username", ""), 14, 0xff666666);
        text(user.optString("email", ""), 14, 0xff666666);
        text("Your app catalog will appear here.", 14, 0xff666666);
        root.addView(button("Sign out", new View.OnClickListener() {
            @Override public void onClick(View v) { new ApiTask("logout", null, null).execute(); }
        }), new LinearLayout.LayoutParams(-1, -2));
    }

    private void alert(String message) {
        new AlertDialog.Builder(this).setTitle("Nexora Store").setMessage(message).setPositiveButton("OK", null).show();
    }

    private class ApiTask extends AsyncTask<Void, Void, String> {
        private String action;
        private String email;
        private String password;
        private int status = 0;

        ApiTask(String action, String email, String password) {
            this.action = action;
            this.email = email;
            this.password = password;
        }

        @Override protected String doInBackground(Void... params) {
            HttpURLConnection connection = null;
            try {
                String endpoint;
                if ("login".equals(action)) endpoint = "login.php";
                else if ("profile".equals(action)) endpoint = "profile.php";
                else if ("logout".equals(action)) endpoint = "logout.php";
                else endpoint = "password-reset-request.php";

                URL url = new URL(API + endpoint);
                connection = (HttpURLConnection) url.openConnection();
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(20000);
                connection.setRequestProperty("Accept", "application/json");

                if ("profile".equals(action)) {
                    connection.setRequestMethod("GET");
                    String token = getSharedPreferences(PREFS, MODE_PRIVATE).getString("token", "");
                    connection.setRequestProperty("Authorization", "Bearer " + token);
                } else {
                    connection.setRequestMethod("POST");
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                    JSONObject body = new JSONObject();
                    if ("login".equals(action)) {
                        body.put("email", email);
                        body.put("password", password);
                        body.put("app_name", "nexora_store");
                    } else if ("forgot".equals(action)) {
                        body.put("email", email);
                        body.put("app_name", "nexora_id");
                    } else {
                        String token = getSharedPreferences(PREFS, MODE_PRIVATE).getString("token", "");
                        connection.setRequestProperty("Authorization", "Bearer " + token);
                    }
                    if (!"logout".equals(action)) {
                        OutputStream out = connection.getOutputStream();
                        out.write(body.toString().getBytes("UTF-8"));
                        out.close();
                    }
                }

                status = connection.getResponseCode();
                InputStream stream = status >= 200 && status < 400 ? connection.getInputStream() : connection.getErrorStream();
                if (stream == null) return "{\"ok\":false,\"message\":\"Empty server response\"}";
                BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
                StringBuilder result = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) result.append(line);
                reader.close();
                return result.toString();
            } catch (Exception e) {
                return "{\"ok\":false,\"message\":\"Network error. Check your connection and server TLS support.\"}";
            } finally {
                if (connection != null) connection.disconnect();
            }
        }

        @Override protected void onPostExecute(String result) {
            try {
                JSONObject json = new JSONObject(result);
                boolean ok = status >= 200 && status < 300 && json.optBoolean("ok");
                if ("logout".equals(action)) {
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().remove("token").commit();
                    showLogin();
                    return;
                }
                if ("forgot".equals(action)) {
                    if (ok) alert("If an account exists for this email, a recovery link will be sent.");
                    else alert(json.optString("message", "Password recovery is not available yet."));
                    showLogin();
                    return;
                }
                if (ok) {
                    JSONObject data = json.optJSONObject("data");
                    if (data == null) data = new JSONObject();
                    if ("login".equals(action)) {
                        String token = data.optString("access_token", "");
                        if (token.length() > 0) getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("token", token).commit();
                    }
                    JSONObject user = data.optJSONObject("user");
                    if (user == null) user = new JSONObject();
                    showStoreHome(user);
                } else {
                    alert(json.optString("message", "Sign in failed. Check your details."));
                    if (signInButton != null) signInButton.setEnabled(true);
                    if ("profile".equals(action)) {
                        getSharedPreferences(PREFS, MODE_PRIVATE).edit().remove("token").commit();
                        showLogin();
                    }
                }
            } catch (Exception e) {
                alert("Could not read the server response (HTTP " + status + ").");
                if (signInButton != null) signInButton.setEnabled(true);
                if ("profile".equals(action)) showLogin();
            }
        }
    }
}
