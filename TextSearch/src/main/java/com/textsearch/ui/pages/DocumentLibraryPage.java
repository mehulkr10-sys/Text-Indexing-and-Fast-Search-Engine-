package com.textsearch.ui.pages;

import com.textsearch.config.ThemeManager;
import com.textsearch.controllers.AppController;
import com.textsearch.models.DocumentRecord;
import com.textsearch.ui.MainFrame;
import com.textsearch.ui.components.EmptyStatePanel;
import com.textsearch.ui.components.IconFactory;
import com.textsearch.ui.components.RoundedPanel;
import com.textsearch.ui.components.ToastNotification;
import com.textsearch.utils.FormatUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.dnd.*;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Document Library page supporting multi-format import (TXT, PDF, DOCX, CSV, MD, HTML),
 * drag-and-drop, folder import, metadata editing, bulk deletion, reindexing, and previews.
 */
public class DocumentLibraryPage extends JPanel implements RefreshablePage {
    private final AppController controller;
    private final MainFrame mainFrame;

    private final JTextField filterField = new JTextField(16);
    private final JComboBox<String> typeFilterBox = new JComboBox<>(
            new String[]{"All", "TXT", "PDF", "DOCX", "CSV", "MD", "HTML"});
    private final JComboBox<String> categoryFilterBox = new JComboBox<>(
            new String[]{"All Categories", "Sample Documents", "User Uploaded"});

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[]{"ID", "Name", "Type", "Size", "Words", "Category", "Tags", "Uploaded"}, 0) {
        public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(tableModel);
    private final JPanel tableCardContainer = new JPanel(new CardLayout());

    private final JTextArea previewArea = new JTextArea();
    private final JLabel metaTitle = new JLabel("Select a document to preview");
    private final JLabel metaDetails = new JLabel(" ");
    private final JButton openOriginalBtn = new JButton("Open Original",
            IconFactory.createThemeAware(IconFactory.Kind.OPEN_FILE, 14));

    private List<DocumentRecord> allDocs = List.of();
    private List<DocumentRecord> filteredDocs = List.of();

    public DocumentLibraryPage(AppController controller, MainFrame mainFrame) {
        this.controller = controller;
        this.mainFrame = mainFrame;

        setLayout(new BorderLayout(0, 12));
        setBorder(new EmptyBorder(20, 24, 16, 24));
        setOpaque(false);

        add(buildHeader(), BorderLayout.NORTH);
        add(buildSplitContent(), BorderLayout.CENTER);
        installDragAndDrop(this);
    }

    private JPanel buildHeader() {
        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);

        JPanel titleRow = new JPanel(new BorderLayout());
        titleRow.setOpaque(false);
        JLabel title = new JLabel("Document Library");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        JLabel dropHint = new JLabel("Drag & drop files or folders anywhere here (TXT, PDF, DOCX, CSV, MD, HTML)");
        dropHint.setForeground(ThemeManager.mutedTextColor());
        titleRow.add(title, BorderLayout.WEST);
        titleRow.add(dropHint, BorderLayout.EAST);

        RoundedPanel toolbarCard = new RoundedPanel(14, true);
        toolbarCard.setLayout(new BorderLayout(10, 8));
        toolbarCard.setBorder(new EmptyBorder(10, 12, 10, 12));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        actions.setOpaque(false);

        JButton uploadBtn = new JButton("Upload Files", IconFactory.createThemeAware(IconFactory.Kind.UPLOAD, 15));
        uploadBtn.addActionListener(e -> mainFrame.triggerFileImport());

        JButton folderBtn = new JButton("Import Folder", IconFactory.createThemeAware(IconFactory.Kind.FOLDER, 15));
        folderBtn.addActionListener(e -> mainFrame.triggerFolderImport());

        JButton sampleBtn = new JButton("Load Sample Documents", IconFactory.createThemeAware(IconFactory.Kind.LIBRARY, 15));
        sampleBtn.addActionListener(e -> mainFrame.triggerSampleImport());

        JButton removeSampleBtn = new JButton("Remove Sample Documents");
        removeSampleBtn.setToolTipText("Remove only built-in Sample Documents; user-uploaded files are preserved");
        removeSampleBtn.addActionListener(e -> removeSampleDocuments());

        JButton restoreSampleBtn = new JButton("Restore Sample Documents");
        restoreSampleBtn.setToolTipText("Restore missing built-in Sample Documents");
        restoreSampleBtn.addActionListener(e -> mainFrame.triggerSampleImport());

        JButton renameBtn = new JButton("Rename");
        renameBtn.addActionListener(e -> renameSelected());

        JButton metaBtn = new JButton("Category / Tags");
        metaBtn.addActionListener(e -> editMetadataSelected());

        JButton reindexOneBtn = new JButton("Reindex Selected", IconFactory.createThemeAware(IconFactory.Kind.REFRESH, 14));
        reindexOneBtn.addActionListener(e -> reindexSelected());

        JButton reindexAllBtn = new JButton("Reindex All");
        reindexAllBtn.addActionListener(e -> mainFrame.triggerFullRebuild());

        JButton deleteBtn = new JButton("Delete Selected", IconFactory.create(IconFactory.Kind.TRASH, 15, ThemeManager.dangerColor()));
        deleteBtn.addActionListener(e -> deleteSelected());

        actions.add(uploadBtn);
        actions.add(folderBtn);
        actions.add(sampleBtn);
        actions.add(removeSampleBtn);
        actions.add(restoreSampleBtn);
        actions.add(renameBtn);
        actions.add(metaBtn);
        actions.add(reindexOneBtn);
        actions.add(reindexAllBtn);
        actions.add(deleteBtn);

        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filters.setOpaque(false);
        filterField.putClientProperty("JTextField.placeholderText", "Filter by name, category, or tag...");
        filterField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { applyFilters(); }
            public void removeUpdate(DocumentEvent e) { applyFilters(); }
            public void changedUpdate(DocumentEvent e) { applyFilters(); }
        });
        typeFilterBox.addActionListener(e -> applyFilters());
        categoryFilterBox.addActionListener(e -> applyFilters());

        filters.add(new JLabel("Filter:"));
        filters.add(filterField);
        filters.add(new JLabel("Type:"));
        filters.add(typeFilterBox);
        filters.add(new JLabel("Category:"));
        filters.add(categoryFilterBox);

        toolbarCard.add(actions, BorderLayout.NORTH);
        toolbarCard.add(filters, BorderLayout.SOUTH);

        top.add(titleRow, BorderLayout.NORTH);
        top.add(toolbarCard, BorderLayout.CENTER);
        return top;
    }

    private JSplitPane buildSplitContent() {
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        table.setFillsViewportHeight(true);
        table.getColumnModel().getColumn(0).setMaxWidth(52);
        table.getColumnModel().getColumn(2).setMaxWidth(68);
        table.getColumnModel().getColumn(3).setMaxWidth(85);
        table.getColumnModel().getColumn(4).setMaxWidth(72);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updatePreviewFromSelection();
            }
        });

        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(BorderFactory.createLineBorder(ThemeManager.borderColor()));

        EmptyStatePanel emptyState = new EmptyStatePanel(
                IconFactory.Kind.LIBRARY,
                "Your document library is empty",
                "Upload TXT, PDF, DOCX, CSV, Markdown, or HTML documents, or load the built-in educational sample corpus.",
                "Load Sample Corpus",
                mainFrame::triggerSampleImport
        );

        tableCardContainer.setOpaque(false);
        tableCardContainer.add(emptyState, "EMPTY");
        tableCardContainer.add(tableScroll, "TABLE");

        RoundedPanel previewCard = new RoundedPanel(14, true);
        previewCard.setLayout(new BorderLayout(0, 8));
        previewCard.setBorder(new EmptyBorder(12, 14, 12, 14));

        JPanel previewHead = new JPanel(new BorderLayout(8, 4));
        previewHead.setOpaque(false);
        JPanel metaText = new JPanel();
        metaText.setOpaque(false);
        metaText.setLayout(new BoxLayout(metaText, BoxLayout.Y_AXIS));
        metaTitle.setFont(metaTitle.getFont().deriveFont(Font.BOLD, 14f));
        metaDetails.setForeground(ThemeManager.mutedTextColor());
        metaDetails.setFont(metaDetails.getFont().deriveFont(12f));
        metaText.add(metaTitle);
        metaText.add(metaDetails);

        openOriginalBtn.setEnabled(false);
        openOriginalBtn.addActionListener(e -> openOriginal());

        previewHead.add(metaText, BorderLayout.CENTER);
        previewHead.add(openOriginalBtn, BorderLayout.EAST);

        previewArea.setEditable(false);
        previewArea.setLineWrap(true);
        previewArea.setWrapStyleWord(true);
        previewArea.setBorder(new EmptyBorder(8, 8, 8, 8));
        JScrollPane previewScroll = new JScrollPane(previewArea);
        previewScroll.setBorder(BorderFactory.createLineBorder(ThemeManager.borderColor()));
        previewScroll.getVerticalScrollBar().setUnitIncrement(16);

        previewCard.add(previewHead, BorderLayout.NORTH);
        previewCard.add(previewScroll, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, tableCardContainer, previewCard);
        split.setResizeWeight(0.60);
        split.setDividerLocation(640);
        split.setBorder(null);
        return split;
    }

    private void installDragAndDrop(Component target) {
        new DropTarget(target, new DropTargetAdapter() {
            @Override
            public void drop(DropTargetDropEvent dtde) {
                try {
                    dtde.acceptDrop(DnDConstants.ACTION_COPY);
                    Object data = dtde.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                    if (data instanceof List<?> list) {
                        List<Path> paths = new ArrayList<>();
                        for (Object obj : list) {
                            if (obj instanceof File f) {
                                paths.add(f.toPath());
                            }
                        }
                        if (!paths.isEmpty()) {
                            mainFrame.importPathsInBackground(paths);
                        }
                    }
                    dtde.dropComplete(true);
                } catch (Exception ex) {
                    dtde.rejectDrop();
                    ToastNotification.show(mainFrame, "Drag & drop failed: " + ex.getMessage(), ToastNotification.Level.ERROR);
                }
            }
        });
    }

    private List<DocumentRecord> getSelectedDocuments() {
        int[] rows = table.getSelectedRows();
        List<DocumentRecord> selected = new ArrayList<>();
        for (int r : rows) {
            if (r >= 0 && r < filteredDocs.size()) {
                selected.add(filteredDocs.get(r));
            }
        }
        return selected;
    }

    private void updatePreviewFromSelection() {
        List<DocumentRecord> sel = getSelectedDocuments();
        if (sel.isEmpty()) {
            metaTitle.setText("Select a document to preview");
            metaDetails.setText(" ");
            previewArea.setText("");
            openOriginalBtn.setEnabled(false);
            return;
        }
        DocumentRecord doc = sel.get(0);
        metaTitle.setText(doc.name() + " (" + doc.displayType() + ")");
        String shaShort = doc.sha256() != null && doc.sha256().length() >= 12
                ? doc.sha256().substring(0, 12) + "..." : "n/a";
        metaDetails.setText(String.format("Size: %s | Words: %d | Category: %s | SHA-256: %s",
                FormatUtils.formatBytes(doc.fileSize()), doc.wordCount(), doc.category(), shaShort));
        previewArea.setText(doc.body() == null ? "" : doc.body());
        previewArea.setCaretPosition(0);
        openOriginalBtn.setEnabled(doc.filePath() != null && !doc.filePath().isBlank());
    }

    private void renameSelected() {
        List<DocumentRecord> sel = getSelectedDocuments();
        if (sel.size() != 1) {
            ToastNotification.show(mainFrame, "Select exactly one document to rename.", ToastNotification.Level.INFO);
            return;
        }
        DocumentRecord doc = sel.get(0);
        String newName = JOptionPane.showInputDialog(mainFrame, "Enter new document name:", doc.name());
        if (newName == null || newName.isBlank()) {
            return;
        }
        try {
            controller.getDocumentService().renameDocument(doc.id(), newName);
            controller.notifyDataChanged();
            ToastNotification.show(mainFrame, "Document renamed.", ToastNotification.Level.SUCCESS);
        } catch (Exception ex) {
            ToastNotification.show(mainFrame, "Rename failed: " + ex.getMessage(), ToastNotification.Level.ERROR);
        }
    }

    private void editMetadataSelected() {
        List<DocumentRecord> sel = getSelectedDocuments();
        if (sel.size() != 1) {
            ToastNotification.show(mainFrame, "Select one document to edit category & tags.", ToastNotification.Level.INFO);
            return;
        }
        DocumentRecord doc = sel.get(0);
        JTextField categoryField = new JTextField(doc.category());
        JTextField tagsField = new JTextField(String.join(", ", doc.tags()));
        JPanel form = new JPanel(new GridLayout(4, 1, 4, 4));
        form.add(new JLabel("Category:"));
        form.add(categoryField);
        form.add(new JLabel("Tags (comma-separated):"));
        form.add(tagsField);

        int res = JOptionPane.showConfirmDialog(mainFrame, form, "Edit Metadata - " + doc.name(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) {
            return;
        }
        List<String> tags = Arrays.stream(tagsField.getText().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        try {
            controller.getDocumentService().updateDocumentMetadata(doc.id(), categoryField.getText(), tags);
            controller.notifyDataChanged();
            ToastNotification.show(mainFrame, "Metadata updated.", ToastNotification.Level.SUCCESS);
        } catch (Exception ex) {
            ToastNotification.show(mainFrame, "Update failed: " + ex.getMessage(), ToastNotification.Level.ERROR);
        }
    }

    private void reindexSelected() {
        List<DocumentRecord> sel = getSelectedDocuments();
        if (sel.isEmpty()) {
            ToastNotification.show(mainFrame, "Select one or more documents to reindex.", ToastNotification.Level.INFO);
            return;
        }
        mainFrame.setBusy(true, "Reindexing selected documents...");
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                for (DocumentRecord d : sel) {
                    controller.getDocumentService().reindexDocument(d.id());
                }
                return null;
            }

            @Override
            protected void done() {
                mainFrame.setBusy(false, "Ready");
                try {
                    get();
                    controller.notifyDataChanged();
                    ToastNotification.show(mainFrame, "Reindexed " + sel.size() + " document(s).", ToastNotification.Level.SUCCESS);
                } catch (Exception ex) {
                    ToastNotification.show(mainFrame, "Reindex failed: " + ex.getMessage(), ToastNotification.Level.ERROR);
                }
            }
        }.execute();
    }

    private void removeSampleDocuments() {
        int choice = JOptionPane.showConfirmDialog(mainFrame,
                "Remove all built-in Sample Documents? User-uploaded documents will not be affected.",
                "Remove Sample Documents", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }
        mainFrame.setBusy(true, "Removing sample documents...");
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                return controller.getDocumentService().removeSampleDocuments();
            }

            @Override
            protected void done() {
                mainFrame.setBusy(false, "Ready");
                try {
                    int removed = get();
                    controller.notifyDataChanged();
                    ToastNotification.show(mainFrame,
                            "Removed " + removed + " sample document(s). User files preserved.",
                            ToastNotification.Level.SUCCESS);
                } catch (Exception ex) {
                    ToastNotification.show(mainFrame, "Failed removing samples: " + ex.getMessage(),
                            ToastNotification.Level.ERROR);
                }
            }
        }.execute();
    }

    private void deleteSelected() {
        List<DocumentRecord> sel = getSelectedDocuments();
        if (sel.isEmpty()) {
            ToastNotification.show(mainFrame, "Select one or more documents to delete.", ToastNotification.Level.INFO);
            return;
        }
        String msg = sel.size() == 1
                ? "Delete \"" + sel.get(0).name() + "\" and remove its index postings?"
                : "Delete " + sel.size() + " selected documents and remove their index postings?";
        int choice = JOptionPane.showConfirmDialog(mainFrame, msg, "Confirm Deletion",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }
        List<Long> ids = sel.stream().map(DocumentRecord::id).toList();
        mainFrame.setBusy(true, "Deleting documents...");
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                return controller.getDocumentService().deleteDocuments(ids);
            }

            @Override
            protected void done() {
                mainFrame.setBusy(false, "Ready");
                try {
                    int deleted = get();
                    controller.notifyDataChanged();
                    ToastNotification.show(mainFrame, "Deleted " + deleted + " document(s).", ToastNotification.Level.SUCCESS);
                } catch (Exception ex) {
                    ToastNotification.show(mainFrame, "Delete failed: " + ex.getMessage(), ToastNotification.Level.ERROR);
                }
            }
        }.execute();
    }

    private void openOriginal() {
        List<DocumentRecord> sel = getSelectedDocuments();
        if (sel.isEmpty()) return;
        try {
            controller.getDocumentService().openOriginalDocument(sel.get(0));
        } catch (Exception ex) {
            ToastNotification.show(mainFrame, ex.getMessage(), ToastNotification.Level.WARNING);
        }
    }

    private void applyFilters() {
        String q = filterField.getText().trim().toLowerCase(Locale.ROOT);
        String type = (String) typeFilterBox.getSelectedItem();
        String cat = (String) categoryFilterBox.getSelectedItem();

        filteredDocs = allDocs.stream().filter(d -> {
            if (type != null && !"All".equalsIgnoreCase(type) && !type.equalsIgnoreCase(d.displayType())) {
                return false;
            }
            if ("Sample Documents".equals(cat)
                    && !com.textsearch.services.DocumentService.SAMPLE_CATEGORY.equals(d.category())) {
                return false;
            }
            if ("User Uploaded".equals(cat)
                    && com.textsearch.services.DocumentService.SAMPLE_CATEGORY.equals(d.category())) {
                return false;
            }
            if (!q.isEmpty()) {
                boolean nameMatch = d.name() != null && d.name().toLowerCase(Locale.ROOT).contains(q);
                boolean catMatch = d.category() != null && d.category().toLowerCase(Locale.ROOT).contains(q);
                boolean tagMatch = d.tags() != null && d.tags().stream().anyMatch(t -> t.toLowerCase(Locale.ROOT).contains(q));
                return nameMatch || catMatch || tagMatch;
            }
            return true;
        }).toList();

        tableModel.setRowCount(0);
        for (DocumentRecord d : filteredDocs) {
            tableModel.addRow(new Object[]{
                    d.id(),
                    d.name(),
                    d.displayType(),
                    FormatUtils.formatBytes(d.fileSize()),
                    d.wordCount(),
                    d.category(),
                    String.join(", ", d.tags()),
                    d.createdAt()
            });
        }

        CardLayout cl = (CardLayout) tableCardContainer.getLayout();
        cl.show(tableCardContainer, filteredDocs.isEmpty() ? "EMPTY" : "TABLE");
    }

    @Override
    public void refreshData() {
        new SwingWorker<List<DocumentRecord>, Void>() {
            @Override
            protected List<DocumentRecord> doInBackground() throws Exception {
                return controller.getDocumentService().getAllDocuments();
            }

            @Override
            protected void done() {
                try {
                    allDocs = get();
                    applyFilters();
                } catch (Exception ex) {
                    ToastNotification.show(mainFrame, "Failed loading documents: " + ex.getMessage(), ToastNotification.Level.ERROR);
                }
            }
        }.execute();
    }
}
