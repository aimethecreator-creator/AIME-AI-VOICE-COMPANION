# Model & Engine Licenses and Attributions

AIMÈ AI uses open-source inference engines and downloadable offline models. Verify each model's license before commercial redistribution.

## Inference Engines
1. **llama.cpp** — MIT License  
   Repository: https://github.com/ggml-org/llama.cpp
2. **sherpa-onnx** — Apache License 2.0  
   Repository: https://github.com/k2-fsa/sherpa-onnx
3. **ONNX Runtime** (bundled in `sherpa-onnx` Android AAR) — MIT License  
   Repository: https://github.com/microsoft/onnxruntime

## Downloadable Offline Models
1. **Qwen2.5-0.5B-Instruct-GGUF (`qwen2.5-0.5b-instruct-q4_0.gguf`)**  
   - Source: https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF  
   - License: **Apache License 2.0**
2. **Silero VAD (`silero_vad.onnx`)**  
   - Source: https://github.com/k2-fsa/sherpa-onnx/releases/tag/asr-models  
   - License: **MIT License**
3. **Whisper Tiny Multilingual (`sherpa-onnx-whisper-tiny.tar.bz2`)**  
   - Upstream: OpenAI Whisper (`tiny`), converted to int8 ONNX by `k2-fsa/sherpa-onnx`  
   - License: **MIT License**
4. **Piper VITS Voices (`vits-piper-*`)**  
   - `en_US-lessac-low`: **MIT License**
   - `fr_FR-siwis-low`: **MIT / CC-BY-4.0** (SIWIS French corpus attribution)
   - `de_DE-thorsten-low`: **CC0-1.0**
   - `es_ES-carlfm-x_low`: **MIT License**
   - `sw_CD-lanfrica-medium`: **MIT / Lanfrica open voice attribution**
   - Source: https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models
5. **Meta MMS-TTS Kinyarwanda (Community ONNX, Experimental)**  
   - Upstream: `facebook/mms-tts-kin` / community ONNX conversion  
   - License: **CC-BY-NC-4.0** (Non-Commercial; verify before distribution)
