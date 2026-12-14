# Indexora

Indexora searches local documents with an inverted index, exact phrases, Boolean operators, fuzzy matching, and optional semantic and hybrid ranking. Nexa answers questions from retrieved passages. The library also supports watched folders, favorites, and comparisons between similar documents.

See the [user guide](TextSearch/USER_GUIDE.md), [AI and accessibility setup](TextSearch/AI_SETUP.md), and [implementation status](IMPLEMENTATION_STATUS.md).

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
