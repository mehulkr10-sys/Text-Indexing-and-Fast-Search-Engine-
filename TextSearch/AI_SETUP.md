# Optional AI setup

Start the desktop application and open **Settings → Integrations**. Nexa starts disabled. For local processing, install [Ollama](https://ollama.com/download), start its local service, and choose **Ollama**. The application connects to `127.0.0.1:11434`.

If you want to download the default models, run these commands yourself:

```sh
ollama pull qwen2.5:1.5b
ollama pull nomic-embed-text
```

**Test connection** lists models available to the selected provider. Enter a listed model name to switch models. The timeout applies to each request. Use **Stop** to cancel an active task. Search Engine and Document Library work independently of these settings.

For **OpenAI** or **Gemini**, supply a session API key and model names available to your account. Keys stay in memory. Changing providers clears the key field. External providers may charge for requests according to your account terms.

For optional Qdrant retrieval, run Qdrant locally on port 6333 and open **Nexa Assistant → Advanced**. Build the SQLite embedding index, then choose **Sync and use local Qdrant**. Sync again after changing indexed documents or models. **Use SQLite retrieval** switches back immediately. The Qdrant mode is scoped to the current application session and accepts loopback connections only.

## OCR and voice

Run `setup-ocr.bat` to check Tesseract and its installed languages. Image imports and image-only PDFs use Tesseract. Set `-Dindexora.ocr.language=eng+hin` before the JAR argument for bilingual recognition after installing both language packs. The default rendering resolution is 150 DPI. The default scanned-PDF limit is 40 pages.

Run `setup-voice.bat` from the project directory to install the optional Python dependencies, then extract a [Vosk model](https://alphacephei.com/vosk/models) and set `INDEXORA_VOSK_MODEL` to its directory. Click **Microphone**, confirm recording, speak, and click **Stop recording**. Review the transcription before submitting it. To choose an input device, list devices with `.voice-env\Scripts\python.exe -m sounddevice` and pass its index as `-Dindexora.voice.device=NUMBER` when launching Java.
