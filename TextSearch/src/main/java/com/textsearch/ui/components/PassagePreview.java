package com.textsearch.ui.components;

import com.textsearch.ai.GroundedAnswers.Citation;
import com.textsearch.controllers.AppController;
import com.textsearch.repositories.DocumentRepository;
import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.Component;

public final class PassagePreview {
    private PassagePreview() {}

    public static JButton button(AppController app, Component owner, Citation citation) {
        var source = citation.source();
        var button = new JButton(citation.label() + " " + source.name());
        button.addActionListener(event -> {
            var passage = new JTextArea(source.text(), 12, 52);
            passage.setLineWrap(true);
            passage.setWrapStyleWord(true);
            passage.setEditable(false);
            passage.setCaretPosition(0);
            var panel = new JPanel(new BorderLayout(0, 8));
            panel.add(new JLabel(source.ordinal() >= 0 ? "Indexed passage " + (source.ordinal() + 1) : "Search excerpt"), BorderLayout.NORTH);
            panel.add(new JScrollPane(passage), BorderLayout.CENTER);
            Object[] options = {"Close", "Open original"};
            if (JOptionPane.showOptionDialog(owner, panel, citation.label() + " " + source.name(),
                    JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]) == 1) {
                new SwingWorker<Void, Void>() {
                    protected Void doInBackground() throws Exception {
                        var document = new DocumentRepository(app.getDatabaseManager()).findById(source.id()).orElseThrow();
                        app.getDocumentService().openOriginalDocument(document);
                        return null;
                    }
                    protected void done() {
                        try { get(); } catch (Exception failure) {
                            JOptionPane.showMessageDialog(owner, "The original document could not be opened.");
                        }
                    }
                }.execute();
            }
        });
        return button;
    }
}
