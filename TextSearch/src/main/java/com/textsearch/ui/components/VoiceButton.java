package com.textsearch.ui.components;

import com.fasterxml.jackson.databind.ObjectMapper;
import javax.swing.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;

public final class VoiceButton extends JButton {
    private volatile Process process;
    private volatile boolean stopping;
    private SwingWorker<Void,String> worker;
    public VoiceButton(Consumer<String> transcript) {
        super("Microphone");
        setToolTipText("Start offline voice input");
        addActionListener(e -> {
            if(worker!=null && !worker.isDone()) { stopRecording(); return; }
            String model=System.getProperty("indexora.voice.model",System.getenv("INDEXORA_VOSK_MODEL"));
            if(model==null || !Files.isDirectory(Path.of(model))) {
                JOptionPane.showMessageDialog(this,"Install an offline Vosk model and set INDEXORA_VOSK_MODEL to its directory. See AI_SETUP.md.");
                return;
            }
            if(JOptionPane.showConfirmDialog(this,"Start recording from the selected microphone?","Offline voice input",
                    JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION) return;
            String interpreter=Files.isRegularFile(Path.of(".voice-env/Scripts/python.exe")) ? ".voice-env/Scripts/python.exe" : "python";
            var args=new ArrayList<>(List.of(System.getProperty("indexora.voice.python",interpreter),"-X","utf8",
                    "tools/voice_search.py","--model",model));
            String device=System.getProperty("indexora.voice.device","");
            if(!device.isBlank()) { args.add("--device"); args.add(device); }
            stopping=false;
            setText("Stop recording");
            worker=new SwingWorker<>() {
                protected Void doInBackground() throws Exception {
                    var child=new ProcessBuilder(args).redirectError(ProcessBuilder.Redirect.DISCARD).start();
                    process=child;
                    if(stopping) child.getOutputStream().close();
                    var mapper=new ObjectMapper();
                    var finalText=new StringBuilder();
                    try(var reader=child.inputReader(StandardCharsets.UTF_8)) {
                        String line;
                        while((line=reader.readLine())!=null) {
                            var message=mapper.readTree(line);
                            if(message.has("error")) throw new IOException(message.get("error").asText());
                            if(message.has("text")) finalText.append(message.get("text").asText()).append(' ');
                            publish((finalText+message.path("partial").asText()).strip());
                        }
                        if(child.waitFor()!=0) throw new IOException("Voice helper failed. Check Python, Vosk, the model, and microphone permissions.");
                    } finally { child.destroyForcibly(); process=null; }
                    return null;
                }
                protected void process(List<String> values) { transcript.accept(values.get(values.size()-1)); }
                protected void done() {
                    setText("Microphone");
                    try { get(); } catch(Exception failed) { JOptionPane.showMessageDialog(VoiceButton.this,failed.getMessage()); }
                }
            };
            worker.execute();
        });
        addHierarchyListener(e -> { if (!isShowing()) stopRecording(); });
    }
    private void stopRecording() {
        stopping=true;
        var child=process;
        if(child!=null) try { child.getOutputStream().close(); } catch(IOException ignored) { child.destroy(); }
    }
}
