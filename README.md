# Wiz tiles

An Android app that puts your WiZ lights in the control center (Quick Settings). It has six
tiles you can set up in the app: power toggle, brightness steps, cycle through looks
(white tones, colors, WiZ scenes), or turn everything off.

It talks to the lights directly over your Wi-Fi (UDP port 38899). No cloud, no account.

## Get the APK (no Android Studio)

1. Unzip the file. Open the unzipped folder until you see `app`, `build.gradle.kts` and
   `settings.gradle.kts`. (If you see another folder with the same name inside, go into it.)
2. Go to github.com/new, type a name, click **Create repository**.
3. Click the **uploading an existing file** link. Select everything INSIDE the folder (not the
   folder itself), drag it into the page, wait until it finishes, then click **Commit changes**.
4. Click the **Actions** tab. Wait 3 to 6 minutes for a green check. (If nothing starts, click the
   workflow name, then **Run workflow**.)
5. When the check is green, open the repo's **Releases** page (right side of the repo page, or
   `github.com/<user>/<repo>/releases/latest`) and download `WizTiles.apk`. Best: open that page
   in the browser on the phone itself. Install it and allow "install unknown apps" if Android asks.

## Use it

1. Open the app. Make sure the phone is on the same Wi-Fi as your lights.
2. In the WiZ app, set Settings > Security to **Allow all controls** (once).
3. In Wiz tiles, tap **Find devices**. Rename them if you like.
4. Open the **Tiles** tab to set what each tile does.
5. Open your control center, tap the edit (pencil) button, and drag **Wiz tile 1** to **Wiz tile 6**
   into the panel.

Debug build, signed with the debug key. Fine for personal use, not for the Play Store.
