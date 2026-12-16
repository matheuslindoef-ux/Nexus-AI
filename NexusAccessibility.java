package com.nexus.ai;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.graphics.Path;
import android.view.accessibility.AccessibilityEvent;

public class NexusAccessibility extends AccessibilityService {
  static volatile NexusAccessibility instance;

  @Override protected void onServiceConnected() { instance = this; }
  @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
  @Override public void onInterrupt() {}
  @Override public boolean onUnbind(Intent i) { instance = null; return super.onUnbind(i); }

  void gesture(float x, float y, float x2, float y2, long d) {
    Path p = new Path();
    p.moveTo(x, y);
    if (x2 != x || y2 != y) p.lineTo(x2, y2);
    dispatchGesture(new GestureDescription.Builder()
        .addStroke(new GestureDescription.StrokeDescription(p, 0, d)).build(), null, null);
  }
}
