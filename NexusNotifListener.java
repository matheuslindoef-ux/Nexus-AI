package com.nexus.ai;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.LinkedHashMap;

public class NexusNotifListener extends NotificationListenerService {
  static class Msg {
    String contato, texto, key;
    Notification.Action acao;
  }

  static final LinkedHashMap<String, Msg> MSGS = new LinkedHashMap<>();

  @Override
  public void onNotificationPosted(StatusBarNotification sbn) {
    String pk = sbn.getPackageName();
    if (!"com.whatsapp".equals(pk) && !"com.whatsapp.w4b".equals(pk)) return;
    Notification n = sbn.getNotification();
    if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
    Bundle e = n.extras;
    CharSequence ti = e.getCharSequence(Notification.EXTRA_TITLE);
    CharSequence tx = e.getCharSequence(Notification.EXTRA_TEXT);
    if (ti == null || tx == null) return;
    Notification.Action ac = null;
    if (n.actions != null) {
      for (Notification.Action a : n.actions) {
        if (a.getRemoteInputs() != null && a.getRemoteInputs().length > 0) { ac = a; break; }
      }
    }
    Msg m = new Msg();
    m.contato = ti.toString();
    m.texto = tx.toString();
    m.key = sbn.getKey();
    m.acao = ac;
    synchronized (MSGS) {
      MSGS.remove(m.contato);
      MSGS.put(m.contato, m);
      while (MSGS.size() > 15) MSGS.remove(MSGS.keySet().iterator().next());
    }
  }

  @Override
  public void onNotificationRemoved(StatusBarNotification sbn) {
    synchronized (MSGS) {
      for (Msg m : MSGS.values()) {
        if (m.key != null && m.key.equals(sbn.getKey())) m.acao = null;
      }
    }
  }
}
