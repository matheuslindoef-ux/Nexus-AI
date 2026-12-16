#!/bin/bash
set -e
D=android/app/src/main/java/com/nexus/ai
R=android/app/src/main/res
M=android/app/src/main/AndroidManifest.xml
mkdir -p $D $R/xml
cp ./*.java $D/
cp accessibility_config.xml $R/xml/
cp nexus_strings.xml $R/values/
PERM=""
for p in SET_WALLPAPER SET_ALARM SYSTEM_ALERT_WINDOW FOREGROUND_SERVICE FOREGROUND_SERVICE_MEDIA_PROJECTION POST_NOTIFICATIONS; do
  PERM="$PERM<uses-permission android:name=\"android.permission.$p\"/>"
done
Q='<queries><intent><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent><package android:name="com.whatsapp"/><package android:name="com.whatsapp.w4b"/></queries>'
SV='<service android:name="com.nexus.ai.OverlayService" android:exported="false" android:foregroundServiceType="mediaProjection"/><service android:name="com.nexus.ai.NexusAccessibility" android:exported="true" android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE"><intent-filter><action android:name="android.accessibilityservice.AccessibilityService"/></intent-filter><meta-data android:name="android.accessibilityservice" android:resource="@xml/accessibility_config"/></service><service android:name="com.nexus.ai.NexusNotifListener" android:exported="true" android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"><intent-filter><action android:name="android.service.notification.NotificationListenerService"/></intent-filter></service>'
sed -i "s#<application#${PERM}${Q}<application#" $M
sed -i "s#</application>#${SV}</application>#" $M
echo "Manifesto ajustado"
