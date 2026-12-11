# Using Indexora AI

Launch from the project folder with `java -jar target/textsearch-1.0.jar`. The desktop search and document library work with local files and SQLite.

- Use **Document Library** to import files, monitor folders, inspect duplicate locations, compare documents and mark favorites.
- Use **AI workspace** to choose a provider, index document passages and run semantic or hybrid search. Select sources before asking questions, generating exercises or summarizing a document.
- Use **Search Engine** for keyword search. **Generate AI overview** asks the configured provider to summarize evidence from the displayed results.
- Use **Knowledge graph** to explore relationships between recent documents and their frequent terms. Use **Local browser** in the status bar to open search, previews and analytics on your computer.

See [AI setup](AI_SETUP.md) for model downloads, OCR languages and offline microphone configuration.

On Windows, run `package-windows.bat` to generate a portable application image with a bundled Java runtime under `target/windows/IndexoraAI`. Use `package-windows.bat msi` on a build machine configured with a WiX version supported by its JDK. The Maven JAR remains available separately.
