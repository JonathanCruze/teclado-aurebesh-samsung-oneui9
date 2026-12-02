package com.aurebesh.teclado;

import com.aurebesh.teclado.llm.ChatMessage;
import com.aurebesh.teclado.llm.LlmEngine;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Cliente minimo de un servidor compatible con la API de OpenAI (Ollama, LM Studio, llama.cpp, o un servicio en la
 * nube que hable ese dialecto): {@code POST {base}/chat/completions} con {@code stream:true} leido como SSE, y
 * {@code GET {base}/models} para la lista de modelos. La cabecera Authorization solo se envia si
 * hay clave. Tiempos de espera de 60 s. Solo se habla con la direccion que configuro el usuario.
 * <p>
 * Hay servidores que rechazan con un 400 los parametros de muestreo (temperature, top_p) o las secuencias de parada:
 * son modelos alojados que razonan antes de responder y solo admiten sus valores de fabrica. Con ellos la peticion se
 * repite una vez en su forma minima ({@link #body}), con margen de salida para ese razonamiento, y se recuerda para
 * no pagar el viaje de mas en cada peticion.
 */
final class AiRemote {

    private static final int TIMEOUT_MS = 60000;
    /** Margen que se suma al tope de salida en la peticion minima: lo que el modelo gasta razonando cuenta en ese tope. */
    static final int STRICT_ROOM = 2048;
    /**
     * Direccion (ya normalizada) y modelo del ultimo servidor que rechazo la peticion completa y acepto la minima. Van
     * juntos: en una misma direccion puede haber modelos que si admiten el muestreo.
     */
    private static volatile String strictBase;

    /** Olvida que servidor pidio la peticion minima (para pruebas). */
    static void forgetStrict() { strictBase = null; }

    /** Margen de la peticion minima de esta instancia; la prueba de conexion va sin el (le basta un 2xx). */
    private int room = STRICT_ROOM;
    /** Es la prueba de conexion: un 2xx sin texto (tope agotado antes de escribir) tambien vale. */
    private boolean probe;

    /** Respuesta HTTP que no es 2xx, con su codigo: un 400 es el que da pie a repetir con la peticion minima. */
    static final class HttpStatus extends IOException {
        final int code;
        HttpStatus(int code, String message) { super(message); this.code = code; }
    }
    static final String[] STOP = {"<|im_end|>", "<|im_start|>", "<|endoftext|>", "\n\n\n"};

    private final AtomicBoolean cancelled = new AtomicBoolean();
    private volatile HttpURLConnection conn;

    /** Corta la peticion en curso (se puede llamar desde cualquier hilo). */
    void cancel() {
        cancelled.set(true);
        final HttpURLConnection h = conn;
        if (h != null) {
            Thread t = new Thread(new Runnable() {
                @Override public void run() { try { h.disconnect(); } catch (Exception ignored) { } }
            });
            t.setDaemon(true);
            t.start();
        }
    }

    boolean isCancelled() { return cancelled.get(); }

    /**
     * Envia la conversacion y va entregando los trozos de texto al oyente; devuelve el texto
     * completo. El oyente puede devolver false para parar.
     */
    String chat(String baseUrl, String key, String model, List<ChatMessage> messages, LlmEngine.Options o,
                LlmEngine.TokenListener listener) throws IOException {
        String base = normalize(baseUrl, key) + "\n" + (model == null ? "" : model.trim());
        boolean strict = base.equals(strictBase);
        try {
            return send(baseUrl, key, body(model, messages, o, strict, room), listener);
        } catch (HttpStatus e) {
            if (strict || e.code != 400 || cancelled.get()) throw e;
            String text = send(baseUrl, key, body(model, messages, o, true, room), listener);   // si tambien falla, sale su error
            strictBase = base;
            return text;
        }
    }

    /**
     * Cuerpo de la peticion. Completa: con temperature, top_p, max_tokens y las secuencias de parada de los modelos
     * locales. Minima ({@code strict}): solo modelo, mensajes y un tope de salida con margen
     * ({@link #STRICT_ROOM}); el largo de la respuesta lo fija entonces la instruccion, no el tope.
     */
    static JSONObject body(String model, List<ChatMessage> messages, LlmEngine.Options o, boolean strict) throws IOException {
        return body(model, messages, o, strict, STRICT_ROOM);
    }

    static JSONObject body(String model, List<ChatMessage> messages, LlmEngine.Options o, boolean strict, int room) throws IOException {
        JSONObject body = new JSONObject();
        try {
            body.put("model", model == null || model.trim().isEmpty() ? "default" : model.trim());
            JSONArray msgs = new JSONArray();
            for (ChatMessage m : messages) {
                JSONObject j = new JSONObject();
                j.put("role", m.role);
                j.put("content", m.content);
                msgs.put(j);
            }
            body.put("messages", msgs);
            body.put("stream", true);
            if (strict) {
                body.put("max_completion_tokens", o.maxTokens + room);
            } else {
                body.put("temperature", o.temperature);
                body.put("top_p", o.topP);
                body.put("max_tokens", o.maxTokens);
                JSONArray stop = new JSONArray();
                for (String s : STOP) stop.put(s);
                body.put("stop", stop);
            }
        } catch (JSONException e) {
            throw new IOException(e.getMessage());
        }
        return body;
    }

    /** Envia un cuerpo ya construido y lee la respuesta; lanza {@link HttpStatus} si el servidor no responde 2xx. */
    private String send(String baseUrl, String key, JSONObject body, LlmEngine.TokenListener listener) throws IOException {
        HttpURLConnection h = open(endpoint(baseUrl, key, "chat/completions"), key);
        conn = h;
        StringBuilder full = new StringBuilder();
        try {
            h.setRequestMethod("POST");
            h.setDoOutput(true);
            h.setRequestProperty("Content-Type", "application/json");
            h.setRequestProperty("Accept", "text/event-stream");
            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            OutputStream out = h.getOutputStream();
            out.write(payload);
            out.close();
            int code = h.getResponseCode();
            if (code / 100 != 2) throw new HttpStatus(code, httpError(h, code));
            String type = h.getContentType();
            InputStream in = h.getInputStream();
            if (type != null && type.contains("application/json") && !type.contains("stream")) {
                // El servidor ignoro stream=true: respuesta completa en un solo JSON.
                String text = readAll(in);
                String piece = parseMessage(text);
                if (piece != null && !piece.isEmpty()) {
                    full.append(piece);
                    listener.onToken(piece);
                }
                return full.toString();
            }
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            try {
                String line;
                String finish = null;
                while ((line = r.readLine()) != null) {
                    if (cancelled.get()) break;
                    if (line.startsWith("data:")) {
                        String data = line.substring(5).trim();
                        if (data.equals("[DONE]")) break;
                        if (data.isEmpty()) continue;
                        String piece = parseDelta(data);
                        if (piece == null || piece.isEmpty()) {
                            // Un evento sin texto: puede ser un error a mitad de flujo (el servidor ya habia dicho 200) o el final
                            String failure = streamError(data);
                            if (failure != null) throw new IOException(failure);
                            String fin = finishReason(data);
                            if (fin != null) finish = fin;
                            continue;
                        }
                        full.append(piece);
                        if (!listener.onToken(piece)) break;
                    } else if (line.startsWith("{")) {
                        // Ollama nativo u otro servidor que emite NDJSON sin prefijo
                        String piece = parseDelta(line);
                        if (piece == null) piece = parseMessage(line);
                        if (piece == null || piece.isEmpty()) {
                            String failure = streamError(line);
                            if (failure != null) throw new IOException(failure);
                            continue;
                        }
                        full.append(piece);
                        if (!listener.onToken(piece)) break;
                    }
                }
                // El modelo gasto todo el tope de salida antes de escribir (razonando): mejor decirlo que un resultado vacio
                if (full.length() == 0 && "length".equals(finish) && !cancelled.get() && !probe) {
                    throw new IOException("sin texto: tope de salida agotado");
                }
            } finally {
                try { r.close(); } catch (IOException ignored) { }
            }
            return full.toString();
        } catch (IOException e) {
            if (cancelled.get()) return full.toString();
            throw e;
        } finally {
            conn = null;
            try { h.disconnect(); } catch (Exception ignored) { }
        }
    }

    /** Lista de modelos del servidor ({@code GET {base}/models}, campo data[].id). */
    static List<String> models(String baseUrl, String key) throws IOException {
        HttpURLConnection h = open(endpoint(baseUrl, key, "models"), key);
        try {
            h.setRequestMethod("GET");
            int code = h.getResponseCode();
            if (code / 100 != 2) throw new HttpStatus(code, httpError(h, code));
            String text = readAll(h.getInputStream());
            List<String> out = new ArrayList<>();
            try {
                JSONObject j = new JSONObject(text);
                JSONArray data = j.optJSONArray("data");
                if (data == null) data = j.optJSONArray("models");
                if (data != null) {
                    for (int i = 0; i < data.length(); i++) {
                        JSONObject m = data.optJSONObject(i);
                        if (m == null) continue;
                        String id = m.optString("id", m.optString("name", ""));
                        if (!id.isEmpty()) out.add(id);
                    }
                }
            } catch (JSONException e) {
                throw new IOException("JSON");
            }
            return out;
        } finally {
            h.disconnect();
        }
    }

    /**
     * Comprueba el servidor con una peticion de chat minuscula, para los que no publican {@code GET {base}/models}:
     * si responde, la direccion, la clave y el nombre del modelo valen. Lanza el error del servidor si no.
     */
    static void ping(String baseUrl, String key, String model) throws IOException {
        List<ChatMessage> m = new ArrayList<>();
        m.add(new ChatMessage("user", "ping"));
        LlmEngine.Options o = new LlmEngine.Options();
        o.maxTokens = 16;
        AiRemote r = new AiRemote();
        r.room = 0;                               // sin margen: la prueba no debe costar mas que unos pocos tokens
        r.probe = true;
        r.chat(baseUrl, key, model, m, o, new LlmEngine.TokenListener() {
            @Override public boolean onToken(String piece) { return false; }      // con el primer trozo basta
        });
    }

    // ------------------------------------------------------------------ utilidades

    /** Como {@link #normalize(String, String)} sin clave: para mostrar el nombre del servidor. */
    static String normalize(String url) { return normalize(url, null); }

    /**
     * Normaliza la direccion base escrita por el usuario: anade el esquema si falta, quita barras finales y un
     * "/chat/completions" pegado, y anade "/v1" si no hay ruta. Sin esquema se usa http://, como siempre (Ollama y
     * compania no hablan TLS), salvo cuando hay una clave que proteger y la direccion no es de la red local: entonces
     * https://, para que la clave no viaje en claro por internet. Un esquema escrito a mano se respeta.
     */
    static String normalize(String url, String key) {
        String u = url == null ? "" : url.trim();
        if (u.isEmpty()) return u;
        if (!u.contains("://")) u = (hasKey(key) && !localHost(u) ? "https://" : "http://") + u;
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        if (u.endsWith("/chat/completions")) u = u.substring(0, u.length() - "/chat/completions".length());
        if (u.endsWith("/models")) u = u.substring(0, u.length() - "/models".length());
        int scheme = u.indexOf("://") + 3;
        int slash = u.indexOf('/', scheme);
        if (slash < 0) u = u + "/v1";
        return u;
    }

    /**
     * La direccion (sin esquema) es de la red local: localhost, un nombre sin puntos o de dominio local, una IP
     * privada, de enlace local o de la red compartida de un operador o una VPN (100.64/10), o una IPv6 literal.
     */
    static boolean localHost(String address) {
        String h = address.trim().toLowerCase(java.util.Locale.ROOT);
        int slash = h.indexOf('/');
        if (slash >= 0) h = h.substring(0, slash);
        int at = h.lastIndexOf('@');
        if (at >= 0) h = h.substring(at + 1);
        if (h.startsWith("[")) return localV6(h.substring(1));           // IPv6 literal
        int colon = h.lastIndexOf(':');
        if (colon >= 0 && h.indexOf(':') == colon) h = h.substring(0, colon);
        else if (colon >= 0) return localV6(h);                          // IPv6 sin corchetes
        if (h.endsWith(".")) h = h.substring(0, h.length() - 1);         // "nas.local."
        if (h.isEmpty() || h.indexOf('.') < 0) return true;              // "localhost", "mi-pc"
        if (h.endsWith(".local") || h.endsWith(".lan") || h.endsWith(".home") || h.endsWith(".internal")
                || h.endsWith(".home.arpa") || h.endsWith(".localhost") || h.endsWith(".localdomain")
                || h.endsWith(".intranet") || h.endsWith(".corp") || h.endsWith(".private") || h.endsWith(".test")
                || h.equals("fritz.box") || h.endsWith(".fritz.box") || h.endsWith(".ts.net")) return true;
        String[] p = h.split("\\.");
        if (p.length != 4) return false;
        int[] n = new int[4];
        for (int i = 0; i < 4; i++) {
            try { n[i] = Integer.parseInt(p[i]); } catch (NumberFormatException e) { return false; }
            if (n[i] < 0 || n[i] > 255) return false;
        }
        return n[0] == 0 || n[0] == 10 || n[0] == 127 || (n[0] == 192 && n[1] == 168) || (n[0] == 172 && n[1] >= 16 && n[1] <= 31)
                || (n[0] == 169 && n[1] == 254) || (n[0] == 100 && n[1] >= 64 && n[1] <= 127);
    }

    /** IPv6 de este equipo o de la red local: ::1, de enlace local (fe80::/10) o local unica (fc00::/7). */
    private static boolean localV6(String h) {
        return h.equals("::1") || h.startsWith("::1]") || h.startsWith("fe8") || h.startsWith("fe9") || h.startsWith("fea")
                || h.startsWith("feb") || h.startsWith("fc") || h.startsWith("fd");
    }

    private static boolean hasKey(String key) { return key != null && !key.trim().isEmpty(); }

    /** La clave saldria sin cifrar hacia internet: hay clave, la direccion queda en http y no es de la red local. */
    static boolean keyInClear(String url, String key) {
        if (!hasKey(key)) return false;
        String u = normalize(url, key);
        return u.regionMatches(true, 0, "http://", 0, 7) && !localHost(u.substring(7));
    }

    static String endpoint(String baseUrl, String key, String path) {
        return normalize(baseUrl, key) + "/" + path;
    }

    private static HttpURLConnection open(String url, String key) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(TIMEOUT_MS);
        h.setReadTimeout(TIMEOUT_MS);
        h.setUseCaches(false);
        h.setRequestProperty("User-Agent", "TecladoAurebesh");
        if (key != null && !key.trim().isEmpty()) h.setRequestProperty("Authorization", "Bearer " + key.trim());
        return h;
    }

    private static String httpError(HttpURLConnection h, int code) {
        String msg = "HTTP " + code;
        try {
            InputStream err = h.getErrorStream();
            if (err != null) {
                String body = readAll(err);
                try {
                    JSONObject j = new JSONObject(body);
                    JSONObject e = j.optJSONObject("error");
                    String m = e != null ? e.optString("message", "") : j.optString("error", "");
                    if (!m.isEmpty()) msg += " · " + (m.length() > 80 ? m.substring(0, 80) : m);
                } catch (JSONException ignored) {
                }
            }
        } catch (IOException ignored) {
        }
        return msg;
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        try {
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        } finally {
            in.close();
        }
        return new String(b.toByteArray(), StandardCharsets.UTF_8);
    }

    /** Mensaje de un evento de error a mitad de flujo ({"error":...} sin "choices"), o null si el evento no lo es. */
    static String streamError(String json) {
        try {
            JSONObject j = new JSONObject(json);
            if (j.has("choices") || j.isNull("error")) return null;
            JSONObject e = j.optJSONObject("error");
            String m = e != null ? e.optString("message", e.optString("type", "")) : j.optString("error", "");
            if (m.isEmpty()) m = "error";
            return m.length() > 80 ? m.substring(0, 80) : m;
        } catch (JSONException e) {
            return null;
        }
    }

    /** choices[0].finish_reason de un evento SSE ("stop", "length"...), o null si no lo trae. */
    static String finishReason(String json) {
        try {
            JSONArray choices = new JSONObject(json).optJSONArray("choices");
            JSONObject c = choices == null ? null : choices.optJSONObject(0);
            return c == null || c.isNull("finish_reason") ? null : c.optString("finish_reason", null);
        } catch (JSONException e) {
            return null;
        }
    }

    /** Texto de choices[0].delta.content de un evento SSE, o null si no lo hay. */
    static String parseDelta(String json) {
        try {
            JSONObject j = new JSONObject(json);
            JSONArray choices = j.optJSONArray("choices");
            if (choices == null || choices.length() == 0) {
                // Ollama nativo: {"message":{"content":"..."},"done":false}
                JSONObject m = j.optJSONObject("message");
                return m != null ? m.optString("content", "") : null;
            }
            JSONObject c = choices.optJSONObject(0);
            if (c == null) return null;
            JSONObject delta = c.optJSONObject("delta");
            if (delta != null) {
                if (delta.isNull("content")) return "";
                return delta.optString("content", "");
            }
            String text = c.optString("text", null);
            return text;
        } catch (JSONException e) {
            return null;
        }
    }

    /** Texto de choices[0].message.content de una respuesta completa, o null. */
    static String parseMessage(String json) {
        try {
            JSONObject j = new JSONObject(json);
            JSONArray choices = j.optJSONArray("choices");
            if (choices != null && choices.length() > 0) {
                JSONObject c = choices.optJSONObject(0);
                JSONObject m = c == null ? null : c.optJSONObject("message");
                if (m != null) return m.optString("content", "");
            }
            JSONObject m = j.optJSONObject("message");
            return m != null ? m.optString("content", "") : null;
        } catch (JSONException e) {
            return null;
        }
    }
}
