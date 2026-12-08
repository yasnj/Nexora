package com.nexora.store;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.security.Security;
import java.util.ArrayList;
import java.util.Iterator;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.jsse.provider.BouncyCastleJsseProvider;

public class MainActivity extends Activity {
    private static final String API = "https://nexorano.xo.je/api/";
    private static final int GREEN=0xff388e3c, DARK=0xff1b5e20, BG=0xfff5f6f5, INK=0xff202124, MUTED=0xff6b7075;
    private LinearLayout root, content, appList;
    private EditText searchInput;
    private JSONArray apps=new JSONArray(), categories=new JSONArray();
    private String currentPage="home", currentCategory="", currentQuery="";
    private JSONObject selected, pendingPermissionApp;
    private ProgressDialog progress;
    private SharedPreferences prefs;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("nexora_store",MODE_PRIVATE);
        showHome();
        loadCategories();
        loadApps();
    }

    private GradientDrawable bg(int color,int radius) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(radius); return d;
    }
    private TextView text(String value,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL); t.setPadding(10,6,10,6);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }
    private Button button(String value,View.OnClickListener listener) {
        Button b=new Button(this); b.setText(value); b.setTextSize(13); b.setTextColor(Color.WHITE);
        b.setPadding(8,2,8,2); b.setBackgroundDrawable(bg(GREEN,6)); b.setOnClickListener(listener); return b;
    }
    private LinearLayout vertical() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout horizontal() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }

    private void buildShell(String title) {
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);
        root=vertical(); root.setBackgroundColor(BG);
        LinearLayout header=horizontal(); header.setPadding(8,7,8,7); header.setBackgroundColor(GREEN);
        LinearLayout brand=horizontal();
        TextView mark=text("N",21,GREEN,true); mark.setGravity(Gravity.CENTER); mark.setPadding(0,0,0,0);
        mark.setBackgroundDrawable(bg(Color.WHITE,8));
        brand.addView(mark,new LinearLayout.LayoutParams(38,38));
        TextView name=text("Nexora Store",17,Color.WHITE,true); name.setPadding(8,0,4,0);
        brand.addView(name);
        header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView search=text("⌕",27,Color.WHITE,true); search.setGravity(Gravity.CENTER); search.setPadding(8,0,8,0);
        TextView cats=text("دسته‌ها",12,Color.WHITE,true); cats.setGravity(Gravity.CENTER); cats.setPadding(7,8,7,8);
        TextView downloads=text("دانلودها",12,Color.WHITE,true); downloads.setGravity(Gravity.CENTER); downloads.setPadding(7,8,7,8);
        header.addView(search); header.addView(cats); header.addView(downloads);
        search.setOnClickListener(v->toggleSearch());
        cats.setOnClickListener(v->showCategories());
        downloads.setOnClickListener(v->{downloadCatalogLoaded=false;showDownloads();});
        root.addView(header);
        if(searchVisible) {
            LinearLayout sr=horizontal(); sr.setPadding(10,8,10,8); sr.setBackgroundColor(Color.WHITE);
            searchInput=new EditText(this); searchInput.setSingleLine(true); searchInput.setTextSize(15);
            searchInput.setHint("نام برنامه یا بازی را جست‌وجو کن");
            searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
            searchInput.setText(currentQuery);
            sr.addView(searchInput,new LinearLayout.LayoutParams(0,46,1));
            Button go=button("بگرد",v->submitSearch());
            sr.addView(go,new LinearLayout.LayoutParams(-2,44));
            searchInput.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_SEARCH){submitSearch();return true;}return false;});
            root.addView(sr);
        }
        if(title!=null&&!title.isEmpty()) {
            TextView heading=text(title,18,INK,true); heading.setPadding(14,15,14,9); root.addView(heading);
        }
        content=vertical(); root.addView(content);
        scroll.addView(root); setContentView(scroll);
    }
    private boolean searchVisible=false, downloadCatalogLoaded=false;
    private void toggleSearch() {
        searchVisible=!searchVisible;
        buildCurrentPage();
        if(searchVisible && searchInput!=null) {
            searchInput.requestFocus();
            searchInput.postDelayed(()->((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(searchInput,InputMethodManager.SHOW_IMPLICIT),150);
        }
    }
    private void submitSearch() {
        if(searchInput==null)return;
        currentQuery=searchInput.getText().toString().trim(); currentCategory="";
        hideKeyboard(); currentPage="home"; showHome(); loadApps();
    }
    private void hideKeyboard() {
        try { ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0); } catch(Exception ignored) {}
    }
    private void buildCurrentPage() {
        if("categories".equals(currentPage))showCategories();
        else if("downloads".equals(currentPage))showDownloads();
        else if("detail".equals(currentPage)&&selected!=null)showDetail(selected);
        else showHome();
    }

    private void showHome() {
        currentPage="home"; buildShell(currentCategory.isEmpty()?(currentQuery.isEmpty()?"برنامه‌ها و بازی‌ها":"نتایج جست‌وجو"):categoryName(currentCategory));
        LinearLayout actions=horizontal(); actions.setPadding(12,2,12,8);
        TextView refresh=text("تازه‌سازی فهرست",13,GREEN,true); refresh.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        refresh.setOnClickListener(v->{loadCategories();loadApps();});
        actions.addView(refresh); content.addView(actions);
        appList=vertical(); appList.setPadding(10,0,10,18); content.addView(appList);
        renderApps();
    }
    private String categoryName(String id) {
        for(int i=0;i<categories.length();i++){JSONObject c=categories.optJSONObject(i);if(c!=null&&id.equals(c.optString("id",c.optString("slug",""))))return c.optString("name","برنامه‌ها");}
        return "برنامه‌ها";
    }
    private void showLoading(String message) {
        if(appList==null)return; appList.removeAllViews();
        TextView t=text(message,14,MUTED,false);t.setGravity(Gravity.CENTER);t.setPadding(10,28,10,28);appList.addView(t);
    }
    private void loadCategories(){new ApiTask("categories","").execute();}
    private void loadApps() {
        if(appList!=null)showLoading("در حال دریافت برنامه‌ها…");
        String action="list";
        try {
            if(!currentQuery.isEmpty())action+="?q="+URLEncoder.encode(currentQuery,"UTF-8");
            else if(!currentCategory.isEmpty())action+="?category="+URLEncoder.encode(currentCategory,"UTF-8");
        }catch(Exception ignored){}
        new ApiTask(action,"").execute();
    }
    private JSONArray arrayFrom(JSONObject obj,String key) {
        JSONObject data=obj.optJSONObject("data");
        JSONArray a=obj.optJSONArray(key);
        if(a==null&&data!=null)a=data.optJSONArray(key);
        if(a==null&&data!=null&&"apps".equals(key))a=data.optJSONArray("items");
        return a==null?new JSONArray():a;
    }
    private void renderApps() {
        if(appList==null)return; appList.removeAllViews();
        if(apps.length()==0) {
            TextView empty=text("برنامه‌ای پیدا نشد.",14,MUTED,false);empty.setGravity(Gravity.CENTER);empty.setPadding(10,35,10,35);appList.addView(empty);return;
        }
        for(int i=0;i<apps.length();i++) {
            JSONObject a=apps.optJSONObject(i);if(a==null)continue;
            final JSONObject item=a;
            LinearLayout row=horizontal();row.setPadding(8,7,8,7);row.setBackgroundColor(Color.WHITE);
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.setMargins(0,0,0,1);appList.addView(row,rp);
            FrameLayout icon=new FrameLayout(this);icon.setBackgroundDrawable(bg(0xffe8f5e9,8));
            TextView fallback=text(first(a.optString("name","N")),22,GREEN,true);fallback.setGravity(Gravity.CENTER);icon.addView(fallback,new FrameLayout.LayoutParams(-1,-1));
            ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setVisibility(View.GONE);icon.addView(image,new FrameLayout.LayoutParams(-1,-1));
            row.addView(icon,new LinearLayout.LayoutParams(54,54));
            String logo=a.optString("logo_path","");if(!logo.isEmpty())loadImage(logo,image,fallback);
            LinearLayout info=vertical();info.setPadding(8,0,4,0);row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            info.addView(text(a.optString("name","بدون نام"),15,INK,true));
            String detail=a.optString("category_name","")+"  |  نسخه "+a.optString("version_name","-");
            info.addView(text(detail,11,MUTED,false));
            TextView open=text("مشاهده",12,GREEN,true);open.setGravity(Gravity.CENTER);row.addView(open);
            View.OnClickListener click=v->openDetail(item);row.setOnClickListener(click);open.setOnClickListener(click);icon.setOnClickListener(click);
        }
    }
    private String first(String s){return s==null||s.length()==0?"N":s.substring(0,1).toUpperCase();}

    private void showCategories() {
        currentPage="categories";buildShell("دسته‌بندی‌ها");
        TextView all=text("همهٔ برنامه‌ها",15,GREEN,true);all.setBackgroundColor(Color.WHITE);
        all.setOnClickListener(v->{currentCategory="";currentQuery="";showHome();loadApps();});content.addView(all);
        if(categories.length()==0){content.addView(text("در حال دریافت دسته‌بندی‌ها…",13,MUTED,false));return;}
        for(int i=0;i<categories.length();i++) {
            JSONObject c=categories.optJSONObject(i);if(c==null)continue;
            String id=c.optString("id",c.optString("slug",""));String name=c.optString("name",c.optString("title","دسته‌بندی"));
            TextView item=text(name+"   ›",15,INK,false);item.setBackgroundColor(Color.WHITE);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,1,0,0);content.addView(item,p);
            item.setOnClickListener(v->{currentCategory=id;currentQuery="";showHome();loadApps();});
        }
    }

    private void showDownloads() {
        currentPage="downloads";buildShell("دانلودها و به‌روزرسانی‌ها");
        TextView intro=text("برنامه‌هایی که با Nexora Store دانلود کرده‌ای و نسخه‌های جدیدشان در اینجا نمایش داده می‌شوند.",12,MUTED,false);
        intro.setPadding(14,0,14,12);content.addView(intro);
        LinearLayout list=vertical();content.addView(list);
        if(!downloadCatalogLoaded){downloadCatalogLoaded=true;new ApiTask("list","").execute();}
        ArrayList<JSONObject> saved=readDownloads();
        if(saved.isEmpty()) {
            TextView empty=text("هنوز برنامه‌ای با این فروشگاه دانلود نکرده‌ای.",14,MUTED,false);empty.setGravity(Gravity.CENTER);empty.setPadding(12,35,12,35);list.addView(empty);
            return;
        }
        for(JSONObject record:saved) {
            String id=record.optString("id","");String localVersion=record.optString("version_name","");
            JSONObject remote=findApp(id);
            boolean update=remote!=null&&isNewer(remote.optString("version_name",""),localVersion);
            LinearLayout row=vertical();row.setPadding(12,8,12,8);row.setBackgroundColor(Color.WHITE);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,0,0,1);list.addView(row,p);
            row.addView(text(record.optString("name","برنامه"),15,INK,true));
            row.addView(text(update?"نسخه جدید: "+remote.optString("version_name","")+"  |  نصب‌شده: "+localVersion:"نسخه دانلودشده: "+localVersion,12,update?DARK:MUTED,false));
            LinearLayout buttons=horizontal();
            if(update) {
                Button up=button("دانلود به‌روزرسانی",v->beginDownload(remote));buttons.addView(up);
            } else {
                Button install=button("نصب دوباره",v->installSaved(record));buttons.addView(install);
            }
            Button remove=button("حذف از فهرست",v->{removeDownload(id);showDownloads();});remove.setBackgroundDrawable(bg(0xff757575,6));
            LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(-2,42);mp.leftMargin=8;buttons.addView(remove,mp);
            row.addView(buttons);
        }
        if(!downloadCatalogLoaded)new ApiTask("list","").execute();
    }
    private ArrayList<JSONObject> readDownloads() {
        ArrayList<JSONObject> out=new ArrayList<>();String raw=prefs.getString("downloads","[]");
        try{JSONArray a=new JSONArray(raw);for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)out.add(o);}}catch(Exception ignored){}
        return out;
    }
    private void saveDownload(JSONObject app,File file) {
        try {
            JSONArray a=new JSONArray();String id=app.optString("id","");
            for(JSONObject old:readDownloads())if(!id.equals(old.optString("id","")))a.put(old);
            JSONObject item=new JSONObject();item.put("id",id);item.put("name",app.optString("name","برنامه"));
            item.put("version_name",app.optString("version_name",""));item.put("file",file.getName());a.put(item);
            prefs.edit().putString("downloads",a.toString()).commit();
        }catch(Exception ignored){}
    }
    private void removeDownload(String id) {
        JSONArray a=new JSONArray();try{for(JSONObject o:readDownloads())if(!id.equals(o.optString("id","")))a.put(o);}catch(Exception ignored){}
        prefs.edit().putString("downloads",a.toString()).commit();
    }
    private void installSaved(JSONObject record) {
        String name=record.optString("file","");File dir=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"NexoraStore");
        File f=new File(dir,name);if(f.isFile())install(f);else alert("فایل APK در حافظه پیدا نشد. دوباره دانلودش کن.");
    }
    private JSONObject findApp(String id) {
        for(int i=0;i<apps.length();i++){JSONObject a=apps.optJSONObject(i);if(a!=null&&id.equals(a.optString("id","")))return a;}return null;
    }
    private boolean isNewer(String remote,String local) {
        if(remote==null||remote.isEmpty()||local==null||local.isEmpty()||remote.equals(local))return false;
        String[] a=remote.split("[^0-9]+"),b=local.split("[^0-9]+");
        try{for(int i=0;i<Math.max(a.length,b.length);i++){int x=i<a.length&&!a[i].isEmpty()?Integer.parseInt(a[i]):0;int y=i<b.length&&!b[i].isEmpty()?Integer.parseInt(b[i]):0;if(x>y)return true;if(x<y)return false;}}catch(Exception ignored){}
        return !remote.equals(local);
    }

    private void openDetail(JSONObject app) {
        selected=app;currentPage="detail";showDetail(app);
        new ApiTask("detail?id="+encode(app.optString("id","")),"detail").execute();
    }
    private void showDetail(JSONObject app) {
        currentPage="detail";buildShell(app.optString("name","جزئیات برنامه"));
        LinearLayout hero=horizontal();hero.setPadding(12,5,12,10);content.addView(hero);
        FrameLayout icon=new FrameLayout(this);icon.setBackgroundDrawable(bg(0xffe8f5e9,10));
        TextView fallback=text(first(app.optString("name","N")),28,GREEN,true);fallback.setGravity(Gravity.CENTER);icon.addView(fallback,new FrameLayout.LayoutParams(-1,-1));
        ImageView image=new ImageView(this);image.setVisibility(View.GONE);image.setScaleType(ImageView.ScaleType.CENTER_CROP);icon.addView(image,new FrameLayout.LayoutParams(-1,-1));
        hero.addView(icon,new LinearLayout.LayoutParams(72,72));
        String logo=app.optString("logo_path","");if(!logo.isEmpty())loadImage(logo,image,fallback);
        LinearLayout meta=vertical();meta.setPadding(10,0,0,0);hero.addView(meta);
        meta.addView(text(app.optString("name",""),17,INK,true));
        meta.addView(text("نسخه "+app.optString("version_name","-"),12,MUTED,false));
        meta.addView(text(app.optString("category_name",""),12,MUTED,false));
        Button download=button("دانلود و نصب",v->beginDownload(selected));
        LinearLayout.LayoutParams dp=new LinearLayout.LayoutParams(-1,46);dp.setMargins(12,4,12,12);content.addView(download,dp);
        content.addView(text("درباره برنامه",15,INK,true));
        TextView desc=text(app.optString("description","توضیحی ثبت نشده است."),13,MUTED,false);desc.setPadding(14,3,14,14);content.addView(desc);
        content.addView(text("حداقل اندروید: "+app.optString("min_android","نامشخص"),12,MUTED,false));
        String changes=app.optString("changelog","");if(!changes.isEmpty()){content.addView(text("تغییرات نسخه",15,INK,true));content.addView(text(changes,13,MUTED,false));}
        JSONArray shots=app.optJSONArray("screenshots");
        if(shots!=null&&shots.length()>0) {
            content.addView(text("تصاویر برنامه",15,INK,true));
            for(int i=0;i<shots.length();i++){
                Object s=shots.opt(i);String path="";
                if(s instanceof JSONObject){JSONObject o=(JSONObject)s;path=o.optString("path",o.optString("url",o.optString("file","")));}
                else if(s instanceof String)path=(String)s;
                if(!path.isEmpty()){ImageView shot=new ImageView(this);shot.setScaleType(ImageView.ScaleType.CENTER_CROP);LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(260,150);sp.setMargins(10,5,10,8);content.addView(shot,sp);loadImage(path,shot,null);}
            }
        }
    }

    private String encode(String s){try{return URLEncoder.encode(s,"UTF-8");}catch(Exception e){return s;}}
    private String mediaUrl(String path) {
        if(path.startsWith("http://")||path.startsWith("https://"))return path;
        if(path.startsWith("/"))return "https://nexorano.xo.je"+path;
        if(path.startsWith("api/")||path.contains("media.php?"))return "https://nexorano.xo.je/"+path;
        return API+"media.php?file="+encode(path);
    }
    private void configureTls(HttpsURLConnection c) {
        try {
            if(Security.getProvider("BC")==null)Security.addProvider(new BouncyCastleProvider());
            if(Security.getProvider("BCJSSE")==null)Security.addProvider(new BouncyCastleJsseProvider());
            TrustManagerFactory tmf=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());tmf.init((java.security.KeyStore)null);
            SSLContext ssl=SSLContext.getInstance("TLS","BCJSSE");ssl.init(null,tmf.getTrustManagers(),new java.security.SecureRandom());c.setSSLSocketFactory(ssl.getSocketFactory());
        }catch(Throwable ignored){}
    }
    private void loadImage(String path,ImageView target,TextView fallback) {
        new AsyncTask<String,Void,Bitmap>(){
            protected Bitmap doInBackground(String...p){HttpURLConnection c=null;InputStream in=null;try{c=(HttpURLConnection)new URL(mediaUrl(p[0])).openConnection();if(c instanceof HttpsURLConnection)configureTls((HttpsURLConnection)c);c.setConnectTimeout(12000);c.setReadTimeout(15000);if(c.getResponseCode()!=200)return null;in=c.getInputStream();return BitmapFactory.decodeStream(in);}catch(Exception e){return null;}finally{try{if(in!=null)in.close();}catch(Exception e){}if(c!=null)c.disconnect();}}
            protected void onPostExecute(Bitmap b){if(b!=null){target.setImageBitmap(b);target.setVisibility(View.VISIBLE);if(fallback!=null)fallback.setVisibility(View.GONE);}}
        }.execute(path);
    }

    private void beginDownload(JSONObject app) {
        if(app==null)return;
        if(!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())){alert("حافظهٔ ذخیره‌سازی در دسترس نیست.");return;}
        if(Build.VERSION.SDK_INT>=23&&!hasStoragePermission()){pendingPermissionApp=app;askStoragePermission();return;}
        new DownloadTask(app).execute();
    }
    private boolean hasStoragePermission() {
        try{return ((Integer)Activity.class.getMethod("checkSelfPermission",String.class).invoke(this,Manifest.permission.WRITE_EXTERNAL_STORAGE)).intValue()==PackageManager.PERMISSION_GRANTED;}catch(Exception e){return true;}
    }
    private void askStoragePermission(){try{Activity.class.getMethod("requestPermissions",String[].class,int.class).invoke(this,new Object[]{new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},77});}catch(Exception e){alert("دسترسی حافظه را از تنظیمات برنامه فعال کن.");}}
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(code==77&&results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED&&pendingPermissionApp!=null)new DownloadTask(pendingPermissionApp).execute();
        else if(code==77)alert("برای دانلود باید اجازهٔ ذخیره‌سازی را فعال کنی.");
        pendingPermissionApp=null;
    }
    private class DownloadTask extends AsyncTask<Void,Integer,File> {
        final JSONObject app;String error="";
        DownloadTask(JSONObject a){app=a;}
        protected void onPreExecute(){progress=new ProgressDialog(MainActivity.this);progress.setTitle("دانلود");progress.setMessage("در حال اتصال به سرور…");progress.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);progress.setMax(100);progress.setCancelable(false);progress.show();}
        protected File doInBackground(Void...v) {
            HttpURLConnection c=null;InputStream in=null;FileOutputStream out=null;File file=null;
            try {
                String url=API+"download.php?id="+encode(app.optString("id",""));
                c=(HttpURLConnection)new URL(url).openConnection();if(c instanceof HttpsURLConnection)configureTls((HttpsURLConnection)c);
                c.setConnectTimeout(25000);c.setReadTimeout(90000);c.setRequestProperty("Accept","application/vnd.android.package-archive, application/octet-stream");c.setRequestProperty("X-Nexora-Client","android-store");
                int code=c.getResponseCode();if(code<200||code>=300){error="سرور دانلود پاسخ مناسب نداد (HTTP "+code+").";return null;}
                long total=c.getContentLength();in=new BufferedInputStream(c.getInputStream());
                File dir=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"NexoraStore");if(!dir.exists()&&!dir.mkdirs()){error="ساخت پوشهٔ دانلود ممکن نشد.";return null;}
                String safe=app.optString("name","app").replaceAll("[^A-Za-z0-9._-]","_");file=new File(dir,safe+"-"+app.optString("id","app")+".apk");out=new FileOutputStream(file);
                byte[] buffer=new byte[16384];int n;long done=0;while((n=in.read(buffer))!=-1){out.write(buffer,0,n);done+=n;if(total>0)publishProgress((int)(done*100/total));}
                out.flush();if(file.length()<1024){file.delete();error="فایل دریافتی ناقص یا نامعتبر است.";return null;}return file;
            }catch(Exception e){if(file!=null)file.delete();error="خطا در دانلود: "+e.getMessage();return null;}
            finally{try{if(in!=null)in.close();}catch(Exception e){}try{if(out!=null)out.close();}catch(Exception e){}if(c!=null)c.disconnect();}
        }
        protected void onProgressUpdate(Integer...p){if(progress!=null)progress.setProgress(p[0]);}
        protected void onPostExecute(File file){
            if(progress!=null)progress.dismiss();
            if(file==null){alert(error.isEmpty()?"دانلود انجام نشد.":error);return;}
            saveDownload(app,file);
            new AlertDialog.Builder(MainActivity.this).setTitle("دانلود کامل شد").setMessage("فایل آمادهٔ نصب است. نصب را تأیید کن.")
                .setNegativeButton("بعداً",null).setPositiveButton("نصب", (d,w)->install(file)).show();
        }
    }
    private void install(File file) {
        try{Intent i=new Intent(Intent.ACTION_VIEW);Uri u=Uri.parse("content://com.nexora.store.apkprovider/"+Uri.encode(file.getName()));i.setDataAndType(u,"application/vnd.android.package-archive");i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);}
        catch(Exception e){alert("باز کردن نصب‌کننده اندروید ممکن نشد: "+e.getMessage());}
    }
    private void alert(String message){new AlertDialog.Builder(this).setTitle("Nexora Store").setMessage(message).setPositiveButton("باشه",null).show();}

    private class ApiTask extends AsyncTask<Void,Void,String> {
        final String action,kind;String error="";
        ApiTask(String a,String k){action=a;kind=k;}
        protected String doInBackground(Void...v) {
            HttpURLConnection c=null;InputStream stream=null;
            try {
                String url=API+"store-public.php";
                if("categories".equals(action))url+="?action=categories";
                else if(action.startsWith("detail?"))url+="?action=detail&id="+action.substring(action.indexOf("id=")+3);
                else if(action.startsWith("list?"))url+="?"+action.substring(5);
                c=(HttpURLConnection)new URL(url).openConnection();if(c instanceof HttpsURLConnection)configureTls((HttpsURLConnection)c);
                c.setConnectTimeout(20000);c.setReadTimeout(30000);c.setRequestProperty("Accept","application/json");
                int code=c.getResponseCode();stream=code>=200&&code<300?c.getInputStream():c.getErrorStream();
                if(stream==null){error="HTTP "+code;return "";}
                BufferedReader r=new BufferedReader(new InputStreamReader(stream,"UTF-8"));StringBuilder b=new StringBuilder();String line;while((line=r.readLine())!=null)b.append(line);r.close();
                if(code<200||code>=300)error="HTTP "+code;return b.toString();
            }catch(Exception e){error=e.getMessage()==null?"اتصال ناموفق":e.getMessage();return "";}
            finally{try{if(stream!=null)stream.close();}catch(Exception e){}if(c!=null)c.disconnect();}
        }
        protected void onPostExecute(String result) {
            try {
                if(result.isEmpty())throw new Exception(error.isEmpty()?"پاسخ خالی از سرور":error);
                JSONObject json=new JSONObject(result);
                if("categories".equals(action)){categories=arrayFrom(json,"categories");if("categories".equals(currentPage))showCategories();return;}
                if(action.startsWith("detail?")) {
                    JSONObject data=json.optJSONObject("data");JSONObject detail=data==null?null:data.optJSONObject("app");
                    if(detail==null&&data!=null)detail=data;if(detail==null)detail=json.optJSONObject("app");
                    if(detail!=null&&"detail".equals(currentPage)){selected=detail;showDetail(detail);}
                    return;
                }
                apps=arrayFrom(json,"apps");
                if("home".equals(currentPage))renderApps();
                else if("downloads".equals(currentPage))showDownloads();
            }catch(Exception e){
                if("categories".equals(action)){categories=new JSONArray();if("categories".equals(currentPage))showCategories();}
                else if(action.startsWith("list")&&"home".equals(currentPage)){if(appList!=null){appList.removeAllViews();TextView t=text("دریافت برنامه‌ها ناموفق بود. اتصال اینترنت و API سایت را بررسی کن.\\n"+e.getMessage(),13,MUTED,false);t.setGravity(Gravity.CENTER);t.setPadding(12,25,12,25);appList.addView(t);}}
                else if(action.startsWith("detail?"))alert("دریافت جزئیات برنامه ناموفق بود: "+e.getMessage());
            }
        }
    }
}