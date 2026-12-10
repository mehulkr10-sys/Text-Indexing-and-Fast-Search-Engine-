package com.textsearch.tools;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates the 60 built-in sample documents across 10 categories and 5 formats
 * (30 TXT, 15 PDF, 10 DOCX, 3 CSV, 2 MD).
 */
public final class SampleCorpusBuilder {
    private record Spec(String filename, String format, String category, String title, String topicText) {
    }

    public static void main(String[] args) throws IOException {
        Path outDir = Path.of("sample_documents");
        if (Files.exists(outDir)) {
            try (var stream = Files.list(outDir)) {
                for (Path p : stream.toList()) {
                    if (Files.isRegularFile(p)) {
                        Files.delete(p);
                    }
                }
            }
        } else {
            Files.createDirectories(outDir);
        }

        List<Spec> specs = buildSpecs();
        int txt = 0, pdf = 0, docx = 0, csv = 0, md = 0;

        for (Spec s : specs) {
            Path target = outDir.resolve(s.filename());
            switch (s.format()) {
                case "TXT" -> {
                    Files.writeString(target, expandArticle(s.title(), s.category(), s.topicText()), StandardCharsets.UTF_8);
                    txt++;
                }
                case "MD" -> {
                    Files.writeString(target, "# " + s.title() + "\n\n**Category:** " + s.category() + "\n\n"
                            + expandArticle(s.title(), s.category(), s.topicText()), StandardCharsets.UTF_8);
                    md++;
                }
                case "CSV" -> {
                    Files.writeString(target, s.topicText(), StandardCharsets.UTF_8);
                    csv++;
                }
                case "PDF" -> {
                    writePdf(target, s.title(), expandArticle(s.title(), s.category(), s.topicText()));
                    pdf++;
                }
                case "DOCX" -> {
                    writeDocx(target, s.title(), expandArticle(s.title(), s.category(), s.topicText()));
                    docx++;
                }
            }
        }
        System.out.printf("Generated %d files: TXT=%d, PDF=%d, DOCX=%d, CSV=%d, MD=%d%n",
                specs.size(), txt, pdf, docx, csv, md);
    }

    private static String expandArticle(String title, String category, String core) {
        return title + "\n"
                + "Category: " + category + "\n\n"
                + core + "\n\n"
                + "In modern study and practical application, " + title.toLowerCase() + " connects foundational theory with real-world problem solving. "
                + "Researchers, students, and practitioners analyze key concepts, compare alternative approaches, and evaluate measurable outcomes across diverse scenarios. "
                + "By combining structured methodology with clear terminology and empirical evidence, teams achieve reliable performance, maintainability, and deeper domain understanding.\n\n"
                + "Furthermore, cross-disciplinary overlap—such as applying data analysis, algorithmic thinking, and systematic verification—strengthens how "
                + category.toLowerCase() + " evolves over time. Reviewing core definitions, edge cases, and practical examples ensures long-term retention and accurate information retrieval.";
    }

    private static void writePdf(Path target, String title, String body) throws IOException {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.LETTER);
            doc.addPage(page);
            PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                float y = 740;
                cs.beginText();
                cs.setFont(bold, 14);
                cs.newLineAtOffset(50, y);
                cs.showText(sanitizeAscii(title));
                cs.endText();

                y -= 26;
                cs.setFont(regular, 10.5f);
                for (String para : body.split("\n")) {
                    if (para.isBlank()) {
                        y -= 10;
                        continue;
                    }
                    for (String line : wrap(sanitizeAscii(para), 86)) {
                        if (y < 55) break;
                        cs.beginText();
                        cs.newLineAtOffset(50, y);
                        cs.showText(line);
                        cs.endText();
                        y -= 14;
                    }
                }
            }
            doc.save(target.toFile());
        }
    }

    private static void writeDocx(Path target, String title, String body) throws IOException {
        try (XWPFDocument doc = new XWPFDocument(); OutputStream out = Files.newOutputStream(target)) {
            XWPFParagraph h = doc.createParagraph();
            var hr = h.createRun();
            hr.setBold(true);
            hr.setFontSize(14);
            hr.setText(title);

            for (String para : body.split("\n\n")) {
                XWPFParagraph p = doc.createParagraph();
                p.createRun().setText(para.replace("\n", " "));
            }
            doc.write(out);
        }
    }

    private static List<String> wrap(String text, int maxChars) {
        List<String> lines = new ArrayList<>();
        String[] words = text.split("\\s+");
        StringBuilder cur = new StringBuilder();
        for (String w : words) {
            if (cur.length() + w.length() + 1 > maxChars) {
                lines.add(cur.toString());
                cur.setLength(0);
            }
            if (cur.length() > 0) cur.append(' ');
            cur.append(w);
        }
        if (cur.length() > 0) lines.add(cur.toString());
        return lines;
    }

    private static String sanitizeAscii(String s) {
        return s.replace("—", "-").replace("–", "-").replace("’", "'").replace("“", "\"").replace("”", "\"");
    }

    private static List<Spec> buildSpecs() {
        List<Spec> s = new ArrayList<>();
        // 1. Computer Science (10): 5 TXT, 2 PDF, 1 DOCX, 1 CSV, 1 MD
        s.add(new Spec("cs_java_programming.txt", "TXT", "Computer Science", "Java Programming Fundamentals",
                "Java Programming is an object-oriented, strongly typed language running on the Java Virtual Machine (JVM). Java Programming emphasizes encapsulation, inheritance, polymorphism, generics, and exception handling. Developers build desktop applications with Java Swing and FlatLaf, backend services, and concurrent systems using SwingWorker and executor pools."));
        s.add(new Spec("cs_data_structures_trees.txt", "TXT", "Computer Science", "Binary Search Trees and Tries",
                "A binary search tree maintains sorted keys for O(log n) average lookup, insertion, and deletion. Balanced AVL and Red-Black trees prevent skewed degeneration. A Trie (prefix tree) stores characters along edges to power fast prefix matching, autocomplete suggestions, and wildcard queries in search engines."));
        s.add(new Spec("cs_computer_networks.txt", "TXT", "Computer Science", "Computer Networks and TCP/IP",
                "Computer Networks connect distributed hosts using the OSI and TCP/IP protocol stacks. TCP provides reliable, ordered byte streams with three-way handshakes and congestion control, while UDP enables low-latency datagrams. DNS resolves domain names to IP addresses, and TLS secures HTTP traffic with encryption."));
        s.add(new Spec("cs_operating_systems.txt", "TXT", "Computer Science", "Operating Systems and Scheduling",
                "Operating Systems manage CPU scheduling, virtual memory paging, file systems, and concurrency. Algorithms such as Round Robin, Shortest Job First, and Priority Scheduling allocate CPU time fairly. Mutexes, semaphores, and deadlock prevention keep multi-threaded processes synchronized."));
        s.add(new Spec("cs_inverted_index_search.txt", "TXT", "Computer Science", "Inverted Index and TF-IDF Ranking",
                "An inverted index maps unique terms to posting linked lists containing document IDs, term frequencies, and word positions. Combined with TF-IDF relevance ranking, KMP exact phrase matching, Rabin-Karp rolling hashes, and Levenshtein fuzzy distance, search engines retrieve relevant documents in milliseconds."));
        s.add(new Spec("cs_dbms_sqlite_acid.pdf", "PDF", "Computer Science", "Database Management and ACID Transactions",
                "Relational Database Management Systems (DBMS) organize data into normalized tables with primary keys, foreign keys, and B-tree indexes. SQLite supports ACID transactions, Write-Ahead Logging (WAL), and prepared statements to prevent SQL injection and preserve referential integrity."));
        s.add(new Spec("cs_string_algorithms_kmp.pdf", "PDF", "Computer Science", "String Matching: KMP and Rabin-Karp",
                "Exact phrase searching relies on linear-time string matching algorithms. Knuth-Morris-Pratt (KMP) precomputes the Longest Proper Prefix-Suffix (LPS) array in O(m) time to avoid backtracking. Rabin-Karp uses a polynomial rolling hash and verifies exact characters on hash collisions."));
        s.add(new Spec("cs_sorting_heaps.docx", "DOCX", "Computer Science", "Merge Sort, Quick Sort, and Min-Heaps",
                "Merge Sort guarantees O(n log n) stable sorting using divide-and-conquer merging. Quick Sort partitions arrays in-place with median-of-three pivot selection. A binary Min-Heap priority queue extracts the top K highest-scoring search results in O(N log K) time."));
        s.add(new Spec("cs_algorithm_complexity.csv", "CSV", "Computer Science", "Algorithm Complexity Reference",
                "Algorithm,Structure,Time_Complexity,Space_Complexity,Application\nInverted Index,HashMap + LinkedList,O(1) avg lookup,O(V + P),Full-text retrieval\nTrie,Prefix Tree,O(L) lookup,O(total chars),Autocomplete & wildcards\nKMP,LPS Array,O(n + m),O(m),Exact phrase matching\nRabin-Karp,Rolling Hash,O(n + m) avg,O(1),Pattern matching\nMerge Sort,Divide and Conquer,O(n log n),O(n),Stable result ranking\nQuick Sort,In-place Partition,O(n log n) avg,O(log n),Fast result sorting\nMin-Heap,Binary Heap,O(N log K),O(K),Top-K selection\nLevenshtein,Dynamic Programming,O(m * n),O(min(m n)),Fuzzy spelling correction"));
        s.add(new Spec("cs_mvc_architecture.md", "MD", "Computer Science", "Modular MVC Software Architecture",
                "Model-View-Controller (MVC) separates user interface views from controllers, business services, repositories, and core data structures. Clean modular boundaries make desktop software testable with JUnit 5 and easy to maintain."));

        // 2. Technology and Artificial Intelligence (10): 5 TXT, 3 PDF, 1 DOCX, 1 MD
        s.add(new Spec("ai_artificial_intelligence.txt", "TXT", "Technology and Artificial Intelligence", "Introduction to Artificial Intelligence",
                "Artificial Intelligence (AI) enables machines to reason, learn, perceive, and make decisions. Modern Artificial Intelligence spans symbolic search, heuristic planning (A*), knowledge representation, machine learning, and natural language processing across healthcare, software, and robotics."));
        s.add(new Spec("ai_machine_learning.pdf", "PDF", "Technology and Artificial Intelligence", "Machine Learning and Supervised Models",
                "Machine Learning algorithms learn patterns from data without explicit rule programming. Supervised learning trains regression and classification models using gradient descent, cross-validation, and regularization to generalize accurately on unseen test datasets."));
        s.add(new Spec("ai_neural_networks.txt", "TXT", "Technology and Artificial Intelligence", "Deep Neural Networks and Backpropagation",
                "Deep Neural Networks stack layers of weighted linear transformations and nonlinear activations. Backpropagation computes gradients via the chain rule, powering convolutional vision models and transformer architectures."));
        s.add(new Spec("ai_nlp_search.txt", "TXT", "Technology and Artificial Intelligence", "Natural Language Processing in Search",
                "Natural Language Processing (NLP) transforms unstructured text into searchable representations. Tokenization, Unicode normalization, stop-word removal, stemming, and TF-IDF weighting improve both recall and precision in document search engines."));
        s.add(new Spec("ai_cloud_computing.txt", "TXT", "Technology and Artificial Intelligence", "Cloud Computing and Distributed Systems",
                "Cloud Computing delivers elastic compute, containers, Kubernetes orchestration, and managed storage over the internet. Distributed systems balance Consistency, Availability, and Partition Tolerance under the CAP theorem."));
        s.add(new Spec("ai_generative_models.pdf", "PDF", "Technology and Artificial Intelligence", "Large Language Models and Transformers",
                "Transformer architectures use self-attention mechanisms to model long-range context in text. Large Language Models assist developers with code generation, summarization, semantic retrieval, and question answering."));
        s.add(new Spec("ai_cybersecurity_hashing.pdf", "PDF", "Technology and Artificial Intelligence", "Cybersecurity and Cryptographic Hashing",
                "Cybersecurity protects systems through encryption, TLS channels, least-privilege access, and cryptographic hashing. SHA-256 produces deterministic 256-bit digests used to verify file integrity and detect duplicate documents."));
        s.add(new Spec("ai_robotics_automation.pdf", "PDF", "Technology and Artificial Intelligence", "Robotics and Intelligent Automation",
                "Autonomous robots combine sensor fusion, SLAM mapping, computer vision, and motion planning to navigate dynamic warehouses, factories, and research environments safely."));
        s.add(new Spec("ai_edge_iot.docx", "DOCX", "Technology and Artificial Intelligence", "Edge Computing and Internet of Things",
                "Edge Computing processes sensor telemetry locally near IoT devices, reducing network latency and bandwidth consumption while enabling real-time anomaly detection."));
        s.add(new Spec("ai_ethics_governance.md", "MD", "Technology and Artificial Intelligence", "AI Ethics, Fairness, and Transparency",
                "Responsible Artificial Intelligence requires bias auditing, dataset transparency, privacy preservation, and human oversight so automated decisions remain accountable and fair."));

        // 3. Sports and Football (5): 3 TXT, 1 PDF, 1 DOCX
        s.add(new Spec("sports_football_tactics.txt", "TXT", "Sports and Football", "Modern Football Tactics and Formations",
                "Football is the world's most popular team sport, blending athleticism with tactical discipline. Coaches deploy formations such as 4-3-3, 4-2-3-1, and 3-5-2 to control midfield possession, press high up the pitch, and create quick counter-attacking transitions."));
        s.add(new Spec("sports_world_cup_history.txt", "TXT", "Sports and Football", "FIFA World Cup Milestones",
                "The FIFA World Cup brings national football teams together every four years. Iconic tournaments showcase tactical evolution, memorable goals, penalty shootouts, and legendary players who inspire millions of fans worldwide."));
        s.add(new Spec("sports_analytics_xg.txt", "TXT", "Sports and Football", "Sports Analytics and Expected Goals (xG)",
                "Data analytics in football evaluates shot quality using Expected Goals (xG), passing networks, pressing intensity, and player GPS tracking to optimize training loads and match strategy."));
        s.add(new Spec("sports_cricket_formats.pdf", "PDF", "Sports and Football", "Cricket Formats: Test, ODI, and T20",
                "Cricket spans five-day Test matches emphasizing patience and technique, One-Day Internationals, and fast-paced T20 leagues featuring power hitting and death-over bowling."));
        s.add(new Spec("sports_olympic_athletics.docx", "DOCX", "Sports and Football", "Olympic Athletics and Conditioning",
                "Olympic track and field athletes combine biomechanics, sprint mechanics, aerobic conditioning, and sports nutrition to shave milliseconds off world records."));

        // 4. Science and Space (5): 3 TXT, 1 PDF, 1 DOCX
        s.add(new Spec("science_space_exploration.txt", "TXT", "Science and Space", "Space Exploration and Deep-Space Missions",
                "Space Exploration expands human knowledge beyond Earth through robotic rovers, orbital telescopes, and crewed spacecraft. Missions to the Moon, Mars, and the outer planets study planetary geology, atmospheres, and the origins of our solar system."));
        s.add(new Spec("science_james_webb.txt", "TXT", "Science and Space", "Infrared Astronomy and Exoplanets",
                "Modern space telescopes observe infrared light from distant galaxies formed shortly after the Big Bang and analyze exoplanet atmospheres for water vapor, methane, and carbon dioxide."));
        s.add(new Spec("science_quantum_physics.pdf", "PDF", "Science and Space", "Quantum Mechanics and Wave-Particle Duality",
                "Quantum physics describes matter and energy at atomic scales, where superposition, entanglement, and quantized energy levels govern semiconductors, lasers, and quantum computing."));
        s.add(new Spec("science_genetics_crispr.pdf", "PDF", "Science and Space", "Genetics, DNA, and CRISPR",
                "Molecular biology decodes how DNA sequences encode proteins. CRISPR-Cas9 gene editing enables targeted DNA modifications for agricultural resilience and medical research."));
        s.add(new Spec("science_renewable_energy.docx", "DOCX", "Science and Space", "Solar, Wind, and Grid Storage",
                "Clean energy transitions pair photovoltaic solar panels and offshore wind turbines with lithium-ion and grid-scale battery storage to deliver reliable low-carbon electricity."));

        // 5. History and Geography (5): 3 TXT, 1 PDF, 1 DOCX
        s.add(new Spec("history_indian_history.txt", "TXT", "History and Geography", "Highlights of Indian History",
                "Indian History spans thousands of years from the Indus Valley Civilization and Vedic era to the Maurya and Gupta empires, medieval architecture, and the modern independence movement. Cultural, mathematical, and philosophical traditions shaped global civilization."));
        s.add(new Spec("history_industrial_revolution.txt", "TXT", "History and Geography", "The Industrial Revolution",
                "The Industrial Revolution transformed agrarian economies into mechanized manufacturing hubs through steam engines, railways, textile mills, and urbanization."));
        s.add(new Spec("history_world_rivers.txt", "TXT", "History and Geography", "Major Rivers and Civilizations",
                "Great rivers such as the Nile, Indus, Ganges, Tigris, Euphrates, and Yangtze sustained agriculture, trade routes, and early urban settlements across continents."));
        s.add(new Spec("history_renaissance_europe.pdf", "PDF", "History and Geography", "The Renaissance and Scientific Inquiry",
                "The Renaissance sparked a revival of art, humanism, printing, and empirical science across Europe, laying foundations for modern astronomy and engineering."));
        s.add(new Spec("history_climate_zones.docx", "DOCX", "History and Geography", "Global Climate Zones and Biomes",
                "Earth's geography encompasses tropical rainforests, arid deserts, temperate grasslands, boreal taiga, and polar tundra shaped by latitude, ocean currents, and elevation."));

        // 6. Business and Finance (5): 2 TXT, 1 PDF, 1 DOCX, 1 CSV
        s.add(new Spec("biz_personal_finance.txt", "TXT", "Business and Finance", "Personal Finance and Compound Interest",
                "Sound personal finance relies on budgeting, emergency funds, debt management, and long-term investing where compound interest grows wealth steadily over decades."));
        s.add(new Spec("biz_startup_strategy.txt", "TXT", "Business and Finance", "Startup Strategy and Product-Market Fit",
                "Successful startups validate customer pain points early, iterate rapidly on minimum viable products, and track unit economics such as customer acquisition cost and lifetime value."));
        s.add(new Spec("biz_supply_chain.pdf", "PDF", "Business and Finance", "Global Supply Chain Logistics",
                "Modern supply chains coordinate procurement, inventory forecasting, freight shipping, and warehouse automation to deliver goods reliably while minimizing holding costs."));
        s.add(new Spec("biz_accounting_basics.docx", "DOCX", "Business and Finance", "Financial Statements: Balance Sheet and Cash Flow",
                "Businesses evaluate financial health through the income statement, balance sheet (assets, liabilities, equity), and cash flow statement."));
        s.add(new Spec("biz_quarterly_metrics.csv", "CSV", "Business and Finance", "Quarterly Business Metrics",
                "Quarter,Revenue_USD,Operating_Cost_USD,Active_Users,Retention_Pct\nQ1_2025,420000,310000,12500,88.5\nQ2_2025,495000,335000,14800,90.2\nQ3_2025,560000,360000,17400,91.8\nQ4_2025,640000,395000,20900,92.4"));

        // 7. Gaming and Entertainment (5): 3 TXT, 1 PDF, 1 DOCX
        s.add(new Spec("game_development_loop.txt", "TXT", "Gaming and Entertainment", "Game Development: Loops, ECS, and Physics",
                "Game Development combines real-time rendering, physics simulation, audio, and player input inside a deterministic game loop. Entity-Component-System (ECS) architectures organize game objects in cache-friendly arrays for smooth 60 FPS performance."));
        s.add(new Spec("game_shaders_graphics.txt", "TXT", "Gaming and Entertainment", "3D Graphics Pipelines and GPU Shaders",
                "Graphics engines transform 3D meshes through model-view-projection matrices and execute vertex and fragment shaders on GPUs to render lighting, shadows, and reflections."));
        s.add(new Spec("game_design_mechanics.txt", "TXT", "Gaming and Entertainment", "Game Design and Player Progression",
                "Engaging game design balances clear feedback loops, fair difficulty curves, rewarding exploration, and intuitive user interfaces."));
        s.add(new Spec("game_esports_industry.pdf", "PDF", "Gaming and Entertainment", "Esports and Competitive Gaming",
                "Competitive esports leagues fill arenas and streaming platforms with team-based strategy titles, professional coaching, and global tournaments."));
        s.add(new Spec("game_cinema_animation.docx", "DOCX", "Gaming and Entertainment", "Digital Animation and Storytelling",
                "Modern animation studios blend keyframe artistry, motion capture, and physically based rendering to craft expressive characters and immersive worlds."));

        // 8. Education (5): 2 TXT, 1 PDF, 1 DOCX, 1 CSV
        s.add(new Spec("edu_active_recall.txt", "TXT", "Education", "Active Recall and Spaced Repetition",
                "Cognitive science shows that active recall and spaced repetition outperform passive re-reading for long-term memory retention in university and technical studies."));
        s.add(new Spec("edu_project_based_learning.txt", "TXT", "Education", "Project-Based Learning in Engineering",
                "Project-Based Learning (PBL) challenges students to design, build, test, and document complete software or hardware systems, bridging classroom theory with real engineering practice."));
        s.add(new Spec("edu_digital_libraries.pdf", "PDF", "Education", "Digital Libraries and Academic Search",
                "Digital libraries index textbooks, lecture notes, and research papers so students can locate exact definitions, formulas, and citations in seconds."));
        s.add(new Spec("edu_online_stem_labs.docx", "DOCX", "Education", "Interactive STEM Laboratories",
                "Virtual simulations and coding sandboxes allow learners to experiment with algorithms, circuits, and physics models safely at their own pace."));
        s.add(new Spec("edu_course_catalog.csv", "CSV", "Education", "Computer Science Course Catalog",
                "Course_Code,Course_Title,Credits,Core_Topic,Semester\nCS201,Data Structures and Algorithms,4,Trees Graphs Sorting,3\nCS301,Operating Systems,4,Scheduling Memory Concurrency,5\nCS302,Database Management Systems,4,SQL Normalization Indexing,5\nCS401,Artificial Intelligence,3,Search ML NLP,7\nCS405,Computer Networks,3,TCP IP Routing Security,6"));

        // 9. General Knowledge (5): 3 TXT, 1 PDF, 1 DOCX
        s.add(new Spec("gk_scientific_method.txt", "TXT", "General Knowledge", "The Scientific Method",
                "The scientific method relies on observation, testable hypotheses, controlled experiments, reproducible measurements, and peer review to build reliable knowledge."));
        s.add(new Spec("gk_world_wonders.txt", "TXT", "General Knowledge", "Architectural Wonders of the World",
                "Monumental structures from the Great Pyramid of Giza and Petra to the Taj Mahal and Machu Picchu reflect extraordinary engineering and cultural heritage."));
        s.add(new Spec("gk_printing_press.txt", "TXT", "General Knowledge", "History of Information and Printing",
                "From movable-type printing presses to digital search engines, breakthroughs in information storage and indexing have accelerated literacy and scientific discovery."));
        s.add(new Spec("gk_ocean_ecosystems.pdf", "PDF", "General Knowledge", "Oceans and Marine Biodiversity",
                "Earth's oceans regulate global climate, absorb carbon dioxide, and support coral reefs, kelp forests, and deep-sea ecosystems."));
        s.add(new Spec("gk_timezones_navigation.docx", "DOCX", "General Knowledge", "Time Zones, Latitude, and GPS Navigation",
                "Global navigation combines latitude, longitude, atomic clocks, and GPS satellite triangulation to pinpoint locations anywhere on Earth."));

        // 10. Lifestyle and Travel (5): 3 TXT, 1 PDF, 1 DOCX
        s.add(new Spec("travel_sustainable_tourism.txt", "TXT", "Lifestyle and Travel", "Sustainable Travel and Ecotourism",
                "Sustainable travel minimizes environmental footprints by supporting local communities, using rail transit, and respecting wildlife and cultural heritage sites."));
        s.add(new Spec("travel_himalayan_treks.txt", "TXT", "Lifestyle and Travel", "Mountain Trekking and Preparation",
                "High-altitude trekking requires gradual acclimatization, layered weather gear, hydration, and Leave No Trace trail stewardship."));
        s.add(new Spec("lifestyle_digital_minimalism.txt", "TXT", "Lifestyle and Travel", "Digital Minimalism and Deep Work",
                "Focused deep work habits—reducing notification clutter, batching messages, and organizing personal knowledge—boost creativity and daily calm."));
        s.add(new Spec("lifestyle_nutrition_sleep.pdf", "PDF", "Lifestyle and Travel", "Sleep Hygiene and Balanced Nutrition",
                "Consistent sleep schedules, whole foods, hydration, and regular physical activity sustain cognitive focus and long-term well-being."));
        s.add(new Spec("travel_city_architecture.docx", "DOCX", "Lifestyle and Travel", "Walkable Cities and Urban Parks",
                "Well-designed walkable cities integrate public transit, shaded pedestrian boulevards, bike lanes, and accessible green parks."));

        return s;
    }
}
