# TextSearch

TextSearch is a Java desktop app for searching the contents of local documents. Import a folder of TXT, PDF, DOCX, CSV, Markdown, or HTML files and the app builds an inverted index that maps words to the documents where they appear. You can search for exact phrases, combine terms with Boolean operators, or use fuzzy search to find spelling variations.

## Run locally

Install JDK 17 or 21 and Apache Maven 3.9 or later. Make sure `java` and `mvn` are on your PATH. The first build needs an internet connection to download dependencies.

Clone or download this repository and open a terminal in its root folder. On Windows, launch the app from PowerShell with:

```powershell
.\TextSearch\run.bat
```

The script builds the application if the JAR is missing, then opens the desktop window. To build and launch manually on Windows, macOS, or Linux, run:

```sh
cd TextSearch
mvn clean package
java -jar target/textsearch-1.0.jar
```

## Try a search

Open **Document Library** and import the bundled [sample_documents](TextSearch/sample_documents) folder. Once indexing finishes, open **Search Engine**, enter `neural networks`, and select **Exact Phrase** to find documents containing those words together.

See the [application guide](TextSearch/README.md) for supported search modes, shortcuts, and benchmark tools.
