# Text Stories

[![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)

Text Stories is an Android app for creating and playing the funny fake text-message conversations that are popular in reels and short videos. You describe a story in a prompt, the app writes the chat script, and a built-in player plays it back as an animated chat. You can export the story as a video, or share the script as a link so it can be replayed in the same app on other devices.

Built for the **#BuildHybridAI 2026** hackathon: *build a generative AI app with Firebase AI Logic that runs AI on-device when it can and taps the cloud when it needs to.*

**Demo video:** _link to be added_

## Basic features

- **Google sign-in** with online sync. Scripts live in a local Room database and sync to Firestore. Conflicts are resolved by last-modified time, and deletions propagate across devices.
- **Script creation** with ten scene types: message, delay, typing, reaction, zoom, shake, read receipt, date divider, system notice and deleted message. Scenes can be added, edited, reordered and deleted, with undo and redo.
- **Customizable appearance.** Choose a light or dark theme, the font size and the bubble colors of sent and received messages.
- **Participants and chat type.** Configure who takes part and choose between a single chat and a group chat. Group chats show sender names.
- **Script player.** Dry run a script while editing, or play your own and shared scripts in a read-only player. The same player component runs both and plays every script version up to the one the app supports.
- **Export to video.** Render any script to an MP4 (1080x1920, 30 fps, H.264) with the same timing as the player. It is saved to `Movies/Text Stories` and can be shared right away. A 78-second story renders in about 15 seconds on a recent phone.
- **Share links.** Share a script as a `.json` file or as an `https://text-stories-9e451.web.app/s/{id}` link that opens the app, or a web page with install instructions. Scripts are private by default. Publishing makes a public copy and lets you leave your email out.

## Pain points

In its crude form the app is already a decent platform for building fake chat stories. The catch is that you type every message and every effect scene by hand, fine tune the timing, and configure the chat until the script looks the way you want. You can get exactly what you want, but it takes a lot of manual effort, especially for a long conversation with typing indicators and delays between every message.

## How AI helps

AI removes most of that manual work. You describe the story in a sentence and the app writes the whole script, including pacing and effects. You then refine it by talking to it ("make the reply funnier", "rename Sam to Alex", "switch to dark theme") instead of tapping through forms. Small structural edits run on the phone itself, and larger writing tasks go to a more capable cloud model.

## AI features

- **Generate with AI.** Create a whole new script from the script list screen in the same chat sheet as the editor. Describe the story, answer any question the AI asks, and the finished script opens in the editor.
- **AI chat with memory.** In the editor, a bottom-sheet chat remembers the conversation, so you can say "make that funnier". Every AI change is applied straight away and is one undo step.
- **Questions with suggested answers.** When a request is too vague, the model asks one short question with suggested answers. Tapping an answer sends it back.
- **Short summaries.** Each reply is a one-line summary of what changed (details on tap) and says which model answered it, cloud or on-device.
- **Stored conversations.** The conversation with the AI is stored per script on the device. It is still there when you reopen the script, can be cleared from the chat, and is deleted with the script. It is not synced to the server and is not part of a shared script.
- **Comic pacing by default.** New conversations get a delay and a typing indicator after each message, sized to the message length (1 to 4 seconds), and at least 8 messages unless you ask for another length.
- **Hybrid routing.** Short edits that need no new wording (rename, move, delete, timing, theme) try the on-device model first. Writing a new story goes to the cloud model first. Each side is the fallback of the other.
- **AI activity panel.** For every request the app shows each stage (safety check of the prompt, writing, applying tool calls, safety check of the result), whether it ran on-device or in the cloud, the model name, and the tool calls that changed the script.
- **How AI is used screen.** It shows the on-device model state, the models in use and the routing rules.

## Considerations for LLMs

- **Prompt safety check.** Every prompt is checked before a model writes anything. Unsafe requests are rejected outright.
- **Content moderation.** The generated text is checked again before it reaches the script. This covers messages, names, participants and the questions the model asks.
- **Fail closed.** If a text cannot be checked, nothing is returned.
- **Instructions inside text are ignored.** The moderator treats the checked text only as material to review. The same goes for the user's request in the writing prompt.
- **Safe edits.** Tool calls run on a copy of the script and are applied only after the result passes moderation. Calls that do not apply are skipped, and the model can see errors and correct itself.

## AI usecase summary

AI is used for more than generating content. The app also gives LLMs a platform to interact with. Every script operation the UI uses is exposed as a tool (`update_properties`, `add_scene`, `update_scene`, `remove_scene`, `move_scene`, `rename_participant`), and the model can also call `ask_user` to put a question to the user. Because the model drives the same operations as the UI, almost anything you can do by hand can be done with a prompt.

Flow: prompt -> moderation -> model -> tool calls on a copy of the script -> moderation of the generated text -> applied to the UI.

- The cloud model calls the tools through function calling. Every tool result, or error, goes back to the model, which can correct a call or continue with more (for example, add the messages after it set the participants).
- Conversation context is sent as a text transcript on every turn, together with the current script, so manual edits and undo never leave the model with a stale script. Only the last 12 messages are sent, and rejected or failed requests are left out.
- The on-device model is single-turn and cannot call functions. It only gets the last few messages as plain text and is told to answer with a JSON list of the same tool calls, which are then run through the same tools. Small models are not fully reliable, so each attempt has a time limit, a bad answer gets one stricter retry, the calls are checked on a scratch copy first, and the cloud model takes over if it still fails. When the user is answering a question, the cloud model goes first.

## Firebase AI Logic

All AI work is done with Firebase AI Logic. Hybrid inference lets the same app call Gemini Nano on the device or a Gemini model in the cloud. The table shows what is done, where in the code and where it runs.

| What | Where in the code | Runs |
|---|---|---|
| Safety check of prompts and generated text, answered as a plain `true` or `false` | `data/ai/FirebaseContentModerator.kt` | On-device first (`InferenceMode.PREFER_ON_DEVICE`), cloud fallback |
| Short edits of an existing script, answered as structured JSON that lists tool calls | `data/ai/OnDeviceEditBackend.kt` | On-device (`ONLY_ON_DEVICE`) |
| Writing a new story and larger edits through function calling | `data/ai/CloudToolBackend.kt` | Cloud |
| Model creation, hybrid `OnDeviceConfig`, function declarations | `data/ai/AiModels.kt`, `data/ai/ToolSpecs.kt` | |
| Routing, fallback between the two sides, moderation of input and output | `data/ai/DefaultAiScriptAssistant.kt` | |
| On-device model status and download | `data/ai/OnDeviceModelManager.kt` | |

## Other Firebase products used

- **Authentication** for Google sign-in (`data/auth/`).
- **Cloud Firestore** for private script sync and the public copies of shared scripts (`data/remote/`, `data/script/`).
- **App Check** (`TextStoriesApplication.kt`).
- **Remote Config** for AI settings that change without an app release (`data/ai/AiSettings.kt`).
- **Hosting** for the share link landing page and the App Links verification file (`hosting/`).

## App Check

AI Logic, Authentication and Firestore all run with App Check in enforced mode. The app uses the App Check debug provider. A fixed debug token was generated and registered in the Firebase console, and it ships inside the demo APK, so the APK works on any device without registering a token per device. See "Build a shareable APK" below.

## Remote Config

These parameters change AI behavior without an app release. Each has an in-app default.

| Parameter | Default | Meaning |
|---|---|---|
| `ai_enabled` | `true` | Kill switch for all AI features |
| `ai_cloud_model` | `gemini-3.5-flash-lite` | Cloud model that writes and edits scripts |
| `ai_cloud_lite_model` | `gemini-3.5-flash-lite` | Cloud model for moderation and as the cloud side of hybrid calls |
| `ai_on_device_edit_model` | `stable` | On-device model variant for short edits: `stable`, `preview` or `preview_fast`. Which variants exist depends on the device, and an unavailable one is skipped and the cloud model is used |
| `ai_short_edit_max_length` | `200` | Longest prompt, in characters, that counts as a short edit and tries on-device first (only edits that need no new wording, text writing goes to the cloud first) |

## Tech stack

Kotlin, Jetpack Compose with Material 3, Media3 Transformer (video export) and Material You colors, Navigation 3, Hilt, Room, kotlinx.serialization, Firebase AI Logic (hybrid inference), Firebase App Check, Firebase Remote Config, Firebase Authentication with Credential Manager, Cloud Firestore.

The code follows clean architecture with the repository pattern. Room is the single source of truth for the UI.

```
app/src/main/java/com/avinabadalal/textstories/
  domain/   script model, editing operations, player rules, repository and AI interfaces
  data/     Room, Firestore, sync, Firebase AI Logic and auth implementations
  ui/       Compose screens: sign-in, script list, editor, player, sharing, AI status
  di/       Hilt modules
```

## Run it yourself

The app talks to Firebase, so you need your own Firebase project. The build fails without `app/google-services.json`, which is git-ignored.

1. Create a Firebase project and register an Android app with the package `com.avinabadalal.textstories`. Add your debug keystore's SHA-1 and SHA-256 fingerprints.
2. Download `google-services.json` into `app/`.
3. Enable **Authentication -> Google** sign-in.
4. Create a **Cloud Firestore** database and publish `firestore.rules`.
5. Enable **AI Logic** with the Gemini Developer API (free tier). If you use the Agent Platform (Vertex AI) backend instead, change `GenerativeBackend.googleAI()` to `vertexAI()` in `AiModels.kt`.
6. Enable **App Check** for the app. The app uses the App Check debug provider: run a debug build, copy the debug token from Logcat (`DebugAppCheckProvider`) and register it under App Check -> Manage debug tokens. Firebase AI Logic enforces App Check, so AI calls fail until the token is registered.
7. Optional: create the Remote Config parameters.
8. Open the project in Android Studio and run it on a device or emulator (Android 13+) with Google Play services and a Google account.

On-device AI needs a [supported device](https://developers.google.com/ml-kit/genai/prompt/android) with Gemini Nano. Without one the app transparently uses the cloud models, and the "How AI is used" screen says so.

## Share links

Shared scripts use Android App Links: `https://<project-id>.web.app/s/{id}`. The `hosting/` folder is the Firebase Hosting site behind them: a landing page for people without the app, and `.well-known/assetlinks.json`, which lets Android verify the link and open the app directly.

1. In `hosting/.well-known/assetlinks.json`, list the SHA-256 fingerprint of every keystore that signs a build (`keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android`).
2. Set `APK_URL` in `hosting/index.html` to where the APK can be downloaded.
3. Deploy with `firebase deploy --only hosting`.
4. If you use a different project or domain, change `SHARE_LINK_HOST` in `SharedScriptRepository.kt` and the host in `AndroidManifest.xml`.

## Build a shareable APK

The `demo` build type produces an APK that works on any device without registering a per-device App Check token:

1. In **App Check -> Manage debug tokens**, add a token of your choice (a random UUID).
2. Put the same value in `local.properties` as `appCheckDebugToken=<token>` (or pass `-PappCheckDebugToken=<token>`).
3. Run `./gradlew assembleDemo`. The APK is written to `app/build/outputs/apk/demo/text-stories.apk`.

The token is compiled into the APK, so anyone holding it can extract the token. Delete it from the console when you stop sharing the build. The build is debuggable and signed with your debug keystore, so the SHA-1 registered for Google Sign-In must be that keystore's.

## Roadmap

- **Watermark on exported videos.** Show the app's mark on every exported video, so viewers know the chat is not real and was made for entertainment only.
- **Safety check before export.** Text written by hand is not moderated today, because only AI-generated text is checked. Before a video is exported (and before a script is published), run the same moderation over every message so that nobody can use the app to render harmful content by typing it manually.

## Notes

- This is a hackathon project and is not distributed through Google Play. Because of that App Check uses the debug provider, which is meant for development. A production release would need Play Integrity attestation.
- The on-device inference API of Firebase AI Logic is experimental.

## License

[Apache License 2.0](LICENSE)
