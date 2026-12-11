package pl.ag.rozliczenia;
import android.app.*; import android.os.*; import android.content.*; import android.database.*; import android.database.sqlite.*; import android.webkit.*; import org.json.*; import java.io.*; import java.nio.charset.StandardCharsets;
public class MainActivity extends Activity {
 WebView web; SQLiteDatabase db; String pending; Updater updater; PhotoStore photos; FormExport forms; NetworkBackup backups; static final String[] TABLES={"tasks","rates","assist","periods","invoices","dictionary"};
 @Override public void onCreate(Bundle b){super.onCreate(b); photos=new PhotoStore(this,b);forms=new FormExport(this,b); db=openOrCreateDatabase("rozliczenia.db",MODE_PRIVATE,null); for(String t:TABLES)db.execSQL("CREATE TABLE IF NOT EXISTS "+t+" (pos INTEGER PRIMARY KEY, payload TEXT NOT NULL)");db.execSQL("CREATE TABLE IF NOT EXISTS meta (id INTEGER PRIMARY KEY, payload TEXT NOT NULL)"); backups=new NetworkBackup(this);web=new WebView(this);setContentView(web);web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);web.getSettings().setBlockNetworkLoads(true);web.getSettings().setAllowFileAccessFromFileURLs(false);web.getSettings().setAllowUniversalAccessFromFileURLs(false);web.setWebChromeClient(new WebChromeClient());web.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}});web.addJavascriptInterface(new Bridge(),"Native");web.loadUrl("file:///android_asset/index.html");updater=new Updater(this);backups.schedule();new Handler(Looper.getMainLooper()).postDelayed(()->updater.check(false),1200); }
 class Bridge {
 @JavascriptInterface public boolean extendedMode(){return backups.extended();}
 @JavascriptInterface public void setExtendedMode(boolean enabled){runOnUiThread(()->backups.setExtended(enabled));}
 @JavascriptInterface public String backupStatus(){return backups.status();}
 @JavascriptInterface public void backupAction(String action){runOnUiThread(()->backups.action(action));}
 @JavascriptInterface public void backupOptions(String options){runOnUiThread(()->backups.options(options));}
 @JavascriptInterface public String templateName(){return forms.name();}
 @JavascriptInterface public String templateDates(){return forms.dates();}
 @JavascriptInterface public String formFilename(String month,int year){return forms.filename(month,year);}
 @JavascriptInterface public String getAppearance(){return getPreferences(MODE_PRIVATE).getString("appearance","{}");}
 @JavascriptInterface public void setAppearance(String value){if(value.length()<1000)getPreferences(MODE_PRIVATE).edit().putString("appearance",value).apply();}
 @JavascriptInterface public String templateCatalog(){return forms.catalog();}
 @JavascriptInterface public void pickTemplate(){runOnUiThread(()->forms.pick());}
 @JavascriptInterface public void editFormMapping(){runOnUiThread(()->forms.editMapping());}
 @JavascriptInterface public void saveFormMapping(String raw,boolean newFile){runOnUiThread(()->forms.applyMapping(raw,newFile));}
 @JavascriptInterface public void cancelFormMapping(){runOnUiThread(()->forms.clearCandidate());}
 @JavascriptInterface public String formMapping(){return forms.mappingInfo();}
 @JavascriptInterface public void exportForms(String payload){runOnUiThread(()->forms.start(payload));}

 @JavascriptInterface public String listPhotos(String task){return backups.extended()?photos.list(task):"[]";}
 @JavascriptInterface public String photoThumb(String task,String photo){return backups.extended()?photos.thumbnail(task,photo):"";}
 @JavascriptInterface public void addPhoto(String task,boolean camera){runOnUiThread(()->{if(backups.extended())photos.pick(task,camera);});}
 @JavascriptInterface public void viewPhoto(String task,String photo){runOnUiThread(()->{if(backups.extended())photos.view(task,photo);});}
 @JavascriptInterface public void exportPhoto(String task,String photo){runOnUiThread(()->{if(backups.extended())photos.exportOne(task,photo);});}
 @JavascriptInterface public String deletePhoto(String task,String photo){return backups.extended()?photos.remove(task,photo):"Funkcja wyłączona";}
 @JavascriptInterface public void photoArchive(boolean write){runOnUiThread(()->{if(backups.extended())photos.archive(write);});}
 @JavascriptInterface public int getPhotoSize(){return photos.size();}
 @JavascriptInterface public void setPhotoSize(int n){if(backups.extended())photos.setSize(n);}

 @JavascriptInterface public String getTaskLayout(){return getPreferences(MODE_PRIVATE).getString("taskLayout","current");}
 @JavascriptInterface public void setTaskLayout(String value){if(java.util.Arrays.asList("current","1","2","4","5").contains(value))getPreferences(MODE_PRIVATE).edit().putString("taskLayout",value).apply();}

 @JavascriptInterface public String getTheme(){return getPreferences(MODE_PRIVATE).getString("theme","system");}
 @JavascriptInterface public void setTheme(String theme){if(java.util.Arrays.asList("light","dark","system").contains(theme))getPreferences(MODE_PRIVATE).edit().putString("theme",theme).apply();}
 @JavascriptInterface public boolean systemDark(){return (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;}
 @JavascriptInterface public void checkUpdate(){runOnUiThread(()->updater.check(true));}
 @JavascriptInterface public String version(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception e){return "?";}}
 
 @JavascriptInterface public String replaceWithBackup(String s){try{String old=load();if(!"null".equals(old)){File f=new File(getFilesDir(),"before-replace.json");android.util.AtomicFile af=new android.util.AtomicFile(f);FileOutputStream stream=af.startWrite();try{stream.write(old.getBytes(StandardCharsets.UTF_8));af.finishWrite(stream);}catch(Exception e){af.failWrite(stream);throw e;}}return save(s);}catch(Exception e){return e.toString();}}
 @JavascriptInterface public String lastBackup(){try{android.util.AtomicFile f=new android.util.AtomicFile(new File(getFilesDir(),"before-replace.json"));return new String(f.readFully(),StandardCharsets.UTF_8);}catch(Exception e){return "";}}
 @JavascriptInterface public String load(){try(Cursor c=db.rawQuery("SELECT payload FROM meta WHERE id=1",null)){if(!c.moveToFirst())return "null";JSONObject o=new JSONObject(c.getString(0));for(String t:TABLES){JSONArray a=new JSONArray();try(Cursor r=db.rawQuery("SELECT payload FROM "+t+" ORDER BY pos",null)){while(r.moveToNext())a.put(new JSONObject(r.getString(0)));}o.put(t,a);}return o.toString();}catch(Exception e){throw new IllegalStateException(e);}}
 @JavascriptInterface public String save(String s){try{JSONObject o=new JSONObject(s);db.beginTransaction();try{for(String t:TABLES){JSONArray a=o.getJSONArray(t);db.delete(t,null,null);for(int i=0;i<a.length();i++)db.execSQL("INSERT INTO "+t+" VALUES (?,?)",new Object[]{i,a.getJSONObject(i).toString()});o.remove(t);}db.execSQL("INSERT OR REPLACE INTO meta VALUES (1,?)",new Object[]{o.toString()});db.setTransactionSuccessful();}finally{db.endTransaction();}backups.changed();return "";}catch(Exception e){return e.toString();}}
 @JavascriptInterface public void pick(boolean excel){runOnUiThread(()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,excel?1:2);});}
 @JavascriptInterface public void export(String name,String data,String mime){runOnUiThread(()->{pending=data;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(mime).addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,name);startActivityForResult(i,3);});}
 }
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);photos.saveState(b);forms.saveState(b);}
 void js(String s){web.evaluateJavascript(s,null);} void error(Exception e){new AlertDialog.Builder(this).setMessage(e.toString()).setPositiveButton("OK",null).show();}
 @Override protected void onActivityResult(int request,int result,Intent i){super.onActivityResult(request,result,i);if(backups.result(request,result,i))return;if(forms.result(request,result,i))return;if(photos.result(request,result,i))return;if(request==4){updater.resumeInstall();return;}if(result!=RESULT_OK||i==null)return;try{if(request==3){try(OutputStream out=getContentResolver().openOutputStream(i.getData())){out.write(pending.getBytes(StandardCharsets.UTF_8));}return;}try(InputStream in=getContentResolver().openInputStream(i.getData())){if(request==1){String json=Xlsx.read(in).toString();js("importExcel("+JSONObject.quote(json)+")");}else{ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(o.size()+n>20000000)throw new IOException("Plik za duży");o.write(b,0,n);}js("restoreNative("+JSONObject.quote(o.toString("UTF-8"))+")");}}}catch(Exception e){error(e);}}
}
