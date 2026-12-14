# Using Indexora

Launch from the project folder with `java -jar target/textsearch-1.0.jar`. The desktop search and document library work with local files and SQLite.

- Use **Document Library** to import files, monitor folders, inspect duplicate locations, compare documents and mark favorites.
- Use **Load Sample Documents** to import the current collection, including HTML, JSON, XML, Java, Python, SQL, Excel and PowerPoint examples. Select **All Words** to require every indexed term in a query. To include common English words such as “the”, turn off stop-word filtering in Settings and apply the change to rebuild the index.
- Configure Nexa in **Settings → Integrations**. In **Nexa Assistant**, select **Advanced** to index document passages, configure retrieval or benchmark search. Select sources before asking questions, generating exercises or summarizing a document.
- Select a citation to read the passage used in the answer. When an excerpt has one match in an unchanged, text-based PDF, the desktop and browser show that original page with its text highlighted. Desktop citations also offer **Open original**. If the page cannot be resolved, the citation keeps the excerpt available.
- Use **Search Engine** for keyword search. **Generate AI overview** asks the configured provider to summarize evidence from the displayed results.
- Use **Knowledge graph** to explore relationships between recent documents and their frequent terms. Use **Local browser** in the status bar to open search, previews and analytics on your computer.

See [AI setup](AI_SETUP.md) for model downloads, OCR languages and offline microphone configuration.

On Windows, run `package-windows.bat` to build the portable launcher under `dist/windows/Indexora`. Run `package-windows.bat msi` to produce `dist/windows/Indexora-1.0.0.msi`. With JDK 21, add WiX 3's `candle.exe` and `light.exe` directory to PATH first. The MSI installs per user and creates a library under `%LOCALAPPDATA%\Indexora`. The Maven JAR and portable launcher continue to use the working directory for their library.
