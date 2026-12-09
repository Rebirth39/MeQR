package com.lucasli.meqr;

import org.json.JSONException;
import org.json.JSONObject;

final class CardDecoration {
    final int slot;
    String imagePath;
    float rotation;
    float scale;
    // Free center position normalized to the card; null keeps the legacy per-slot anchor.
    Float x;
    Float y;

    CardDecoration(int slot, String imagePath, float rotation, float scale) {
        this.slot = slot;
        this.imagePath = imagePath;
        this.rotation = Float.isFinite(rotation) ? Math.max(-180, Math.min(180, rotation)) : 0;
        this.scale = Float.isFinite(scale) ? Math.max(0.6f, Math.min(1.25f, scale)) : 1;
    }

    boolean hasPosition() {
        return x != null && y != null;
    }

    void setPosition(float nx, float ny) {
        x = clampPosition(nx);
        y = clampPosition(ny);
    }

    private static float clampPosition(float value) {
        if (!Float.isFinite(value)) return 0.5f;
        return Math.max(-0.1f, Math.min(1.1f, value));
    }

    JSONObject toJson() throws JSONException {
        JSONObject object = new JSONObject();
        object.put("slot", slot);
        object.put("imagePath", imagePath);
        object.put("rotation", rotation);
        object.put("scale", scale);
        if (hasPosition()) {
            object.put("x", x.doubleValue());
            object.put("y", y.doubleValue());
        }
        return object;
    }

    static CardDecoration fromJson(JSONObject object) {
        int slot = object.optInt("slot", -1);
        String path = object.optString("imagePath", "");
        if (slot < 0 || slot >= 3 || path.isEmpty()) return null;
        CardDecoration decoration = new CardDecoration(slot, path, (float) object.optDouble("rotation", 0),
                (float) object.optDouble("scale", 1));
        if (object.has("x") && object.has("y")) {
            decoration.setPosition((float) object.optDouble("x", 0.5), (float) object.optDouble("y", 0.5));
        }
        return decoration;
    }
}
