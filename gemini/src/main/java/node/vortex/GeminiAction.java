package node.vortex;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import okhttp3.*;
import org.jetbrains.annotations.NotNull;
import java.io.IOException;

public class GeminiAction extends AnAction {
    private static final String API_KEY = "AIzaSyCjpy0yLY0bAcZkHk6mF2dl3oGnD2gadxU";
    private static final String API_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=" + API_KEY;

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        if (project == null) return;

        String question = Messages.showInputDialog(project, "Запрос для Gemini:", "VortexNode AI", Messages.getQuestionIcon());
        if (question == null || question.isEmpty()) return;

        Editor editor = FileEditorManager.getInstance(project).getSelectedTextEditor();
        if (editor == null) return;

        OkHttpClient client = new OkHttpClient();
        String escaped = question.replace("\"", "\\\"");
        String json = "{ \"contents\": [{ \"parts\": [{ \"text\": \"" + escaped + ". Пиши только код.\" }] }] }";
        
        RequestBody body = RequestBody.create(json, MediaType.parse("application/json; charset=utf-8"));
        Request request = new Request.Builder().url(API_URL).post(body).build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NotNull Call call, @NotNull IOException ex) {
                ApplicationManager.getApplication().invokeLater(() -> 
                    Messages.showErrorDialog("Сеть легла: " + ex.getMessage(), "Ошибка"));
            }

            @Override
            public void onResponse(@NotNull Call call, @NotNull Response response) throws IOException {
                try (ResponseBody responseBody = response.body()) {
                    if (!response.isSuccessful() || responseBody == null) return;
                    
                    String rawJson = responseBody.string();
                    JsonObject jsonObject = JsonParser.parseString(rawJson).getAsJsonObject();
                    String result = jsonObject.getAsJsonArray("candidates")
                            .get(0).getAsJsonObject()
                            .getAsJsonObject("content")
                            .getAsJsonArray("parts")
                            .get(0).getAsJsonObject()
                            .get("text").getAsString();

                    ApplicationManager.getApplication().invokeLater(() -> {
                        WriteCommandAction.runWriteCommandAction(project, () -> {
                            Document document = editor.getDocument();
                            document.insertString(editor.getCaretModel().getOffset(), "\n" + result.trim() + "\n");
                        });
                    });
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            }
        });
    }
}
