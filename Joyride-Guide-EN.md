# Joyride Orange 0.6.15 for Android

**[Download the signed APK](https://github.com/rordan-ai/rordan-ai.github.io/releases/download/joyride-v0.6.15/Joyride-Orange-0.6.15-release.apk?download=1)** · [Project home](README.md) · [עברית](Joyride-Guide-HE.md)

Joy takes voice instructions and can open apps, search, tap, scroll, type and read accessible text in a shared window. The examples below use Hebrew because the targeted reading commands are in Hebrew. Other spoken commands depend on your provider.

## Install and set up

Use an ARM64 phone with Android 14 or later. Only install an APK whose origin you trust. Revoke the install permission for your browser or file manager afterwards. Leave Play Protect enabled and investigate any block before proceeding. Android can update a compatible signed release in place. A debug build with its own package name can coexist with Joy. Stop the other build’s standby and check permissions, credentials and blocked apps separately.

Open **☰ → הפעלה ראשונית** for guided setup. On Samsung, check these nine items.

1. **App info** — open the three dots ⋮ at the top of Android’s App info page. If **Allow restricted settings** appears, review why access was restricted and proceed only if you trust the app. If absent, continue to Accessibility.
2. **Accessibility** — under Settings → Accessibility → Installed apps select **Joy · כתום** and enable the main service switch. The Shortcut switch only controls the shortcut. This service can read windows and operate apps on your behalf.
3. **Microphone and notifications** — allow Microphone while using Joy. Enable notifications so you can see active sessions and stop standby.
4. **Provider** — choose ChatGPT with a Skydive-enabled account for immediate start and the Microsoft voice option. The AI engine menu also offers Gemini Live, Gemini, Claude, OpenRouter and Ollama. You may need credentials or a server. Provider limits and charges may apply.
5. **Blocked apps** — in אפליקציות חסומות, check sensitive apps such as banking, payment and password managers and press שמירה to save. Other regular apps, including new ones, are available by default.
6. **Assistant** — for the side button, select Joy as the Digital assistant app. Check Settings → Advanced features → Side button and assign long press to your digital assistant if supported.
7. **Voice feedback** — under משוב קולי choose the built-in Hebrew voice, Android speech or [Microsoft Azure](#azure) with ChatGPT. Play a sample, save and start a new session. Direct Skydive audio, mute and Gemini Live do not use the local targeted reader.
8. **Immediate start** — optional for ChatGPT. With Joy set as assistant, notifications on, blocked apps reviewed and your phone unlocked, a side-button invocation or confirmed wake phrase can start sharing and control without another prompt. Someone else’s voice can trigger this.
9. **Wake phrase** — choose Joy and arm standby for one hour. Wait for readiness, go to the home screen and say **Hey Joy**. Detection runs locally. You may need to tap a notification if Joy is not the default assistant. Unlocking is still required. Standby can resume after a session until the original hour expires. Check App info → Battery if Android interrupts standby.

## Azure

In ChatGPT mode open **☰ → משוב קולי → Microsoft Azure · הילה בעברית**. Find the region and key for your Azure Speech resource under **Keys and Endpoint**. Enter the region code in **Azure Region**, for example `northeurope` for North Europe. Leave out the endpoint URL. Enter the corresponding key on the device in **Azure Speech Key**, test Hila with **בדיקת קול הילה מול Azure**, tap **שמירה** and start a new session. The same screen lets you remove the key.

The sample tests speech output. During use Microsoft receives speech clips for transcription and text for synthesis. Charges may apply. Joy can try local speech output if playback fails. Transcription failures can still prevent a request from being recognized.

## Give a command or ask for a reading

Tap **Start** and check what will be shared before confirming. Try **״כנסי לוויז״** to open Waze. A spoken acknowledgement describes the recognized intention. Check the result separately.

For spoken reading, keep the requested content visible in an allowed app and avoid switching windows. With an active voice, Joy reads a recognized request aloud without displaying the selected message as a text reply. In ChatGPT mode this requires a transcript from Skydive or Azure.

| Say in Hebrew | Requested item |
|---|---|
| הקרא לי את ההודעה שלפני האחרונה | Second-to-last visible text message in an open chat |
| הקריאי לי את ההודעה השלישית מלמטה | Third visible message from the bottom |
| הקרא לי את ההודעה האחרונה מדורית | Last visible message identified as Dorit’s |
| הקרא לי את הכותרת הראשונה מלמעלה בפייסבוק | First accessible headline or opening line, up to 220 characters |

In an open chat, “last” counts from the bottom. In a conversation list, “last” starts with the top preview. Pinned items can affect that order. The reader does not scroll automatically. Scroll to show the item and try again if needed. Text embedded in an image, input fields, protected content and text hidden from Android accessibility may be unavailable.

## Privacy and stopping

Depending on the engine, window images, audio or transcripts may reach a provider. Actions can occur without further confirmation. Allowed windows can show sensitive previews. The floating mute button pauses the microphone. Muting replies leaves the microphone active. Press **Stop** or use the session notification to stop sharing. Locking the phone ends the session. Sessions last up to ten minutes. Stop wake standby separately using its notification.

[English video](Joyride-Guide-EN.mp4?raw=true) · [Captions](Joyride-Guide-EN.srt) · [Source](source) · [Credits and licenses](README.md)

Independent project for personal, noncommercial use, based on [Joyride by Thomas Dimson and contributors](https://github.com/fundotinc/joyride). No official affiliation with OpenAI.
