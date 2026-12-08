package com.nexora.store;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.ArrayList;
import java.security.Security;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.jsse.provider.BouncyCastleJsseProvider;

public class MainActivity extends Activity {
    private static final String API = "https://nexorano.xo.je/api/";
    private static final int GREEN = 0xff689f38, DARK = 0xff33691e, BG = 0xfff4f6f4, INK = 0xff263238;
    private LinearLayout page, list;
    private EditText searchBox;
    private JSONArray apps = new JSONArray(), categories = new JSONArray();
    private String currentCategory = "";
    private JSONObject selected;
    private ProgressDialog progress;
    private String pendingDownloadId;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        showHome();
        loadCategories();
        loadApps("");
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(radius);
        return d;
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setPadding(10, 7, 10, 7);
        return t;
    }

    private Button makeButton(String value, View.OnClickListener click) {
        Button b = new Button(this); b.setText(value); b.setTextColor(Color.WHITE);
        b.setTextSize(14); b.setBackgroundDrawable(shape(GREEN, 8));
        b.setPadding(14, 5, 14, 5); b.setOnClickListener(click);
        return b;
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;
    }

    private LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL); return l;
    }

    private void shell(String title, boolean home) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        page = vertical(); page.setBackgroundColor(BG);
        LinearLayout header = horizontal(); header.setBackgroundColor(GREEN); header.setPadding(12, 12, 12, 12);
        TextView brand = new TextView(this); brand.setText("NEXORA"); brand.setTextColor(Color.WHITE);
        brand.setTextSize(22); brand.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView store = new TextView(this); store.setText("STORE"); store.setTextColor(0xffe8f5e9);
        store.setTextSize(12); store.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(store);
        page.addView(header);
        if (!home) {
            TextView back = label("‹  بازگشت", 16, DARK, true);
            back.setGravity(Gravity.RIGHT); back.setBackgroundColor(Color.WHITE);
            back.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ showHome(); }});
            page.addView(back);
        }
        if (title != null && title.length() > 0) {
            TextView heading = label(title, 19, INK, true);
            heading.setPadding(16, 16, 16, 12); page.addView(heading);
        }
        scroll.addView(page);
        setContentView(scroll);
    }

    private void showHome() {
        shell("", true);
        LinearLayout searchRow = horizontal(); searchRow.setPadding(12, 12, 12, 8);
        searchBox = new EditText(this); searchBox.setSingleLine(true); searchBox.setTextSize(15);
        searchBox.setHint("جست‌وجوی برنامه‌ها و بازی‌ها");
        searchBox.setBackgroundDrawable(shape(Color.WHITE, 8));
        searchBox.setPadding(12, 8, 12, 8);
        searchRow.addView(searchBox, new LinearLayout.LayoutParams(0, 48, 1));
        Button go = makeButton("جست‌وجو", new View.OnClickListener(){ public void onClick(View v){
            String q=searchBox.getText().toString().trim(); currentCategory = ""; hideKeyboard(); loadApps(q);
        }});
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-2, 48); gp.leftMargin = 8; searchRow.addView(go, gp);
        page.addView(searchRow);
        TextView section = label("دسته‌بندی‌ها", 16, INK, true); page.addView(section);
        HorizontalScrollView catsScroll = new HorizontalScrollView(this);
        LinearLayout cats = horizontal(); cats.setPadding(8, 0, 8, 8); cats.setId(1001);
        catsScroll.addView(cats); page.addView(catsScroll);
        TextView all = chip("همه", "");
        cats.addView(all);
        for (int i=0;i<categories.length();i++) {
            JSONObject c = categories.optJSONObject(i); if(c==null) continue;
            final String id = c.optString("id", c.optString("slug", ""));
            String name = c.optString("name", c.optString("title", ""));
            if(name.length()>0) cats.addView(chip(name,id));
        }
        TextView featured = label("برنامه‌های منتشرشده", 18, INK, true);
        featured.setPadding(16, 10, 16, 8); page.addView(featured);
        list = vertical(); list.setPadding(10, 0, 10, 18); page.addView(list);
        if (apps.length() == 0) showLoading();
        else renderApps();
    }

    private TextView chip(String title, final String id) {
        TextView t = label(title, 13, id.equals(currentCategory)?Color.WHITE:DARK, true);
        t.setGravity(Gravity.CENTER); t.setPadding(16, 9, 16, 9);
        t.setBackgroundDrawable(shape(id.equals(currentCategory)?GREEN:Color.WHITE, 22));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); p.setMargins(4,4,4,4); t.setLayoutParams(p);
        t.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            currentCategory=id; showHome(); loadApps("");
        }});
        return t;
    }

    private void showLoading() {
        if (list == null) return;
        list.removeAllViews();
        TextView t = label("در حال دریافت فهرست برنامه‌ها…", 15, 0xff777777, false);
        t.setGravity(Gravity.CENTER); list.addView(t);
    }

    private void loadCategories() { new RequestTask("categories", "").execute(); }
    private void loadApps(String q) {
        showLoading();
        String query = "list";
        try {
            if (q != null && q.length()>0) query += "?q=" + URLEncoder.encode(q,"UTF-8");
            else if (currentCategory.length()>0) query += "?category=" + URLEncoder.encode(currentCategory,"UTF-8");
        } catch(Exception ignored) {}
        new RequestTask(query, "").execute();
    }

    private JSONArray extractArray(JSONObject root, String... keys) {
        JSONObject data = root.optJSONObject("data");
        JSONArray a = null;
        for (String k:keys) {
            if (a==null) a=root.optJSONArray(k);
            if (a==null && data!=null) a=data.optJSONArray(k);
        }
        if (a==null && data!=null && "apps".equals(keys[0])) a=data.optJSONArray("items");
        return a==null?new JSONArray():a;
    }

    private void renderApps() {
        if (list==null) return;
        list.removeAllViews();
        if (apps.length()==0) {
            TextView empty=label("فعلاً برنامه‌ای برای نمایش وجود ندارد.",15,0xff777777,false);
            empty.setGravity(Gravity.CENTER); empty.setPadding(12,35,12,35); list.addView(empty); return;
        }
        for(int i=0;i<apps.length();i++) {
            final JSONObject app=apps.optJSONObject(i); if(app==null) continue;
            LinearLayout card=horizontal(); card.setBackgroundDrawable(shape(Color.WHITE,10));
            card.setPadding(8,8,8,8);
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2); cp.setMargins(0,5,0,5);
            list.addView(card,cp);
            FrameLayout iconFrame=new FrameLayout(this); iconFrame.setBackgroundDrawable(shape(GREEN,12));
            TextView iconFallback=label(initial(app.optString("name","N")),24,Color.WHITE,true); iconFallback.setGravity(Gravity.CENTER);
            iconFrame.addView(iconFallback,new FrameLayout.LayoutParams(-1,-1));
            ImageView iconImage=new ImageView(this); iconImage.setScaleType(ImageView.ScaleType.CENTER_CROP); iconImage.setVisibility(View.GONE);
            iconFrame.addView(iconImage,new FrameLayout.LayoutParams(-1,-1));
            card.addView(iconFrame,new LinearLayout.LayoutParams(58,58));
            String logo=app.optString("logo_path",""); if(logo.length()>0) loadImage(logo,iconImage,iconFallback);
            LinearLayout info=vertical(); info.setPadding(10,0,5,0);
            card.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            TextView name=label(app.optString("name","برنامه"),16,INK,true); info.addView(name);
            String cat=app.optString("category_name","برنامه");
            info.addView(label(cat+"  •  نسخه "+app.optString("version_name","-"),12,0xff777777,false));
            info.addView(label(app.optString("description",""),12,0xff666666,false));
            TextView open=label("مشاهده  ›",13,GREEN,true); open.setGravity(Gravity.CENTER);
            card.addView(open,new LinearLayout.LayoutParams(-2,-1));
            View.OnClickListener click=new View.OnClickListener(){public void onClick(View v){openDetail(app);}};
            card.setOnClickListener(click); name.setOnClickListener(click); open.setOnClickListener(click); iconFrame.setOnClickListener(click);
        }
    }


    private void configureLegacyTls(HttpsURLConnection connection) {
        try {
            if (Security.getProvider("BC") == null) Security.addProvider(new BouncyCastleProvider());
            if (Security.getProvider("BCJSSE") == null) Security.addProvider(new BouncyCastleJsseProvider());
            TrustManagerFactory tmf=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init((java.security.KeyStore)null);
            SSLContext context=SSLContext.getInstance("TLS","BCJSSE");
            context.init(null,tmf.getTrustManagers(),new java.security.SecureRandom());
            connection.setSSLSocketFactory(context.getSocketFactory());
        } catch(Throwable ignored) { /* retain the platform's verified TLS implementation as fallback */ }
    }

    private String mediaUrl(String path) {
        if(path.startsWith("http://") || path.startsWith("https://")) return path;
        if(path.startsWith("/")) return "https://nexorano.xo.je"+path;
        if(path.startsWith("api/")) return "https://nexorano.xo.je/"+path;
        if(path.contains("media.php?")) return "https://nexorano.xo.je/"+path;
        return API+"media.php?file="+encode(path);
    }

    private void loadImage(String path, final ImageView target, final TextView fallback) {
        new AsyncTask<String,Void,Bitmap>() {
            @Override protected Bitmap doInBackground(String... values) {
                InputStream in=null; HttpURLConnection c=null;
                try { c=(HttpURLConnection)new URL(mediaUrl(values[0])).openConnection(); if(c instanceof HttpsURLConnection) configureLegacyTls((HttpsURLConnection)c); c.setConnectTimeout(12000); c.setReadTimeout(15000); c.setRequestProperty("Accept","image/*"); if(c.getResponseCode()!=200)return null; in=c.getInputStream(); return BitmapFactory.decodeStream(in); }
                catch(Exception e){return null;}
                finally {try{if(in!=null)in.close();}catch(Exception e){} if(c!=null)c.disconnect();}
            }
            @Override protected void onPostExecute(Bitmap bitmap) {
                if(bitmap!=null){target.setImageBitmap(bitmap);target.setVisibility(View.VISIBLE);if(fallback!=null)fallback.setVisibility(View.GONE);}
            }
        }.execute(path);
    }

    private String initial(String s) { return s==null||s.length()==0?"N":s.substring(0,1).toUpperCase(); }
    private void hideKeyboard() {
        try { ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(searchBox.getWindowToken(),0); } catch(Exception ignored){}
    }

    private void openDetail(JSONObject app) {
        selected=app;
        String id=app.optString("id","");
        new RequestTask("detail?id="+encode(id), id).execute();
        showDetail(app);
    }

    private void showDetail(JSONObject app) {
        shell(app.optString("name","جزئیات برنامه"),false);
        LinearLayout hero=horizontal(); hero.setPadding(16,4,16,12); page.addView(hero);
        FrameLayout detailIcon=new FrameLayout(this); detailIcon.setBackgroundDrawable(shape(GREEN,14));
        TextView detailFallback=label(initial(app.optString("name","N")),32,Color.WHITE,true); detailFallback.setGravity(Gravity.CENTER);
        detailIcon.addView(detailFallback,new FrameLayout.LayoutParams(-1,-1));
        ImageView detailImage=new ImageView(this); detailImage.setScaleType(ImageView.ScaleType.CENTER_CROP); detailImage.setVisibility(View.GONE);
        detailIcon.addView(detailImage,new FrameLayout.LayoutParams(-1,-1));
        hero.addView(detailIcon,new LinearLayout.LayoutParams(82,82));
        String detailLogo=app.optString("logo_path",""); if(detailLogo.length()>0) loadImage(detailLogo,detailImage,detailFallback);
        LinearLayout meta=vertical(); meta.setPadding(12,0,0,0); hero.addView(meta);
        meta.addView(label(app.optString("name",""),19,INK,true));
        meta.addView(label(app.optString("category_name",""),13,0xff777777,false));
        meta.addView(label("نسخه "+app.optString("version_name","-"),13,0xff777777,false));
        String size=app.optString("file_size","");
        if(size.length()>0) meta.addView(label("حجم: "+size,12,0xff777777,false));
        Button download=makeButton("دانلود و نصب",new View.OnClickListener(){public void onClick(View v){beginDownload(selected);}});
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,50); bp.setMargins(16,4,16,14); page.addView(download,bp);
        page.addView(label("درباره این برنامه",16,INK,true));
        TextView desc=label(app.optString("description","توضیحی ثبت نشده است."),14,0xff555555,false);
        desc.setPadding(16,6,16,18); page.addView(desc);
        page.addView(label("حداقل نسخه اندروید: "+app.optString("min_android","نامشخص"),13,0xff777777,false));
        String changelog=app.optString("changelog",""); if(changelog.length()>0) { page.addView(label("تغییرات نسخه",16,INK,true)); page.addView(label(changelog,13,0xff666666,false)); }
        JSONArray shots=app.optJSONArray("screenshots");
        if(shots!=null && shots.length()>0) {
            page.addView(label("تصاویر برنامه",16,INK,true));
            for(int i=0;i<shots.length();i++) {
                Object shot=shots.opt(i);
                if(shot instanceof JSONObject) {
                    JSONObject so=(JSONObject)shot;
                    String path=so.optString("path",so.optString("url",so.optString("file","")));
                    if(path.length()>0) { ImageView shotImage=new ImageView(this); shotImage.setScaleType(ImageView.ScaleType.CENTER_CROP); shotImage.setBackgroundDrawable(shape(0xffe0e0e0,8)); LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(250,150); sp.setMargins(10,6,10,12); page.addView(shotImage,sp); loadImage(path,shotImage,null); }
                } else if(shot instanceof String) { String path=(String)shot; if(path.length()>0) { ImageView shotView=new ImageView(this); shotView.setScaleType(ImageView.ScaleType.CENTER_CROP); shotView.setBackgroundDrawable(shape(0xffe0e0e0,8)); LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(250,150); sp.setMargins(10,6,10,12); page.addView(shotView,sp); loadImage(path,shotView,null); } }
            }
        }
    }

    private String encode(String s) { try{return URLEncoder.encode(s,"UTF-8");}catch(Exception e){return s;} }

    private void beginDownload(JSONObject app) {
        if(app==null) return;
        if(!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())) { alert("حافظه ذخیره‌سازی در دسترس نیست."); return; }
        if(Build.VERSION.SDK_INT>=23 && !hasStoragePermission()) {
            pendingDownloadId=app.optString("id","");
            askStoragePermission(); return;
        }
        new DownloadTask(app).execute();
    }

    private boolean hasStoragePermission() {
        try { Object result=Activity.class.getMethod("checkSelfPermission",String.class).invoke(this,Manifest.permission.WRITE_EXTERNAL_STORAGE); return ((Integer)result).intValue()==PackageManager.PERMISSION_GRANTED; }
        catch(Exception e) { return true; }
    }
    private void askStoragePermission() {
        try { Activity.class.getMethod("requestPermissions",String[].class,int.class).invoke(this,new Object[]{new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},Integer.valueOf(77)}); }
        catch(Exception e) { alert("اجازه دسترسی به حافظه را از تنظیمات برنامه فعال کن."); }
    }

    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(requestCode,permissions,results);
        if(requestCode==77 && results.length>0 && results[0]==PackageManager.PERMISSION_GRANTED) {
            if(selected!=null) new DownloadTask(selected).execute();
        } else if(requestCode==77) alert("برای ذخیره فایل APK باید اجازه دسترسی به حافظه را بدهی.");
    }

    private class DownloadTask extends AsyncTask<Void,Integer,File> {
        private JSONObject app; private String error="";
        DownloadTask(JSONObject a){app=a;}
        @Override protected void onPreExecute(){
            progress=new ProgressDialog(MainActivity.this); progress.setTitle("دانلود برنامه");
            progress.setMessage("در حال اتصال به سرور…"); progress.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
            progress.setIndeterminate(false); progress.setMax(100); progress.setCancelable(false); progress.show();
        }
        @Override protected File doInBackground(Void... v) {
            HttpURLConnection c=null; InputStream in=null; FileOutputStream out=null;
            try {
                String id=app.optString("id","");
                String url=API+"download.php?id="+encode(id);
                c=(HttpURLConnection)new URL(url).openConnection(); if(c instanceof HttpsURLConnection) configureLegacyTls((HttpsURLConnection)c); c.setConnectTimeout(25000); c.setReadTimeout(60000);
                c.setRequestProperty("Accept","application/vnd.android.package-archive, application/octet-stream"); c.setRequestProperty("X-Nexora-Client","android-store");
                int code=c.getResponseCode();
                if(code<200||code>=300) { error="سرور فایل نصب را ارائه نکرد (HTTP "+code+"). مسیر دانلود API باید روی سایت فعال شود."; return null; }
                long total=c.getContentLength(); in=new BufferedInputStream(c.getInputStream());
                File dir=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"NexoraStore");
                if(!dir.exists()&&!dir.mkdirs()) {error="ساخت پوشه دانلود ممکن نشد.";return null;}
                String safe=app.optString("name","app").replaceAll("[^A-Za-z0-9._-]","_");
                File file=new File(dir,safe+"-"+id+".apk"); out=new FileOutputStream(file);
                byte[] buffer=new byte[8192]; int n; long done=0;
                while((n=in.read(buffer))!=-1) {
                    out.write(buffer,0,n); done+=n;
                    if(total>0) publishProgress((int)(done*100/total));
                }
                out.flush();
                if(file.length()<1024) {file.delete();error="فایل دریافتی معتبر نیست.";return null;}
                return file;
            } catch(Exception e) {error="خطا در دانلود: "+e.getMessage();return null;}
            finally {try{if(in!=null)in.close();}catch(Exception e){} try{if(out!=null)out.close();}catch(Exception e){} if(c!=null)c.disconnect();}
        }
        @Override protected void onProgressUpdate(Integer... p){if(progress!=null)progress.setProgress(p[0]);}
        @Override protected void onPostExecute(File file){
            if(progress!=null)progress.dismiss();
            if(file==null){alert(error.length()==0?"دانلود انجام نشد.":error);return;}
            new AlertDialog.Builder(MainActivity.this).setTitle("دانلود کامل شد")
                .setMessage("فایل آماده نصب است. برای نصب، تأیید اندروید را انجام بده.")
                .setNegativeButton("بعداً",null).setPositiveButton("نصب", (d,w)->install(file)).show();
        }
    }

    private void install(File file) {
        try {
            Intent i=new Intent(Intent.ACTION_VIEW);
            Uri apkUri=Uri.parse("content://com.nexora.store.apkprovider/"+Uri.encode(file.getName()));
            i.setDataAndType(apkUri,"application/vnd.android.package-archive");
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } catch(Exception e) { alert("باز کردن نصب‌کننده اندروید ممکن نشد: "+e.getMessage()); }
    }

    private void alert(String s) { new AlertDialog.Builder(this).setTitle("Nexora Store").setMessage(s).setPositiveButton("باشه",null).show(); }

    private class RequestTask extends AsyncTask<Void,Void,String> {
        private String action, extra; private int status;
        RequestTask(String a,String e){action=a;extra=e;}
        @Override protected String doInBackground(Void...v) {
            HttpURLConnection c=null;
            try {
                String url=API+"store-public.php";
                if("categories".equals(action)) url+="?action=categories";
                else if(action.startsWith("detail?")) url+="?action=detail&id="+action.substring(action.indexOf("id=")+3);
                else if(action.startsWith("list?")) url+="?"+action.substring(5);
                c=(HttpURLConnection)new URL(url).openConnection(); if(c instanceof HttpsURLConnection) configureLegacyTls((HttpsURLConnection)c); c.setConnectTimeout(20000); c.setReadTimeout(25000);
                c.setRequestProperty("Accept","application/json"); status=c.getResponseCode();
                InputStream stream=status>=200&&status<300?c.getInputStream():c.getErrorStream();
                if(stream==null)return "{}";
                BufferedReader r=new BufferedReader(new InputStreamReader(stream,"UTF-8")); StringBuilder b=new StringBuilder(); String line;
                while((line=r.readLine())!=null)b.append(line); r.close(); return b.toString();
            } catch(Exception e){return "{}";}
            finally{if(c!=null)c.disconnect();}
        }
        @Override protected void onPostExecute(String result) {
            try {
                JSONObject json=new JSONObject(result);
                if("categories".equals(action)) {
                    categories=extractArray(json,"categories");
                    if(page!=null && list!=null) { showHome(); renderApps(); }
                    return;
                }
                if(action.startsWith("detail?")) {
                    JSONObject data=json.optJSONObject("data");
                    JSONObject detail=data==null?null:data.optJSONObject("app");
                    if(detail==null && data!=null) detail=data;
                    if(detail==null) detail=json.optJSONObject("app");
                    if(detail!=null) {selected=detail;showDetail(detail);}
                    return;
                }
                apps=extractArray(json,"apps");
                if(list!=null) renderApps();
            } catch(Exception e) {
                if(action.startsWith("list") && list!=null) {
                    list.removeAllViews(); TextView t=label("پاسخ سرور قابل خواندن نیست. لطفاً دوباره تلاش کن.",14,0xff777777,false);
                    t.setGravity(Gravity.CENTER); list.addView(t);
                }
            }
        }
    }
}
