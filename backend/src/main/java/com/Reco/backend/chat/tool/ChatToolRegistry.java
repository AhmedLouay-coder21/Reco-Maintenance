package com.Reco.backend.chat.tool;

import com.Reco.backend.chat.provider.ToolDefinition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The only path from a model tool call to an executable action. */
@Component
public class ChatToolRegistry {

    private final List<ChatTool> tools;

    private final Map<String, ChatTool> byName;

    @Value("${app.chat.actions.enabled:true}")
    private boolean actionsEnabled;

    public ChatToolRegistry(List<ChatTool> tools) {
        this.tools = tools;
        Map<String, ChatTool> map = new LinkedHashMap<>();
        tools.forEach(tool -> map.put(tool.name(), tool));
        this.byName = Map.copyOf(map);
    }

    public ChatTool get(String name) {
        ChatTool tool = byName.get(name);
        if (tool == null) {
            throw new IllegalArgumentException("Unknown tool: " + name);
        }
        return tool;
    }

    public List<ToolDefinition> definitions() {
        return tools.stream()
                .filter(tool -> actionsEnabled || tool.readOnly())
                .map(tool -> new ToolDefinition(tool.name(), tool.description(), tool.parameters()))
                .toList();
    }

    public boolean has(String name) {
        return byName.containsKey(name);
    }

    /** True only when the tool is currently offered to the model. */
    public boolean isOffered(String name) {
        return definitions().stream().anyMatch(tool -> tool.name().equals(name));
    }
}
