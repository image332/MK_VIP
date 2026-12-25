# MK VIP
# Setup (Realtime Database only)
1. In the Firebase console, create a project and a Realtime Database. Copy the database URL.
2. Open Realtime Database > Rules, paste database.rules.json, then Publish. Warning: anyone with the database URL can edit these settings. Set ".write" to false when you are not editing.
3. Put the URL in DB_URL (ExpiryDialog.java) and in config (admin/index.html).
4. Open admin/index.html in a browser and Save.
5. Build in Android Studio (Build > Build APK), or push to GitHub and let Actions build it.
