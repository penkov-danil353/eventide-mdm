package ru.eventide.policies;

import org.json.JSONObject;

public interface PolicyHandler {
    void apply(JSONObject policyJson) throws Exception;
    void clear() throws Exception;
}
