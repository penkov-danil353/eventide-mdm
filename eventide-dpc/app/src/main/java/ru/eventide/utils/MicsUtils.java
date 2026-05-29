package ru.eventide.utils;

import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.TreeMap;


public class MicsUtils {
    private static final String TAG = "MicsUtils";
    private static final Gson gson = new Gson();

    public static String calculateHash(JSONObject json) {
        String jsonString = json.toString();
        JsonObject newJson = JsonParser.parseString(jsonString).getAsJsonObject();
        return calculateHash(newJson);
    }

    public static String calculateHash(JsonObject json) {
        if (json == null) return "";
        try {
            JsonElement sortedJson = sortElements(json);
            String deterministicString = gson.toJson(sortedJson);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(deterministicString.getBytes(StandardCharsets.UTF_8));
            return bytesToHex(hash);
        } catch (Exception e) {
            Log.e(TAG, "calculateHash error: " + e);
            return "";
        }
    }

    private static JsonElement sortElements(JsonElement element) {
        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            TreeMap<String, JsonElement> map = new TreeMap<>();
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                map.put(entry.getKey(), sortElements(entry.getValue()));
            }

            JsonObject sortedObj = new JsonObject();
            for (Map.Entry<String, JsonElement> entry : map.entrySet()) {
                sortedObj.add(entry.getKey(), entry.getValue());
            }
            return sortedObj;
        } else if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            JsonArray sortedArray = new JsonArray();
            for (JsonElement e : array) {
                sortedArray.add(sortElements(e));
            }
            return sortedArray;
        }
        return element;
    }

    public static String bytesToHex(byte[] bytes) {
        byte[] hexArray = "0123456789ABCDEF".getBytes(StandardCharsets.US_ASCII);
        byte[] hexChars = new byte[bytes.length * 2];
        for (int j = 0; j < bytes.length; j++) {
            int v = bytes[j] & 0xFF;
            hexChars[j * 2] = hexArray[v >>> 4];
            hexChars[j * 2 + 1] = hexArray[v & 0x0F];
        }
        return new String(hexChars, StandardCharsets.UTF_8);
    }

}
