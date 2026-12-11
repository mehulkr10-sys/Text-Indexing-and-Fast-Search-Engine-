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
    private SwingWorker<String, Void> task;

    public AIWorkspace(AppController controller) {
        super(new BorderLayout(8, 8));
        this.controller = controller;
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        JPanel config = new JPanel(new GridLayout(0, 2, 8, 6));
        field(config, "Provider", backend);
        field(config, "Answer model", chat);
        field(config, "Embedding model", embedding);
        field(config, "Session API key", key);
        field(config, "Timeout (seconds)", timeout);
        field(config, "Question", question);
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
