# TextStories

TextStories is an Android app for creating and playing the funny fake text-message conversations that are popular in reels and short videos. You describe a story in a prompt, the app writes the chat script, and a built-in player plays it back as an animated chat.

Built for the **#BuildHybridAI 2026** hackathon: *build a generative AI app with Firebase AI Logic that runs AI on-device when it can and taps the cloud when it needs to.*

## Features

- **Prompt-driven editing.** Describe a story or a change ("make the reply funnier", "add a group chat with three friends") and the changes are applied straight away. Every AI change is one undo step.
- **Hybrid AI.** Short edits to an existing script and all content moderation run on the on-device Gemini Nano model when the device supports it; new stories are written by a cloud Gemini model with function calling. Each side is the fallback of the other.
- **Safe content only.** Prompts and generated text are both moderated. Unsafe requests are rejected outright, and moderation fails closed.
- **Script format.** A versioned JSON format with ten scene types: message, delay, typing, reaction, zoom, shake, read receipt, date divider, system notice and deleted message.
- **One player.** The same player component runs the editor preview and the read-only player. It plays every script version up to the one the app supports.
- **Sharing.** Share a script as a `.json` file or as a `textstories://script/{id}` link. Scripts are private by default; publishing makes a public copy and lets you leave your email out.
- **Sync.** Scripts live in a local Room database and sync to Firestore. Conflicts are resolved by last-modified time, and deletions propagate across devices.
- **Google sign-in** is required.

## How the AI works

Script edits are exposed as tools (`update_properties`, `add_scene`, `update_scene`, `remove_scene`, `move_scene`), the same operations the UI uses.

- The cloud model calls the tools through function calling and gets error feedback to correct its calls.
- The on-device model cannot call functions, so it answers with structured JSON that lists the same tool calls, which are then run through the same tools.
- Flow: prompt -> moderation -> model -> tool calls on a copy of the script -> moderation of the generated text -> applied to the UI.

## Tech stack

Kotlin, Jetpack Compose with Material 3 and Material You colors, Navigation 3, Hilt, Room, kotlinx.serialization, Firebase AI Logic (hybrid inference), Firebase App Check, Firebase Authentication with Credential Manager, Cloud Firestore.

The code follows clean architecture with the repository pattern. Room is the single source of truth for the UI.

```
app/src/main/java/com/avinabadalal/textstories/
  domain/   script model, editing operations, player rules, repository and AI interfaces
  data/     Room, Firestore, sync, Firebase AI Logic and auth implementations
  ui/       Compose screens: sign-in, script list, editor, player, sharing
  di/       Hilt modules
```

## Setup

You need your own Firebase project.

1. Create a Firebase project and register an Android app with the package `com.avinabadalal.textstories`. Add your debug keystore's SHA-1 and SHA-256 fingerprints.
2. Download `google-services.json` into `app/`. It is git-ignored, so every clone needs its own.
3. Enable **Authentication -> Google** sign-in.
4. Create a **Cloud Firestore** database and publish `firestore.rules`.
5. Enable **AI Logic** with the Gemini Developer API (free tier).
6. Enable **App Check** for the app. The app uses the App Check debug provider: run a debug build, copy the debug token from Logcat (`DebugAppCheckProvider`) and register it under App Check -> Manage debug tokens.
7. Open the project in Android Studio and run it on a device or emulator (Android 13+). On-device AI additionally needs a [supported device](https://developers.google.com/ml-kit/genai/prompt/android); without one the app uses the cloud model.

## Notes

- This is a hackathon project and is not distributed through Google Play. Because of that App Check uses the debug provider, which is meant for development; a production release would need Play Integrity attestation.
- The on-device inference API of Firebase AI Logic is experimental.
