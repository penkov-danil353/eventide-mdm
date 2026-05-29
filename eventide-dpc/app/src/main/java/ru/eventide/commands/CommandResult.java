package ru.eventide.commands;

import org.json.JSONObject;

public class CommandResult {
    public String commandId;
    public String status;
    public String errorMessage;
    public JSONObject data;

    public CommandResult(String commandId) {
        this.commandId = commandId;
    }
}