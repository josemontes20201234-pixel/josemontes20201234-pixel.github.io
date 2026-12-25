package org.json;

import java.util.HashMap;
import java.util.Map;

/** Mínimo de org.json para probar Tamano en la compu (en el teléfono se usa el de Android). */
public class JSONObject {
    public static final Object NULL = new Object();
    private final Map<String, Object> m = new HashMap<>();
    public JSONObject() { }
    public JSONObject put(String k, Object v) { m.put(k, v); return this; }
    public JSONObject put(String k, double v) { m.put(k, v); return this; }
    public JSONObject put(String k, int v) { m.put(k, (double) v); return this; }
    public double optDouble(String k, double d) { Object v = m.get(k); return v instanceof Number ? ((Number) v).doubleValue() : d; }
    public double optDouble(String k) { return optDouble(k, Double.NaN); }
    public String optString(String k) { return optString(k, ""); }
    public String optString(String k, String d) { Object v = m.get(k); return v == null ? d : String.valueOf(v); }
    public JSONObject optJSONObject(String k) { Object v = m.get(k); return v instanceof JSONObject ? (JSONObject) v : null; }
}
