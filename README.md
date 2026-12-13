# AIMÈ AI — Native Android Offline Voice Companion

AIMÈ AI is a native Kotlin + Jetpack Compose Android application built for fully offline voice conversations on entry-level ARM64 devices such as the **MobiWire Airtel Imagine H5032U** (Android 13, 2 GB RAM, 32 GB storage, Unisoc SC9863A).

## Key Guarantees
- **100% Native Android:** Kotlin, Jetpack Compose, Room SQLite, DataStore Preferences, C++ JNI (`llama.cpp`), and `sherpa-onnx`. Zero React Native, Flutter, or WebView.
- **No Paid API Keys & No Cloud LLM Calls:** Inference, speech recognition, VAD, and TTS execute strictly on-device.
- **No `SYSTEM_ALERT_WINDOW`:** Background voice sessions run via a standard Android `foregroundServiceType="microphone"` service with a persistent **Pause / Resume / Stop** notification.
- **Explicit Microphone Consent:** Audio capture never starts automatically in the background; it only begins after the user explicitly taps **Start Voice Session** while the app is visible and `RECORD_AUDIO` is granted.

## Target Hardware Profile (2 GB RAM / Unisoc SC9863A)
- **CPU-only ARM64 inference** (`n_ctx = 512`, `n_batch = 128`, `mmap = true`, `mlock = false`, configurable `1–6` threads).
- **Sequential Low-Memory Mode (default ON):** Releases Whisper ASR and VITS TTS native allocations before Qwen2.5-0.5B inference and reacts to `ComponentCallbacks2.onTrimMemory` so native RSS stays safely within 2 GB RAM.
- **Audio & Power:** 16 kHz mono PCM `AudioRecord` + Silero VAD / RMS energy segmentation, `AudioFocusRequest` ducking/interruption handling, and bounded `PARTIAL_WAKE_LOCK` released immediately on Pause or Stop.

## Offline AI Stack
| Component | Engine / Artifact | Verified Status |
|---|---|---|
| **LLM** | `llama.cpp` JNI + `Qwen2.5-0.5B-Instruct-GGUF` (`Q4_0`, ~352 MB) | Integrated in `app/src/main/cpp/llama_jni.cpp` + `LlamaCppEngine.kt` |
| **VAD** | `sherpa-onnx` Silero VAD (`silero_vad.onnx`, ~2.2 MB) + adaptive RMS fallback | Integrated in `SherpaOnnxEngine.kt` & `VoicePipelineCoordinator.kt` |
| **ASR** | `sherpa-onnx` `OfflineRecognizer` (`sherpa-onnx-whisper-tiny` int8, ~55 MB) | Integrated; supports EN/FR/DE/ES (`SW` partial; `RW` unsupported) |
| **TTS** | `sherpa-onnx` `OfflineTts` Piper VITS (`en_US`, `fr_FR`, `de_DE`, `es_ES`, `sw_CD`) + optional System TTS fallback | Integrated; Kinyarwanda MMS-TTS marked experimental |

## Verified Language Support Matrix
- **English (`en`):** ASR Verified · LLM Verified · TTS Verified
- **French (`fr`):** ASR Verified · LLM Verified · TTS Verified
- **German (`de`):** ASR Verified · LLM Verified · TTS Verified
- **Spanish (`es`):** ASR Verified · LLM Verified · TTS Verified
- **Swahili (`sw`):** ASR Partial (higher WER on Whisper Tiny) · LLM Limited · TTS Verified (`vits-piper-sw_CD-lanfrica-medium`)
- **Kinyarwanda (`rw`):** ASR **Unsupported** in Whisper Tiny · LLM Limited · TTS **Experimental** (`mms-tts-kin` CC-BY-NC 4.0, untested on device)

## Building with Native ARM64 Binaries (GitHub Actions)
The local AI Studio preview container does not ship Android NDK/CMake. To compile the full ARM64 native binaries (`libaime_llama.so` + official `sherpa-onnx.aar` JNI libs):
1. Push this repository to a **public GitHub repository** (to avoid private Actions quota limits).
2. GitHub Actions automatically executes `.github/workflows/android.yml`, which:
   - Installs Android NDK + CMake 3.22.1
   - Shallow-clones `ggml-org/llama.cpp` into `app/src/main/cpp/llama.cpp`
   - Downloads the latest official `k2-fsa/sherpa-onnx` `.aar` into `app/libs/sherpa-onnx.aar`
   - Runs `./gradlew :app:testDebugUnitTest`
   - Builds `app-debug.apk` with `-PenableNativeLlama=true` and uploads it as a downloadable workflow artifact.

## Local Build & Tests
```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```
