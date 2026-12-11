package com.textsearch.ui.pages;

import com.textsearch.ai.*;
import com.textsearch.controllers.AppController;
import javax.swing.*;
import java.awt.*;
import java.time.Duration;
import java.util.concurrent.Callable;

public final class AIWorkspace extends JPanel {
    private final AppController controller;
    private final JComboBox<HttpAIProvider.Backend> backend = new JComboBox<>(HttpAIProvider.Backend.values());
    private final JTextField chat = new JTextField("qwen2.5:1.5b", 16);
    private final JTextField embedding = new JTextField("nomic-embed-text", 16);
    private final JPasswordField key = new JPasswordField(16);
    private final JSpinner timeout = new JSpinner(new SpinnerNumberModel(90, 5, 600, 5));
    private final JTextArea output = new JTextArea();
    private final JTextField question = new JTextField();
    private final JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
    private final SemanticSearch search;
    private final JSpinner chunkSize = new JSpinner(new SpinnerNumberModel(1600, 128, 8000, 128));
    private final JSpinner overlap = new JSpinner(new SpinnerNumberModel(160, 0, 4000, 32));
    private final JSpinner weight = new JSpinner(new SpinnerNumberModel(.5, .0, 1.0, .1));
    private SwingWorker<String, Void> task;

    public AIWorkspace(AppController controller) {
        super(new BorderLayout(8, 8));
        this.controller = controller;
        this.search = new SemanticSearch(controller);
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        JPanel config = new JPanel(new GridLayout(0, 2, 8, 6));
        field(config, "Provider", backend);
        field(config, "Answer model", chat);
        field(config, "Embedding model", embedding);
        field(config, "Session API key", key);
        field(config, "Timeout (seconds)", timeout);
        field(config, "Question", question);
        JPanel chunks = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        chunks.add(chunkSize); chunks.add(new JLabel("Overlap")); chunks.add(overlap);
        field(config, "Chunk size (characters)", chunks);
        field(config, "Semantic weight in hybrid ranking", weight);
        add(config, BorderLayout.NORTH);
        output.setEditable(false);
        output.setLineWrap(true);
        output.setWrapStyleWord(true);
        add(new JScrollPane(output), BorderLayout.CENTER);
        JButton test = new JButton("Test connection");
        test.addActionListener(e -> {
            AIProvider provider = provider();
            run(() -> "Available models\n" + String.join("\n", provider.models()));
        });
        actions.add(test);
        JButton index = new JButton("Index embeddings");
        index.addActionListener(e -> {
            if (!consent("send document passages for embedding")) return;
            AIProvider provider = provider();
            int size=(int)chunkSize.getValue(), shared=(int)overlap.getValue();
            run(() -> "Updated vector indexes for " + search.index(provider,size,shared) + " document(s).");
        });
        actions.add(index);
        for (String mode : new String[]{"Semantic search", "Hybrid search"}) {
            JButton button = new JButton(mode);
            button.addActionListener(e -> {
                if (!consent("send your query for embedding")) return;
                AIProvider provider = provider();
                int size=(int)chunkSize.getValue(), shared=(int)overlap.getValue();
                double mix=(double)weight.getValue();
                String query=question.getText().strip();
                run(() -> {
                    long start=System.nanoTime();
                    var results=search.search(provider,query,size,shared,10,mode.startsWith("Hybrid"),mix);
                    var text=new StringBuilder(String.format("%d top results • %.1f ms%n", results.size(),(System.nanoTime()-start)/1e6));
                    for (var r : results) text.append(String.format("%n%s • %s • rank %.4f • cosine %.3f%n%s%n",r.name(),r.reason(),r.rank(),r.cosine(),r.text()));
                    if (results.isEmpty()) text.append("No matching passages. Check the model and build the embedding index.");
                    return text.toString();
                });
            });
            actions.add(button);
        }
        JButton stop = new JButton("Stop");
        stop.addActionListener(e -> { if (task != null) task.cancel(true); });
        actions.add(stop);
        add(actions, BorderLayout.SOUTH);
        backend.addActionListener(e -> {
            var selected = (HttpAIProvider.Backend) backend.getSelectedItem();
            chat.setText(switch (selected) { case Gemini -> "gemini-2.5-flash"; case OpenAI -> "gpt-4o-mini"; default -> "qwen2.5:1.5b"; });
            embedding.setText(switch (selected) { case Gemini -> "gemini-embedding-001"; case OpenAI -> "text-embedding-3-small"; default -> "nomic-embed-text"; });
            key.setText("");
        });
    }

    private static void field(JPanel panel, String name, JComponent control) {
        JLabel label = new JLabel(name);
        label.setLabelFor(control);
        panel.add(label);
        panel.add(control);
    }

    private boolean consent(String action) {
        var selected = backend.getSelectedItem();
        return selected == HttpAIProvider.Backend.Ollama || selected == HttpAIProvider.Backend.Disabled ||
                JOptionPane.showConfirmDialog(this, "Allow " + selected + " to receive this request and " + action + "?",
                        "External AI provider", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    private AIProvider provider() {
        return new HttpAIProvider((HttpAIProvider.Backend) backend.getSelectedItem(), chat.getText(),
                embedding.getText(), new String(key.getPassword()), Duration.ofSeconds((Integer) timeout.getValue()));
    }

    private void run(Callable<String> operation) {
        if (task != null && !task.isDone()) return;
        output.setText("Working…");
        task = new SwingWorker<>() {
            protected String doInBackground() throws Exception { return operation.call(); }
            protected void done() {
                if (task != this) return;
                try { output.setText(get()); }
                catch (java.util.concurrent.CancellationException ex) { output.setText("Stopped."); }
                catch (Exception ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    output.setText("Request failed. " + cause + "\nCheck provider availability and the configured model.");
                }
                output.setCaretPosition(0);
            }
        };
        task.execute();
    }
}
