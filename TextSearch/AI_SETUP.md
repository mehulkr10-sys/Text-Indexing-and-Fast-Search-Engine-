# Optional AI setup

Start the desktop application and open **AI workspace**. AI starts disabled. For local processing, install [Ollama](https://ollama.com/download), start its local service, and choose **Ollama**. The application connects to `127.0.0.1:11434`.

If you want to download the default models, run these commands yourself:

```sh
ollama pull qwen2.5:1.5b
ollama pull nomic-embed-text
```

**Test connection** lists models available to the selected provider. Enter a listed model name to switch models. The timeout applies to each request. Use **Stop** to cancel an active task. Search Engine and Document Library work independently of these settings.

For **OpenAI** or **Gemini**, supply a session API key and model names available to your account. Keys stay in memory. Changing providers clears the key field. External providers may charge for requests according to your account terms.
