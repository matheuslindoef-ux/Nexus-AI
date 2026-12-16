package com.nexus.ai;

import android.app.RemoteInput;
import android.content.ContentValues;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import androidx.core.app.NotificationManagerCompat;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


import android.app.Activity;
import android.app.WallpaperManager;
import android.content.SharedPreferences;
import android.media.projection.MediaProjectionManager;
import androidx.activity.result.ActivityResult;
import androidx.core.content.ContextCompat;
import com.getcapacitor.annotation.ActivityCallback;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.util.Base64;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.InputStream;
import java.net.URL;
import java.util.List;

@CapacitorPlugin(name = "NexusDevice")
public class NexusDevicePlugin extends Plugin {

  private void go(Intent i) {
    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    getContext().startActivity(i);
  }

  @PluginMethod
  public void setWallpaper(PluginCall call) {
    try {
      String b64 = call.getString("base64");
      String url = call.getString("url");
      String onde = call.getString("onde", "ambos");
      Bitmap bmp;
      if (b64 != null) {
        byte[] d = Base64.decode(b64, Base64.DEFAULT);
        bmp = BitmapFactory.decodeByteArray(d, 0, d.length);
      } else {
        InputStream in = new URL(url).openStream();
        bmp = BitmapFactory.decodeStream(in);
        in.close();
      }
      if (bmp == null) { call.reject("Imagem inválida"); return; }
      WallpaperManager wm = WallpaperManager.getInstance(getContext());
      if (Build.VERSION.SDK_INT >= 24) {
        int flag = onde.equals("inicio") ? WallpaperManager.FLAG_SYSTEM
            : onde.equals("bloqueio") ? WallpaperManager.FLAG_LOCK
            : (WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK);
        wm.setBitmap(bmp, null, true, flag);
      } else {
        wm.setBitmap(bmp);
      }
      call.resolve();
    } catch (Exception e) {
      call.reject(String.valueOf(e.getMessage()));
    }
  }

  @PluginMethod
  public void listApps(PluginCall call) {
    try {
      Intent i = new Intent(Intent.ACTION_MAIN);
      i.addCategory(Intent.CATEGORY_LAUNCHER);
      PackageManager pm = getContext().getPackageManager();
      List<ResolveInfo> list = pm.queryIntentActivities(i, 0);
      JSArray arr = new JSArray();
      for (ResolveInfo r : list) {
        JSObject o = new JSObject();
        o.put("nome", r.loadLabel(pm).toString());
        o.put("pacote", r.activityInfo.packageName);
        arr.put(o);
      }
      JSObject res = new JSObject();
      res.put("apps", arr);
      call.resolve(res);
    } catch (Exception e) {
      call.reject(String.valueOf(e.getMessage()));
    }
  }

  @PluginMethod
  public void openApp(PluginCall call) {
    try {
      Intent i = getContext().getPackageManager().getLaunchIntentForPackage(call.getString("pacote"));
      if (i == null) { call.reject("App não encontrado"); return; }
      go(i);
      call.resolve();
    } catch (Exception e) {
      call.reject(String.valueOf(e.getMessage()));
    }
  }

  @PluginMethod
  public void setAlarm(PluginCall call) {
    try {
      Intent i = new Intent(AlarmClock.ACTION_SET_ALARM)
          .putExtra(AlarmClock.EXTRA_HOUR, call.getInt("hora", 7))
          .putExtra(AlarmClock.EXTRA_MINUTES, call.getInt("minuto", 0))
          .putExtra(AlarmClock.EXTRA_MESSAGE, call.getString("mensagem", "NEXUS"))
          .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
      go(i);
      call.resolve();
    } catch (Exception e) {
      call.reject(String.valueOf(e.getMessage()));
    }
  }

  @PluginMethod
  public void setTimer(PluginCall call) {
    try {
      Intent i = new Intent(AlarmClock.ACTION_SET_TIMER)
          .putExtra(AlarmClock.EXTRA_LENGTH, call.getInt("segundos", 60))
          .putExtra(AlarmClock.EXTRA_MESSAGE, call.getString("mensagem", "NEXUS"))
          .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
      go(i);
      call.resolve();
    } catch (Exception e) {
      call.reject(String.valueOf(e.getMessage()));
    }
  }

  @PluginMethod
  public void torch(PluginCall call) {
    try {
      CameraManager cm = (CameraManager) getContext().getSystemService(Context.CAMERA_SERVICE);
      cm.setTorchMode(cm.getCameraIdList()[0], call.getBoolean("ligado", true));
      call.resolve();
    } catch (Exception e) {
      call.reject(String.valueOf(e.getMessage()));
    }
  }

  @PluginMethod
  public void setVolume(PluginCall call) {
    try {
      AudioManager am = (AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
      int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
      int pct = call.getInt("percentual", 50);
      am.setStreamVolume(AudioManager.STREAM_MUSIC, max * pct / 100, AudioManager.FLAG_SHOW_UI);
      call.resolve();
    } catch (Exception e) {
      call.reject(String.valueOf(e.getMessage()));
    }
  }

  @PluginMethod
  public void openSettings(PluginCall call) {
    try {
      String t = call.getString("tela", "geral");
      String a = Settings.ACTION_SETTINGS;
      if (t.equals("wifi")) a = Settings.ACTION_WIFI_SETTINGS;
      else if (t.equals("bluetooth")) a = Settings.ACTION_BLUETOOTH_SETTINGS;
      else if (t.equals("tela")) a = Settings.ACTION_DISPLAY_SETTINGS;
      else if (t.equals("som")) a = Settings.ACTION_SOUND_SETTINGS;
      else if (t.equals("bateria")) a = Settings.ACTION_BATTERY_SAVER_SETTINGS;
      else if (t.equals("apps")) a = Settings.ACTION_APPLICATION_SETTINGS;
      go(new Intent(a));
      call.resolve();
    } catch (Exception e) {
      call.reject(String.valueOf(e.getMessage()));
    }
  }

  @PluginMethod
  public void dial(PluginCall call) {
    try {
      go(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + call.getString("numero", ""))));
      call.resolve();
    } catch (Exception e) {
      call.reject(String.valueOf(e.getMessage()));
    }
  }

  @PluginMethod
  public void sms(PluginCall call) {
    try {
      Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + call.getString("numero", "")));
      i.putExtra("sms_body", call.getString("texto", ""));
      go(i);
      call.resolve();
    } catch (Exception e) {
      call.reject(String.valueOf(e.getMessage()));
    }
  }

  @PluginMethod
  public void setConfig(PluginCall call) {
    getContext().getSharedPreferences("nexus", Context.MODE_PRIVATE).edit()
        .putString("key", call.getString("key", "")).putString("prov", call.getString("prov", "gemini"))
        .putString("modelo", call.getString("modelo", "")).putString("url", call.getString("url", ""))
        .putBoolean("secreto", call.getBoolean("secreto", false)).apply();
    call.resolve();
  }

  @PluginMethod
  public void overlayOk(PluginCall call) {
    JSObject r = new JSObject();
    r.put("ok", Settings.canDrawOverlays(getContext()));
    call.resolve(r);
  }

  @PluginMethod
  public void openOverlay(PluginCall call) {
    go(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getContext().getPackageName())));
    call.resolve();
  }

  @PluginMethod
  public void a11yOk(PluginCall call) {
    JSObject r = new JSObject();
    r.put("ok", NexusAccessibility.instance != null);
    call.resolve(r);
  }

  @PluginMethod
  public void openA11y(PluginCall call) {
    go(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
    call.resolve();
  }

  @PluginMethod
  public void startBubble(PluginCall call) {
    MediaProjectionManager m = (MediaProjectionManager) getContext().getSystemService(Context.MEDIA_PROJECTION_SERVICE);
    startActivityForResult(call, m.createScreenCaptureIntent(), "capResult");
  }

  @ActivityCallback
  private void capResult(PluginCall call, ActivityResult r) {
    if (call == null) return;
    if (r.getResultCode() != Activity.RESULT_OK) { call.reject("Permissão de captura negada"); return; }
    OverlayService.resCode = r.getResultCode();
    OverlayService.resData = r.getData();
    ContextCompat.startForegroundService(getContext(), new Intent(getContext(), OverlayService.class));
    call.resolve();
  }

  private Uri save(byte[] d, String nome, String mime, boolean video) throws Exception {
    if (Build.VERSION.SDK_INT < 29) throw new Exception("Precisa do Android 10 ou superior");
    ContentValues v = new ContentValues();
    v.put(MediaStore.MediaColumns.DISPLAY_NAME, nome);
    v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
    v.put(MediaStore.MediaColumns.RELATIVE_PATH, (video ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_PICTURES) + "/NEXUS");
    Uri u = getContext().getContentResolver().insert(video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
    if (u == null) throw new Exception("Não consegui criar o arquivo na galeria");
    OutputStream os = getContext().getContentResolver().openOutputStream(u);
    os.write(d);
    os.close();
    return u;
  }

  private Object[] fetch(String u) throws Exception {
    for (int i = 0; i < 6; i++) {
      HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
      c.setInstanceFollowRedirects(false);
      c.setConnectTimeout(20000);
      c.setReadTimeout(60000);
      c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36");
      c.setRequestProperty("Accept", "image/*,text/html;q=0.8");
      int code = c.getResponseCode();
      if (code >= 300 && code < 400) {
        String loc = c.getHeaderField("Location");
        if (loc == null) break;
        u = new URL(new URL(u), loc).toString();
        continue;
      }
      if (code >= 400) throw new Exception("O site recusou o download (HTTP " + code + "). Redes sociais costumam bloquear.");
      InputStream in = c.getInputStream();
      ByteArrayOutputStream bo = new ByteArrayOutputStream();
      byte[] b = new byte[8192];
      int n;
      long tot = 0;
      while ((n = in.read(b)) > 0) {
        bo.write(b, 0, n);
        tot += n;
        if (tot > 25000000) throw new Exception("Arquivo grande demais");
      }
      String ct = c.getContentType();
      return new Object[] { bo.toByteArray(), ct == null ? "" : ct.toLowerCase() };
    }
    throw new Exception("Muitos redirecionamentos");
  }

  @PluginMethod
  public void saveMedia(PluginCall call) {
    try {
      byte[] d = Base64.decode(call.getString("base64"), Base64.DEFAULT);
      String mime = call.getString("mime", "image/png");
      Uri u = save(d, call.getString("nome", "nexus"), mime, mime.startsWith("video"));
      JSObject r = new JSObject();
      r.put("uri", u.toString());
      call.resolve(r);
    } catch (Exception e) {
      call.reject(String.valueOf(e.getMessage()));
    }
  }

  @PluginMethod
  public void downloadImage(PluginCall call) {
    try {
      String url = call.getString("url");
      byte[] data = null;
      String mime = "";
      String[] pats = {
        "<meta[^>]+(?:property|name)=[\"'](?:og:image|twitter:image)[\"'][^>]*content=[\"']([^\"']+)[\"']",
        "<meta[^>]+content=[\"']([^\"']+)[\"'][^>]+(?:property|name)=[\"'](?:og:image|twitter:image)[\"']"
      };
      for (int tries = 0; tries < 2; tries++) {
        Object[] r = fetch(url);
        data = (byte[]) r[0];
        mime = (String) r[1];
        if (mime.startsWith("image/")) break;
        String html = new String(data, "UTF-8");
        String found = null;
        for (String p : pats) {
          Matcher m = Pattern.compile(p, Pattern.CASE_INSENSITIVE).matcher(html);
          if (m.find()) { found = m.group(1); break; }
        }
        if (found == null) throw new Exception("O link não é uma imagem direta e a página não oferece imagem pública.");
        url = found.replace("&amp;", "&");
        mime = "";
      }
      if (!mime.startsWith("image/")) throw new Exception("Não foi possível obter uma imagem desse link.");
      mime = mime.split(";")[0].trim();
      String ext = mime.contains("png") ? "png" : mime.contains("webp") ? "webp" : mime.contains("gif") ? "gif" : "jpg";
      String nome = call.getString("nome", "");
      if (nome == null || nome.isEmpty()) nome = "nexus_" + System.currentTimeMillis();
      if (!nome.toLowerCase().matches(".*\\.(png|jpg|jpeg|webp|gif)$")) nome = nome + "." + ext;
      Uri u = save(data, nome, mime, false);
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inJustDecodeBounds = true;
      BitmapFactory.decodeByteArray(data, 0, data.length, o);
      o.inSampleSize = Math.max(1, Math.max(o.outWidth, o.outHeight) / 1080);
      o.inJustDecodeBounds = false;
      Bitmap bm = BitmapFactory.decodeByteArray(data, 0, data.length, o);
      JSObject res = new JSObject();
      res.put("uri", u.toString());
      res.put("nome", nome);
      if (bm != null) {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        bm.compress(Bitmap.CompressFormat.JPEG, 80, bo);
        res.put("thumb", Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP));
      }
      call.resolve(res);
    } catch (Exception e) {
      call.reject(String.valueOf(e.getMessage()));
    }
  }

  @PluginMethod
  public void notifOk(PluginCall call) {
    JSObject r = new JSObject();
    r.put("ok", NotificationManagerCompat.getEnabledListenerPackages(getContext()).contains(getContext().getPackageName()));
    call.resolve(r);
  }

  @PluginMethod
  public void openNotifAccess(PluginCall call) {
    go(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
    call.resolve();
  }

  @PluginMethod
  public void waList(PluginCall call) {
    JSArray a = new JSArray();
    synchronized (NexusNotifListener.MSGS) {
      for (NexusNotifListener.Msg m : NexusNotifListener.MSGS.values()) {
        JSObject o = new JSObject();
        o.put("contato", m.contato);
        o.put("texto", m.texto);
        o.put("podeResponder", m.acao != null);
        a.put(o);
      }
    }
    JSObject r = new JSObject();
    r.put("msgs", a);
    call.resolve(r);
  }

  @PluginMethod
  public void waReply(PluginCall call) {
    try {
      String c = call.getString("contato", "").toLowerCase();
      String t = call.getString("texto", "");
      NexusNotifListener.Msg f = null;
      synchronized (NexusNotifListener.MSGS) {
        for (NexusNotifListener.Msg m : NexusNotifListener.MSGS.values()) {
          if (m.contato.toLowerCase().contains(c)) f = m;
        }
      }
      if (f == null || f.acao == null) { call.reject("Essa conversa não aceita resposta agora (a notificação já sumiu). Peça para a pessoa mandar outra mensagem."); return; }
      RemoteInput[] ri = f.acao.getRemoteInputs();
      Bundle b = new Bundle();
      for (RemoteInput x : ri) b.putCharSequence(x.getResultKey(), t);
      Intent i = new Intent();
      RemoteInput.addResultsToIntent(ri, i, b);
      f.acao.actionIntent.send(getContext(), 0, i);
      call.resolve();
    } catch (Exception e) {
      call.reject(String.valueOf(e.getMessage()));
    }
  }

  @PluginMethod
  public void waOpen(PluginCall call) {
    try {
      String num = call.getString("numero", "").replaceAll("[^0-9]", "");
      go(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + num + "?text=" + Uri.encode(call.getString("texto", "")))));
      call.resolve();
    } catch (Exception e) {
      call.reject(String.valueOf(e.getMessage()));
    }
  }

  @PluginMethod
  public void waShare(PluginCall call) {
    try {
      Intent i = new Intent(Intent.ACTION_SEND);
      String uri = call.getString("uri");
      String t = call.getString("texto");
      String num = call.getString("numero");
      if (uri != null && !uri.isEmpty()) {
        i.setType(call.getString("tipo", "image/*"));
        i.putExtra(Intent.EXTRA_STREAM, Uri.parse(uri));
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      } else {
        i.setType("text/plain");
      }
      if (t != null && !t.isEmpty()) i.putExtra(Intent.EXTRA_TEXT, t);
      if (num != null && !num.isEmpty()) i.putExtra("jid", num.replaceAll("[^0-9]", "") + "@s.whatsapp.net");
      i.setPackage("com.whatsapp");
      go(i);
      call.resolve();
    } catch (Exception e) {
      call.reject("WhatsApp não encontrado ou recusou: " + e.getMessage());
    }
  }
}
