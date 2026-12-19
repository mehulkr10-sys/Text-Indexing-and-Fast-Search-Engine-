package com.textsearch.ui.pages;

import com.textsearch.controllers.BackendAppController;
import com.textsearch.models.DocumentRecord;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;

public final class FrontendKnowledgeGraphPage extends JPanel implements FrontendRefreshablePage {
    record Node(String label,double x,double y,Color color,DocumentRecord doc) {}
    record Edge(Node from,Node to,int weight, boolean semantic) {}
    record Graph(List<Node> nodes,List<Edge> edges) {}
    private final BackendAppController app;
    private final Drawing drawing=new Drawing();
    private Graph graph=new Graph(List.of(),List.of());
    private final JTextField filter=new JTextField(16);
    private final JLabel details=new JLabel("Select a node");
    private Node selected;
    private double zoom=1,dx,dy;
    private int generation;
    public FrontendKnowledgeGraphPage(BackendAppController app) {
        super(new BorderLayout()); this.app=app;
        JPanel tools=new JPanel(new FlowLayout(FlowLayout.LEFT));
        tools.add(new JLabel("Find node"));tools.add(filter);
        filter.addActionListener(e->drawing.repaint());
        JButton open=new JButton("Open document");
        open.addActionListener(e->{ if(selected!=null && selected.doc()!=null) {
            try{app.getDocumentService().openOriginalDocument(selected.doc());}catch(Exception error){details.setText(error.getMessage());}
        }});
        tools.add(open);
        JButton export=new JButton("Save PNG");
        export.addActionListener(e->{
            var chooser=new JFileChooser();
            if(chooser.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION) return;
            var image=new BufferedImage(drawing.getWidth(),drawing.getHeight(),BufferedImage.TYPE_INT_RGB);
            var g=image.createGraphics(); try{drawing.paint(g);}finally{g.dispose();}
            try(var out=java.nio.file.Files.newOutputStream(chooser.getSelectedFile().toPath(),java.nio.file.StandardOpenOption.CREATE_NEW)){
                javax.imageio.ImageIO.write(image,"png",out);
            }catch(Exception ex){details.setText(ex.getMessage());}
        });
        tools.add(export);add(tools,BorderLayout.NORTH);add(drawing,BorderLayout.CENTER);add(details,BorderLayout.SOUTH);
    }
    public void refreshData(){
        int version=++generation;
        new SwingWorker<Graph,Void>(){
            protected Graph doInBackground() throws Exception{
                var docs=app.getDocumentService().getAllDocuments().stream().limit(30).toList();
                var nodes=new ArrayList<Node>();var edges=new ArrayList<Edge>();var topics=new LinkedHashMap<String,Node>();
                for(int i=0;i<docs.size();i++){
                    var doc=docs.get(i);double a=2*Math.PI*i/docs.size();
                    var node=new Node(doc.name(),255*Math.cos(a),205*Math.sin(a),
                            Color.getHSBColor(Math.floorMod(doc.category().hashCode(),360)/360f,.65f,.75f),doc);
                    nodes.add(node);
                    Map<String,Integer> counts=new HashMap<>();
                    var body=doc.body().substring(0,Math.min(16000,doc.body().length()));
                    for(String term:app.getSearchEngine().getPreprocessor().process(body)) counts.merge(term,1,Integer::sum);
                    var terms=counts.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()
                            .thenComparing(Map.Entry.comparingByKey())).limit(2).toList();
                    for(var entry:terms){
                        String term=entry.getKey();
                        var topic=topics.computeIfAbsent(term,key->{double angle=topics.size()*2.399963;
                            double radius=20+14*Math.sqrt(topics.size());return new Node(key,radius*Math.cos(angle),radius*Math.sin(angle),new Color(234,88,12),null);});
                        edges.add(new Edge(node,topic,entry.getValue(),false));
                    }
                }
                addSemanticEdges(nodes, edges);
                nodes.addAll(topics.values());return new Graph(nodes,edges);
            }
            protected void done(){if(version!=generation)return;try{graph=get();selected=null;drawing.repaint();
                details.setText(graph.nodes().size()+" nodes • drag to pan, scroll to zoom");}catch(Exception ex){details.setText(ex.getMessage());}}
        }.execute();
    }

    private void addSemanticEdges(List<Node> nodes, List<Edge> edges) throws java.sql.SQLException {
        if (nodes.size() < 2) return;
        var byId = new HashMap<Long, Node>();
        for (Node node : nodes) byId.put(node.doc().id(), node);
        var vectors = app.getDatabaseManager().execute(connection -> {
            var values = new LinkedHashMap<Node,float[]>();
            String ids = String.join(",", Collections.nCopies(nodes.size(), "?"));
            try (var statement = connection.prepareStatement("""
                    SELECT d.id,v.vector FROM document_vectors v JOIN documents d
                    ON d.id=v.document_id AND d.sha256=v.content_hash
                    WHERE v.ordinal=0 AND d.id IN (%s)
                    AND v.model=(SELECT model FROM document_vectors ORDER BY rowid DESC LIMIT 1)
                    """.formatted(ids))) {
                int parameter = 1;
                for (Node node : nodes) statement.setLong(parameter++, node.doc().id());
                try (var rows = statement.executeQuery()) {
                    while (rows.next()) {
                        var buffer = java.nio.ByteBuffer.wrap(rows.getBytes(2)).asFloatBuffer();
                        var vector = new float[buffer.remaining()];
                        buffer.get(vector);
                        values.put(byId.get(rows.getLong(1)), vector);
                    }
                }
            }
            return new ArrayList<>(values.entrySet());
        });
        for (int i = 0; i < vectors.size(); i++) {
            var left = vectors.get(i);
            for (int j = i + 1; j < vectors.size(); j++) {
                var right = vectors.get(j);
                if (left.getValue().length != right.getValue().length) continue;
                double similarity = com.textsearch.ai.SemanticSearch.cosine(left.getValue(), right.getValue());
                if (similarity >= 0.8) edges.add(new Edge(left.getKey(), right.getKey(), (int) (similarity * 10), true));
            }
        }
    }
    private class Drawing extends JPanel{
        private Point previous;
        Drawing(){
            setBackground(Color.WHITE);
            var mouse=new MouseAdapter(){
                public void mousePressed(MouseEvent e){previous=e.getPoint();}
                public void mouseDragged(MouseEvent e){dx+=e.getX()-previous.x;dy+=e.getY()-previous.y;previous=e.getPoint();repaint();}
                public void mouseWheelMoved(MouseWheelEvent e){zoom=Math.max(.4,Math.min(4,zoom*Math.pow(1.12,-e.getWheelRotation())));repaint();}
                public void mouseClicked(MouseEvent e){
                    double x=(e.getX()-getWidth()/2.0-dx)/zoom,y=(e.getY()-getHeight()/2.0-dy)/zoom;
                    selected=graph.nodes().stream().min(Comparator.comparingDouble(n->Point2D.distance(n.x,n.y,x,y))).orElse(null);
                    if(selected!=null && Point2D.distance(selected.x,selected.y,x,y)>15)selected=null;
                    details.setText(selected==null?"Select a node":selected.label+(selected.doc==null?"":" • "+selected.doc.filePath()));
                    repaint();
                }
            };
            addMouseListener(mouse);addMouseMotionListener(mouse);addMouseWheelListener(mouse);
        }
        protected void paintComponent(Graphics graphics){
            super.paintComponent(graphics);var g=(Graphics2D)graphics.create();
            try{
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g.translate(getWidth()/2.0+dx,getHeight()/2.0+dy);g.scale(zoom,zoom);
                for(var edge:graph.edges){
                    g.setColor(edge.semantic ? new Color(86, 133, 171, 140) : Color.LIGHT_GRAY);
                    g.setStroke(new BasicStroke((float)Math.min(4,1+Math.log(edge.weight))));
                    g.draw(new Line2D.Double(edge.from.x,edge.from.y,edge.to.x,edge.to.y));
                }
                String match=filter.getText().strip().toLowerCase(Locale.ROOT);
                for(var node:graph.nodes){
                    g.setColor(node.color);g.fill(new Ellipse2D.Double(node.x-6,node.y-6,12,12));
                    g.setColor(Color.BLACK);
                    if(node==selected || (!match.isEmpty() && node.label.toLowerCase(Locale.ROOT).contains(match)))g.draw(new Ellipse2D.Double(node.x-9,node.y-9,18,18));
                    if(node.doc==null || node==selected || zoom>1.5)g.drawString(node.label,(float)node.x+8,(float)node.y);
                }
            }finally{g.dispose();}
        }
    }
}
