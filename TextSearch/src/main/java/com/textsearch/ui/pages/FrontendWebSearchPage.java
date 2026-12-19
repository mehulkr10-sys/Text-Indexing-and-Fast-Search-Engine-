package com.textsearch.ui.pages;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.textsearch.controllers.BackendAppController;
import com.textsearch.models.*;
import javax.swing.*;
import java.awt.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;

public final class FrontendWebSearchPage extends JPanel {
    private final JPasswordField key = new JPasswordField(16);
    public FrontendWebSearchPage(BackendAppController app) {
        super(new BorderLayout(8, 8));
        var query = new JTextField(24);
        var combined = new JCheckBox("Include local matches", true);
        var search = new JButton("Search web");
        var form = new JPanel(new FlowLayout(FlowLayout.LEFT));
        form.add(new JLabel("Query")); form.add(query);
        form.add(combined); form.add(search);
        var output = new JTextArea();
        output.setEditable(false); output.setLineWrap(true); output.setWrapStyleWord(true);
        add(form, BorderLayout.NORTH); add(new JScrollPane(output), BorderLayout.CENTER);
        search.addActionListener(e -> {
            String term = query.getText().strip();
            String credential = new String(key.getPassword());
            boolean local = combined.isSelected();
            if (term.isEmpty() || credential.isBlank()) { output.setText("Enter a query and configure the Brave key in Settings."); return; }
            search.setEnabled(false);
            output.setText("Searching…");
            new SwingWorker<String, Void>() {
                protected String doInBackground() throws Exception {
                    var result = new StringBuilder();
                    if (local) {
                        result.append("Local results\n");
                        var matches = app.getSearchService().executeSearch(SearchQueryOptions.defaults(term, SearchMode.ANY_WORD), false);
                        for (var hit : matches.pageHits()) result.append(hit.document().name()).append("\n").append(hit.snippet()).append("\n\n");
                    }
                    result.append("Web results from Brave Search\n");
                    var request = HttpRequest.newBuilder(URI.create("https://api.search.brave.com/res/v1/web/search?q=" +
                            URLEncoder.encode(term, java.nio.charset.StandardCharsets.UTF_8) + "&count=10"))
                            .timeout(Duration.ofSeconds(20)).header("X-Subscription-Token", credential)
                            .header("Accept", "application/json").build();
                    var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
                    if (response.statusCode() != 200) return result.append("Search unavailable (HTTP ").append(response.statusCode()).append(").").toString();
                    for (var hit : new ObjectMapper().readTree(response.body()).path("web").path("results")) {
                        for (String field : new String[]{"title", "url", "description"}) result.append(hit.path(field).asText()).append("\n");
                        result.append("\n");
                    }
                    return result.toString();
                }
                protected void done() {
                    search.setEnabled(true);
                    try { output.setText(get()); output.setCaretPosition(0); }
                    catch (Exception error) { output.setText("Web search failed. Check the connection and API key."); }
                }
            }.execute();
        });
    }

    JPanel integrationSettings() {
        var panel = new JPanel(new GridLayout(0, 2, 8, 6));
        panel.setBorder(BorderFactory.createTitledBorder("Brave web search"));
        var label = new JLabel("Session API key");
        label.setLabelFor(key);
        var button = new JButton("Test Brave connection");
        var status = new JLabel("Unchecked");
        panel.add(label); panel.add(key); panel.add(button); panel.add(status);
        button.addActionListener(event -> {
            String credential = new String(key.getPassword());
            if (credential.isBlank()) { status.setText("Enter a session key."); return; }
            button.setEnabled(false);
            status.setText("Checking Brave with a sample query…");
            new SwingWorker<Integer, Void>() {
                protected Integer doInBackground() throws Exception {
                    var request = HttpRequest.newBuilder(URI.create("https://api.search.brave.com/res/v1/web/search?q=Indexora&count=1"))
                            .timeout(Duration.ofSeconds(10)).header("X-Subscription-Token", credential).build();
                    return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                }
                protected void done() {
                    button.setEnabled(true);
                    try {
                        int code = get();
                        status.setText(code == 200 ? "Brave Search is available." : "Brave returned HTTP " + code + ".");
                    } catch (Exception failure) { status.setText("Brave could not be reached."); }
                }
            }.execute();
        });
        return panel;
    }
}
