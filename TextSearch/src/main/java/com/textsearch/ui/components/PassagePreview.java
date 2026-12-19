package com.textsearch.ui.components;

import com.textsearch.ai.GroundedAnswers.Citation;
import com.textsearch.controllers.BackendAppController;
import com.textsearch.repositories.DocumentRepository;
import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.Component;

public final class PassagePreview {
    private PassagePreview() {}

    public static JButton button(BackendAppController app, Component owner, Citation citation) {
        var source = citation.source();
        var button = new JButton(citation.label() + " " + source.name());
        button.addActionListener(event -> {
            button.setEnabled(false);
            new SwingWorker<java.util.Optional<com.textsearch.services.PdfCitationPreview.Page>, Void>() {
                protected java.util.Optional<com.textsearch.services.PdfCitationPreview.Page> doInBackground() throws Exception {
                    var document = new DocumentRepository(app.getDatabaseManager()).findById(source.id());
                    return document.isEmpty() ? java.util.Optional.empty()
                            : com.textsearch.services.PdfCitationPreview.render(document.get(), source.text());
                }
                protected void done() {
                    button.setEnabled(true);
                    java.util.Optional<com.textsearch.services.PdfCitationPreview.Page> page;
                    try { page = get(); } catch (Exception unavailable) { page = java.util.Optional.empty(); }
                    show(app, owner, citation, page);
                }
            }.execute();
        });
        return button;
    }

    private static void show(BackendAppController app, Component owner, Citation citation,
                             java.util.Optional<com.textsearch.services.PdfCitationPreview.Page> page) {
            var source = citation.source();
            var passage = new JTextArea(source.text(), 12, 52);
            passage.setLineWrap(true);
            passage.setWrapStyleWord(true);
            passage.setEditable(false);
            passage.setCaretPosition(0);
            var panel = new JPanel(new BorderLayout(0, 8));
            if (page.isPresent()) {
                var highlighted = page.get();
                panel.add(new JLabel("Original PDF · Page " + highlighted.number()), BorderLayout.NORTH);
                var image = new JLabel(new ImageIcon(highlighted.image()));
                image.setHorizontalAlignment(SwingConstants.LEFT);
                image.setVerticalAlignment(SwingConstants.TOP);
                var pdf = new JScrollPane(image);
                pdf.setPreferredSize(new java.awt.Dimension(760, 520));
                var tabs = new JTabbedPane();
                tabs.addTab("Highlighted PDF page", pdf);
                tabs.addTab("Cited text", new JScrollPane(passage));
                panel.add(tabs, BorderLayout.CENTER);
                panel.addHierarchyListener(event -> {
                    if ((event.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && panel.isShowing()) {
                        var focus = new java.awt.Rectangle(highlighted.highlight());
                        focus.grow(18, 18);
                        SwingUtilities.invokeLater(() -> image.scrollRectToVisible(focus));
                    }
                });
            } else {
                panel.add(new JLabel(source.ordinal() >= 0 ? "Indexed passage " + (source.ordinal() + 1) : "Search excerpt"), BorderLayout.NORTH);
                panel.add(new JScrollPane(passage), BorderLayout.CENTER);
            }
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
    }
}
