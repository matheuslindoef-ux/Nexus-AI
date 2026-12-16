package com.nexus.ai;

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
}
