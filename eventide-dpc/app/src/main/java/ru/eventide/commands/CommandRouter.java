package ru.eventide.commands;

import android.content.Context;
import org.json.JSONObject;

public class CommandRouter {
    private final DeviceController deviceController;

    public CommandRouter(Context context) {
        this.deviceController = new DeviceController(context);
    }

    public CommandResult routeCommand(String commandId, String type, JSONObject payload) {
        CommandResult result = new CommandResult(commandId);

        try {
            switch (type) {
                case "lock_device":
                    deviceController.lockDevice();
                    result.status = "completed";
                    break;

                case "reboot_device":
                    deviceController.rebootDevice(payload);
                    result.status = "completed";
                    break;

                case "send_notification":
                    deviceController.sendNotification(payload);
                    result.status = "completed";
                    break;

                default:
                    result.status = "failed";
                    result.errorMessage = "Unknown command type: " + type;
                    break;
            }
        } catch (Exception e) {
            result.status = "failed";
            result.errorMessage = e.getMessage() != null ? e.getMessage() : "undefined error";
        }

        return result;
    }
}