# AI Relay

Open-source native Android (**Kotlin + Jetpack Compose + Material 3**) workstation that opens right away with **no forced login**.

## What Works Immediately (Zero Accounts Required)

- **Keyless All-in-One Chat & Web Relay**: Chat natively with Gemini when Firebase is configured, or pick any **Claude, ChatGPT, GPT-6.3 Astra (Codex), Gemini, or Grok** model from a searchable live-synced catalog (`GET https://openrouter.ai/api/v1/models`, no key needed). Without an API key, **WEB** mode copies your contextual prompt, opens your signed-in web tab, and lets you **Save Reply** right back into the unified thread.
- **Voice Dictation & Audio Read-Aloud**: Tap the **Mic** button in the Chat composer to dictate prompts via on-device speech recognition (runtime `RECORD_AUDIO` permission with system recognizer fallback), and tap the **speaker** icon on any assistant reply to listen via Android Text-to-Speech.
- **Persistent AI WebView Relay Tabs**: ChatGPT, Claude, DeepSeek, Grok, Qwen, and custom `https://` AI links with on-device `CookieManager` persistence, strict `intent://` / non-`https://` redirect blocking, a **Copy & Next** relay bar, and standard Android WebView User-Agent (zero spoofing). Gemini stays on native streaming or secure Chrome Custom Tabs.
- **Effort Selector, Gemini Task Mode & Honest Usage Meter**: Switch reasoning **Effort** (`Low` / `Medium` / `High`) in Chat and Team pipelines. When Gemini is selected, toggle **Task Mode** to get structured Goal Summary, `[ ]` Action Checklist, Risks, and one-tap **Copy Checklist**. Session and per-message usage pills show exact OpenRouter token counts when reported, or clearly labeled `~est` local estimates.
- **3-Step Team Pipeline Timeline**: Chain Claude → ChatGPT → Gemini (or optional `$0` `:free` models) across a connected vertical timeline with progress bar, Effort controls, per-step token/latency badges, tap-to-build prompt starters, and a **Final Team Output** summary card with **Copy Final** and **Share**.
- **Optional OpenRouter API & `$0` Routers**: Free agent routers start **OFF by default** in Settings for a clean UI. Add your own OpenRouter key (encrypted on-device with Android Keystore AES-GCM, excluded from cloud backup) to enable direct API streaming and **3× `$0` parallel compare**.
- **3D Studio + Blender 4.x+ Exporter**: Touch-orbit 3D viewport with per-object Principled BSDF materials (color, metallic, roughness, clearcoat/coat weight, emission), smooth shading, bevel/subdivision modifiers, 3-point lighting, viewport-matched camera, Cycles / EEVEE Next presets, and PNG / `.glb` / `.blend` export. Run headlessly with:
  ```bash
  blender --background --python scene.py
  ```
- **Video Timeline Editor**: Zero-permission Android Photo Picker import, clip reordering, trims, playback speed, burned-in captions, ExoPlayer preview, and **real playable H.264/AAC `.mp4` export** via Jetpack Media3 Transformer.

## Install the APK (No Android Studio Needed)

1. Open the **Actions** tab on this GitHub repository.
2. Select the latest successful **Build Android APK** workflow run.
3. Download the **`ai-relay-debug-apk`** artifact, unzip it, and install the `.apk` on your Android device.

For signed release builds in your own fork, add three optional repository secrets: `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD`.

## Optional: Connect Your Own Firebase Project (Login, Sync & Gemini)

Firebase is completely optional. Without `google-services.json`, the app runs locally without crashing and disables only Google Sign-In, Firestore preference sync, and keyless Gemini (`Firebase.ai`).

1. Create a project in the [Firebase Console](https://console.firebase.google.com/) and register an Android app matching `applicationId` in `app/build.gradle.kts`.
2. Add your debug (and release) SHA-1 / SHA-256 fingerprints, then download `google-services.json` into `app/google-services.json` (gitignored so your config stays private).
3. Copy `docs/firebase_applet_config.xml.example` to `app/src/main/res/values/firebase_applet_config.xml` and set `firestore_database_id` (use `(default)` for standard Firestore) and optional `recaptcha_site_key` for release App Check.
4. Enable **Google** under Authentication, create a **Firestore** database, and enable **Firebase AI Logic** if you want keyless Gemini streaming.
5. Deploy the included zero-trust rules:
   ```bash
   firebase deploy --only firestore:rules
   ```

## Privacy & Security

- No hardcoded API keys or built-in credentials.
- Optional OpenRouter keys are encrypted on-device with Android Keystore and never written to Firestore or backups.
- WebView cookies remain strictly on-device in Android `CookieManager`.
- External `intent://` redirects are blocked inside WebViews; User-Agent is never spoofed.
- Zero broad storage permissions (uses Android Photo Picker only).

## License

[MIT](LICENSE)
