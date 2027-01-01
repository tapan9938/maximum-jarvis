# MAXIMUM JARVIS – Native Android

ଏହା ନୂଆ, ସ୍ୱତନ୍ତ୍ର Android Kotlin project. ପୁରୁଣା JARVIS project ଗୁଡ଼ିକୁ ଏହା ଛୁଏଁ ନାହିଁ।

## ଏହି starter build ରେ
- Android speech recognition ଦ୍ୱାରା `or-IN` voice input (ଫୋନ୍‌ର speech service Odia support କଲେ)
- Android Text-to-Speech ର Odia voice ଉପଲବ୍ଧ ଥିଲେ Odia reply, ନହେଲେ Hindi fallback
- YouTube / WhatsApp / browser launch
- Dialer, messaging app, alarm confirmation screen
- Accessibility service enable କଲେ back, home, scroll up/down ଓ visible text click command
- Configurable AI HTTP endpoint ଓ basic chat request

## Phone-only build path (Termux + GitHub Actions)
1. Android ରେ Termux install କରନ୍ତୁ (official F-Droid/GitHub release).
2. Termux ରେ:
   `pkg update -y && pkg install git gh unzip -y`
3. GitHub ରେ ନିଜ account login କରି ଏକ empty repository ତିଆରି କରନ୍ତୁ, ଉଦାହରଣ `maximum-jarvis`.
4. ZIP କୁ phone ର Download folder ରେ ରଖି unzip କରନ୍ତୁ. Termux ରୁ:
   `termux-setup-storage`
   `cd ~/storage/downloads`
   `unzip MAXIMUM-JARVIS-ANDROID-project.zip -d maximum-jarvis`
   `cd maximum-jarvis`
5. GitHub CLI login:
   `gh auth login`
6. Repository push (GitHub username/repo ନିଜ ଅନୁସାରେ):
   `git init`
   `git add .`
   `git commit -m "Initial Maximum JARVIS Android app"`
   `gh repo create maximum-jarvis --public --source=. --remote=origin --push`
7. GitHub repo → Actions → Build JARVIS APK → Run workflow. Push କଲେ workflow automatic ମଧ୍ୟ ଚାଲିବ.
8. Actions ର completed run → Artifacts → `maximum-jarvis-debug-apk` download → ZIP extract → `app-debug.apk` install.

## Permissions / limitations
- First launch ରେ microphone permission allow କରନ୍ତୁ.
- Phone control ପାଇଁ app ଭିତରେ ENABLE PHONE CONTROL ଦବାଇ Android Accessibility settings ରେ JARVIS enable କରନ୍ତୁ. ଏହା powerful permission; trusted own app ରେ ମାତ୍ର enable କରନ୍ତୁ.
- This starter does NOT implement an always-on wake word or lock-screen listening. Android restricts background microphone access; this requires a separately designed foreground microphone service, visible notification, and explicit user start.
- Accessibility commands are limited to back/home/scroll. Visible-text click support is in the service but not yet exposed as a complete natural-language workflow. It cannot bypass app security, banking/payment confirmations, or secure screens.
- AI chat depends on a compatible endpoint. The default URL is a previously used JARVIS server address and may not be live or use the same request/response schema. Change it in app settings if needed.
- The app does not silently send SMS or make calls; it opens Android's user-confirmation UI.
- APK is not prebuilt here; GitHub Actions builds it in the cloud from your phone. Debug APK is for personal testing, not Play Store release.
