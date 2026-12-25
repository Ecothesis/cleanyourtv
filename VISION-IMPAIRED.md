# CleanYourTV – vision-impaired prototype

An accessibility-focused experimental branch of CleanYourTV for people who navigate a television by remote and benefit from spoken feedback or a conspicuous focus indicator. It builds on Gathin's MIT-licensed original project.

## What is included

- A thick pink outline with a dark contrasting edge around the selected application.
- Spoken app names and top-bar controls, with an on-screen Speech switch. The launcher uses Android text-to-speech.
- Highlight Weather and press OK. Choose **Use my approximate location** to request a one-time network location from Android, or search for a town or city. The spoken keyboard reads each focused key and offers Delete and Read back. Search by town or city name. The launcher speaks the matching places and saves your choice on this TV. It shows current conditions and today’s high, and also reads tomorrow’s forecast aloud. Open-Meteo receives the search text and the selected place’s coordinates. The forecast uses the local time zone and requires location permission only for the automatic option. Approximate location is rounded to roughly a kilometre before it is saved and used for forecasts.
- Antenna TV as the first tile on the tested MediaTek-based television. Three vendor utility tiles (RemoteOTA, Wi-Fi Display Sink and MultiMediaPlayer) are hidden from the launcher.
- Optional operation as an accessible Home screen on Google TV, using the existing Home button accessibility service to redirect the stock Home screen. The configured power-on behavior returns to this launcher when the screen wakes.

## Build a test APK

Use Java 17, Gradle 8.9, Android SDK platform 34 and build tools 34.0.0. From the repository root:

```sh
cd launcher
./gradlew assembleDebug
```

The APK is at `launcher/app/build/outputs/apk/debug/app-debug.apk` relative to the repository root.

## Preview on a TV

With ADB paired and connected to the intended TV, use the following commands from the repository root. Replace the device address with the TV's current wireless debugging address.

```sh
adb -s <tv-address> install -r launcher/app/build/outputs/apk/debug/app-debug.apk
adb -s <tv-address> shell am start -n com.gathin.tvhome/.MainActivity
```

Open the TV's Accessibility settings and enable this application's **Home button** service if you want Home redirection. The service observes window changes and remote keys to perform the redirect. To restore normal Home behavior, turn off the Home button service. The original Google TV launcher and system components remain installed and enabled when using this preview method.

Avoid the upstream full debloat and launcher-replacement procedure when you only want to preview this build.

## Prototype status

Built and tested on a 2K Blaupunkt Google TV running Android 14 (SDK 34). Verified launcher display, visible pink selection, spoken-focus events, weather retrieval, redirection after a Home press and return to the launcher when waking from standby. A full cold boot, other TV models, all physical remote keys and comprehensive screen reader compatibility need further testing.

The upstream project and licence are retained. This branch adds network access for the optional weather feature and changes defaults for the prototype; it is an independent accessibility experiment.

## Australian edition

The `vision-impaired-au` branch contains a fixed initial order for Antenna TV, Netflix, Prime Video, YouTube, YouTube Music, Spotify, SBS On Demand, ABC iview, 7plus, 9Now and 10 (formerly 10 Play). Uninstalled streaming services appear as clearly labelled installation shortcuts that open Google Play. Installing compatible apps replaces the shortcut with the regular app tile. Other compatible installed TV apps are also discoverable. The two experimental launchers used on the test device are hidden by default.

The installation shortcut was tested on the unsigned-in Blaupunkt and opened Google Play's sign-in screen. Installation and streaming while signed in remain to be tested.
