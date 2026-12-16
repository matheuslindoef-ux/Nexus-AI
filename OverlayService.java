package com.nexus.ai;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.util.Base64;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public class OverlayService extends Service {
  static int resCode;
  static Intent resData;
  static final String SYS = "Você é um assistente de jogos que vê a tela do celular do jogador. Responda em português do Brasil, em NO MÁXIMO 3 frases curtas e diretas, sem enrolação.";
  static final String SYS_PLAY = "Você joga jogos de celular olhando a tela. Responda SOMENTE com JSON válido.";

  WindowManager wm;
  Handler ui = new Handler(Looper.getMainLooper());
  SharedPreferences sp;
  DisplayMetrics dm = new DisplayMetrics();
  MediaProjection mp;
  VirtualDisplay vd;
  ImageReader ir;
  volatile Bitmap last;
  long lastT;
  TextView bubble, box;
  LinearLayout panel;
  WindowManager.LayoutParams bp, boxLp;
  boolean panelOn, boxOn, voice = true, busy;
  volatile boolean auto;
  TextToSpeech tts;
  final Runnable hideBox = () -> { if (boxOn && wm != null) { try { wm.removeView(box); } catch (Exception e) {} } boxOn = false; };

  @Override public IBinder onBind(Intent i) { return null; }

  @Override public int onStartCommand(Intent in, int f, int id) {
    if (wm != null) return START_STICKY;
    sp = getSharedPreferences("nexus", MODE_PRIVATE);
    wm = (WindowManager) getSystemService(WINDOW_SERVICE);
    wm.getDefaultDisplay().getRealMetrics(dm);
    startFg();
    try { setupCapture(); } catch (Exception e) { stopSelf(); return START_NOT_STICKY; }
    tts = new TextToSpeech(this, s -> { if (s == TextToSpeech.SUCCESS) tts.setLanguage(new Locale("pt", "BR")); });
    ui.post(this::buildUi);
    return START_STICKY;
  }

  void startFg() {
    NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
    if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(new NotificationChannel("nx", "NEXUS", NotificationManager.IMPORTANCE_LOW));
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "nx") : new Notification.Builder(this);
    Notification n = b.setContentTitle("NEXUS ativa").setContentText("Bolinha flutuante ligada").setSmallIcon(android.R.drawable.ic_menu_view).build();
    if (Build.VERSION.SDK_INT >= 29) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
    else startForeground(7, n);
  }

  void setupCapture() {
    MediaProjectionManager m = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
    mp = m.getMediaProjection(resCode, resData);
    mp.registerCallback(new MediaProjection.Callback() {
      @Override public void onStop() { ui.post(() -> stopSelf()); }
    }, ui);
    int w = dm.widthPixels / 2, h = dm.heightPixels / 2;
    ir = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2);
    vd = mp.createVirtualDisplay("nx", w, h, dm.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, ir.getSurface(), null, null);
    ir.setOnImageAvailableListener(r -> {
      Image im = null;
      try {
        im = r.acquireLatestImage();
        if (im == null) return;
        long t = System.currentTimeMillis();
        if (t - lastT < 600) return;
        lastT = t;
        Image.Plane p = im.getPlanes()[0];
        ByteBuffer bb = p.getBuffer();
        int rs = p.getRowStride(), ps = p.getPixelStride();
        Bitmap bm = Bitmap.createBitmap(rs / ps, im.getHeight(), Bitmap.Config.ARGB_8888);
        bm.copyPixelsFromBuffer(bb);
        last = Bitmap.createBitmap(bm, 0, 0, im.getWidth(), im.getHeight());
        bm.recycle();
      } catch (Exception e) {
      } finally { if (im != null) im.close(); }
    }, ui);
  }

  int dp(int v) { return (int) (v * dm.density); }

  WindowManager.LayoutParams lp(int w, int h, int flags) {
    return new WindowManager.LayoutParams(w, h, Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE, flags, PixelFormat.TRANSLUCENT);
  }

  GradientDrawable shape(int color, boolean oval, int radius) {
    GradientDrawable g = new GradientDrawable();
    g.setShape(oval ? GradientDrawable.OVAL : GradientDrawable.RECTANGLE);
    g.setColor(color);
    if (!oval) g.setCornerRadius(radius);
    return g;
  }

  void buildUi() {
    int NF = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
    bubble = new TextView(this);
    bubble.setText("N");
    bubble.setTextColor(Color.BLACK);
    bubble.setTextSize(20);
    bubble.setTypeface(null, Typeface.BOLD);
    bubble.setGravity(Gravity.CENTER);
    bubble.setBackground(shape(0xFF00E5FF, true, 0));
    bubble.setAlpha(0.85f);
    bp = lp(dp(52), dp(52), NF);
    bp.gravity = Gravity.TOP | Gravity.START;
    bp.x = dp(8);
    bp.y = dp(200);
    bubble.setOnTouchListener(new View.OnTouchListener() {
      float dx, dy;
      int sx, sy;
      boolean mv;
      @Override public boolean onTouch(View v, MotionEvent e) {
        switch (e.getAction()) {
          case MotionEvent.ACTION_DOWN:
            dx = e.getRawX(); dy = e.getRawY(); sx = bp.x; sy = bp.y; mv = false;
            return true;
          case MotionEvent.ACTION_MOVE:
            float ax = e.getRawX() - dx, ay = e.getRawY() - dy;
            if (Math.abs(ax) + Math.abs(ay) > 12) mv = true;
            if (mv) { bp.x = sx + (int) ax; bp.y = sy + (int) ay; wm.updateViewLayout(bubble, bp); }
            return true;
          case MotionEvent.ACTION_UP:
            if (!mv) tap();
            return true;
        }
        return false;
      }
    });
    wm.addView(bubble, bp);
    boxLp = lp(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, NF | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
    boxLp.gravity = Gravity.TOP | Gravity.END;
    boxLp.x = dp(6);
    boxLp.y = dp(36);
  }

  void tap() {
    if (auto) { auto = false; setBubble(false); show("■ Modo automático parado."); return; }
    if (panelOn) hidePanel(); else showPanel();
  }

  Button btn(String t, Runnable r) {
    Button b = new Button(this);
    b.setText(t);
    b.setTextSize(13);
    b.setAllCaps(false);
    b.setTextColor(Color.WHITE);
    b.setBackground(shape(0xFF243056, false, dp(10)));
    b.setOnClickListener(v -> r.run());
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
    p.bottomMargin = dp(4);
    b.setLayoutParams(p);
    return b;
  }

  void showPanel() {
    panel = new LinearLayout(this);
    panel.setOrientation(LinearLayout.VERTICAL);
    panel.setBackground(shape(0xEE121830, false, dp(14)));
    panel.setPadding(dp(8), dp(8), dp(8), dp(8));
    String[][] P = {
      {"🎯 Melhor estratégia agora", "Analise esta partida e me dê a melhor estratégia para eu vencer agora."},
      {"🔍 O que está acontecendo?", "Descreva rapidamente o que está acontecendo na tela."},
      {"⚠ Perigos agora", "Quais são os maiores perigos ou ameaças nesta tela agora e como evitar?"},
      {"💡 Dica rápida", "Dê uma dica rápida e prática para este momento do jogo."},
      {"📝 Resumir a tela", "Resuma o conteúdo da tela em poucas palavras."}
    };
    for (String[] p : P) panel.addView(btn(p[0], () -> ask(p[1])));
    final Button vb = btn(voice ? "🔊 Voz ligada" : "🔇 Voz desligada", () -> {});
    vb.setOnClickListener(v -> { voice = !voice; vb.setText(voice ? "🔊 Voz ligada" : "🔇 Voz desligada"); if (!voice && tts != null) tts.stop(); });
    panel.addView(vb);
    if (sp.getBoolean("secreto", false)) panel.addView(btn("🎮 Jogar sozinho", () -> { hidePanel(); startAuto(); }));
    panel.addView(btn("✖ Fechar bolinha", () -> stopSelf()));
    WindowManager.LayoutParams l = lp(dp(210), WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
    l.gravity = Gravity.TOP | Gravity.START;
    l.x = Math.max(0, Math.min(bp.x + dp(58), dm.widthPixels - dp(216)));
    l.y = bp.y;
    wm.addView(panel, l);
    panelOn = true;
  }

  void hidePanel() {
    if (panelOn) { try { wm.removeView(panel); } catch (Exception e) {} panelOn = false; }
  }

  void setBubble(boolean on) {
    ui.post(() -> { if (wm == null || bubble == null) return; bubble.setText(on ? "■" : "N"); bubble.setBackground(shape(on ? 0xFFFF3B5C : 0xFF00E5FF, true, 0)); });
  }

  void show(String t) {
    ui.post(() -> {
      if (wm == null) return;
      if (box == null) {
        box = new TextView(this);
        box.setTextColor(Color.WHITE);
        box.setTextSize(12);
        box.setPadding(dp(8), dp(6), dp(8), dp(6));
        box.setMaxWidth((int) (dm.widthPixels * 0.45));
        box.setMaxLines(8);
        box.setBackground(shape(0xDD0A0E1A, false, dp(10)));
      }
      box.setText(t);
      if (!boxOn) { wm.addView(box, boxLp); boxOn = true; }
      ui.removeCallbacks(hideBox);
      ui.postDelayed(hideBox, 15000);
    });
  }

  void ask(String prompt) {
    hidePanel();
    if (busy) return;
    busy = true;
    show("⏳ Analisando…");
    new Thread(() -> {
      try {
        String r = vision(prompt, SYS, false).trim();
        show(r);
        if (voice && tts != null) tts.speak(r, TextToSpeech.QUEUE_FLUSH, null, "nx");
      } catch (Exception e) {
        show("⚠ " + e.getMessage());
      } finally { busy = false; }
    }).start();
  }

  String post(String url, String key, String body, boolean gem) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
    c.setRequestMethod("POST");
    c.setDoOutput(true);
    c.setConnectTimeout(20000);
    c.setReadTimeout(60000);
    c.setRequestProperty("Content-Type", "application/json");
    if (gem) c.setRequestProperty("x-goog-api-key", key);
    else if (!key.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + key);
    OutputStream os = c.getOutputStream();
    os.write(body.getBytes("UTF-8"));
    os.close();
    int code = c.getResponseCode();
    InputStream in = code < 400 ? c.getInputStream() : c.getErrorStream();
    ByteArrayOutputStream bo = new ByteArrayOutputStream();
    byte[] buf = new byte[4096];
    int n;
    while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
    String s = bo.toString("UTF-8");
    if (code >= 400) throw new Exception("Erro " + code + ": " + (s.length() > 160 ? s.substring(0, 160) : s));
    return s;
  }

  String vision(String prompt, String sys, boolean json) throws Exception {
    Bitmap b = last;
    if (b == null) throw new Exception("Ainda sem imagem da tela. Tente de novo.");
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    b.compress(Bitmap.CompressFormat.JPEG, 60, o);
    String img = Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP);
    String prov = sp.getString("prov", "gemini"), key = sp.getString("key", ""), model = sp.getString("modelo", ""), url = sp.getString("url", "");
    JSONObject body = new JSONObject();
    if (prov.equals("gemini")) {
      body.put("systemInstruction", new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", sys))));
      JSONArray parts = new JSONArray().put(new JSONObject().put("text", prompt))
          .put(new JSONObject().put("inline_data", new JSONObject().put("mime_type", "image/jpeg").put("data", img)));
      body.put("contents", new JSONArray().put(new JSONObject().put("role", "user").put("parts", parts)));
      JSONObject gc = new JSONObject().put("temperature", 0.4);
      if (json) gc.put("responseMimeType", "application/json");
      body.put("generationConfig", gc);
      String r = post("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent", key, body.toString(), true);
      return new JSONObject(r).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text");
    }
    JSONArray content = new JSONArray().put(new JSONObject().put("type", "text").put("text", prompt))
        .put(new JSONObject().put("type", "image_url").put("image_url", new JSONObject().put("url", "data:image/jpeg;base64," + img)));
    body.put("model", model).put("max_tokens", 600).put("messages", new JSONArray()
        .put(new JSONObject().put("role", "system").put("content", sys))
        .put(new JSONObject().put("role", "user").put("content", content)));
    String r = post(url.replaceAll("/$", "") + "/chat/completions", key, body.toString(), false);
    return new JSONObject(r).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
  }

  void startAuto() {
    if (auto) return;
    if (NexusAccessibility.instance == null) { show("⚠ Ative 'NEXUS' em Configurações > Acessibilidade para o modo automático."); return; }
    auto = true;
    setBubble(true);
    show("🎮 Jogando sozinho. Toque na bolinha vermelha para parar.");
    new Thread(() -> {
      String lastAct = "nenhuma";
      int n = 0;
      while (auto && n < 300) {
        try {
          if (last == null) { Thread.sleep(1000); continue; }
          String lic = sp.getString("licoes", "");
          String p = "Você está jogando este jogo pela tela. Escolha UMA ação agora. Responda SOMENTE JSON: "
              + "{\"acao\":\"toque|deslizar|esperar\",\"x\":0-100,\"y\":0-100,\"x2\":0-100,\"y2\":0-100,\"ms\":duracao,\"motivo\":\"curto\",\"licao\":\"o que aprendeu com um erro (vazio se nada)\"}. "
              + "x e y são % da imagem. Objetivo: vencer do jeito mais eficiente. Ação anterior: " + lastAct
              + ". Se a ação anterior não adiantou ou causou perda, mude de estratégia. Lições já aprendidas:\n" + lic;
          String raw = vision(p, SYS_PLAY, true);
          int i = raw.indexOf('{'), k = raw.lastIndexOf('}');
          JSONObject j = new JSONObject(raw.substring(i, k + 1));
          String ac = j.optString("acao", "esperar");
          float x = (float) (j.optDouble("x", 50) * dm.widthPixels / 100.0), y = (float) (j.optDouble("y", 50) * dm.heightPixels / 100.0);
          float x2 = (float) (j.optDouble("x2", j.optDouble("x", 50)) * dm.widthPixels / 100.0), y2 = (float) (j.optDouble("y2", j.optDouble("y", 50)) * dm.heightPixels / 100.0);
          NexusAccessibility a = NexusAccessibility.instance;
          if (a == null) { show("⚠ Acessibilidade desligada."); break; }
          if (ac.equals("toque")) a.gesture(x, y, x, y, 60);
          else if (ac.equals("deslizar")) a.gesture(x, y, x2, y2, Math.max(120, Math.min(1500, j.optLong("ms", 400))));
          String motivo = j.optString("motivo", "");
          lastAct = ac + " (" + motivo + ")";
          show("🎮 " + lastAct);
          String l = j.optString("licao", "").trim();
          if (!l.isEmpty() && !lic.contains(l)) {
            String[] ls = (lic + "• " + l + "\n").split("\n");
            StringBuilder sb = new StringBuilder();
            for (int q = Math.max(0, ls.length - 12); q < ls.length; q++) sb.append(ls[q]).append("\n");
            sp.edit().putString("licoes", sb.toString()).apply();
          }
          n++;
          Thread.sleep(500);
        } catch (Exception e) {
          show("⚠ " + e.getMessage());
          try { Thread.sleep(2500); } catch (Exception ignored) {}
        }
      }
      auto = false;
      setBubble(false);
    }).start();
  }

  @Override public void onDestroy() {
    auto = false;
    ui.removeCallbacksAndMessages(null);
    if (wm != null) {
      try { if (panelOn) wm.removeView(panel); } catch (Exception e) {}
      try { if (boxOn) wm.removeView(box); } catch (Exception e) {}
      try { if (bubble != null) wm.removeView(bubble); } catch (Exception e) {}
    }
    panelOn = false;
    boxOn = false;
    try { if (vd != null) vd.release(); if (ir != null) ir.close(); if (mp != null) mp.stop(); } catch (Exception e) {}
    if (tts != null) tts.shutdown();
    wm = null;
    super.onDestroy();
  }
}
