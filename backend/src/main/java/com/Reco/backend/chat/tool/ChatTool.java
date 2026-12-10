package com.Reco.backend.chat.tool;

import com.Reco.backend.model.User;

import java.util.Map;

/** A single registered action. Implementations always call existing services. */
public interface ChatTool {

    String name();

    String description();

    Map<String, Object> parameters();

    boolean readOnly();

    ToolResult execute(Map<String, Object> args, User user);
}
