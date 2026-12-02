package com.aurebesh.teclado;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.aurebesh.teclado.llm.ChatMessage;
import com.aurebesh.teclado.llm.LlmEngine;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Formas de respuesta de un servicio en la nube, contra un servidor de mentira: el flujo de trozos, un error a mitad de
 * flujo, el tope de salida agotado antes de escribir, los errores HTTP y la lista de modelos.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
public class ServidorPropioFlujoTest {

    private HttpServer server;
    private String base;
    private final List<JSONObject> bodies = new ArrayList<>();
    private int code = 200;
    private String type = "text/event-stream";
    private String payload = "";
    private String modelsPayload = "{}";

    private static final String HEAD = "{\"id\":\"chatcmpl-1\",\"object\":\"chat.completion.chunk\",\"created\":1,\"model\":\"m\",";

    @Before
    public void setUp() throws Exception {
        AiRemote.forgetStrict();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override public void handle(HttpExchange x) throws IOException {
                try {
                    bodies.add(new JSONObject(read(x.getRequestBody())));
                    reply(x, code, type, payload);
                } catch (Exception e) {
                    reply(x, 500, "text/plain", String.valueOf(e));
                }
            }
        });
        server.createContext("/v1/models", new HttpHandler() {
            @Override public void handle(HttpExchange x) throws IOException {
                reply(x, 200, "application/json", modelsPayload);
            }
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
    }

    @After
    public void tearDown() {
        server.stop(0);
        AiRemote.forgetStrict();
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        return new String(b.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void reply(HttpExchange x, int code, String type, String body) throws IOException {
        byte[] out = body.getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().set("Content-Type", type);
        x.sendResponseHeaders(code, out.length);
        x.getResponseBody().write(out);
        x.close();
    }

    private String chat() throws IOException {
        List<ChatMessage> m = new ArrayList<>();
        m.add(new ChatMessage("system", "Corrige el texto."));
        m.add(new ChatMessage("user", "ola mundo"));
        LlmEngine.Options o = new LlmEngine.Options();
        o.maxTokens = 120;
        return new AiRemote().chat(base, "clave", "modelo-a", m, o, new LlmEngine.TokenListener() {
            @Override public boolean onToken(String piece) { return true; }
        });
    }

    private static String chunk(String delta, String finish) {
        return "data: " + HEAD + "\"choices\":[{\"index\":0,\"delta\":" + delta + ",\"finish_reason\":" + finish + "}]}\r\n\r\n";
    }

    /** (c) forma documentada del dialecto: rol, trozos, delta vacio con finish_reason, uso sin choices, [DONE]. */
    @Test
    public void flujoRealista() throws Exception {
        payload = ": comentario\r\n\r\n"
                + "event: ping\r\ndata: {\"type\":\"ping\"}\r\n\r\n"
                + chunk("{\"role\":\"assistant\",\"content\":\"\"}", "null")
                + chunk("{\"content\":null}", "null")
                + chunk("{\"content\":\"Hola, \"}", "null")
                + chunk("{\"content\":\"mañana\\nnos vemos.\"}", "null")
                + chunk("{}", "\"stop\"")
                + "data: " + HEAD + "\"choices\":[],\"usage\":{\"prompt_tokens\":30,\"completion_tokens\":9,\"total_tokens\":39}}\r\n\r\n"
                + "data: [DONE]\r\n\r\n";
        assertEquals("Hola, mañana\nnos vemos.", chat());
    }

    /** (c) error a mitad de flujo, forma nativa (event: error): hoy se traga y el texto a medias sale como bueno. */
    @Test
    public void errorAMitadDeFlujoFormaNativa() throws Exception {
        payload = chunk("{\"role\":\"assistant\",\"content\":\"\"}", "null")
                + chunk("{\"content\":\"Hola, esto es la mitad\"}", "null")
                + "event: error\ndata: {\"type\":\"error\",\"error\":{\"type\":\"overloaded_error\",\"message\":\"Overloaded\"}}\n\n";
        String r;
        try {
            r = chat();
        } catch (IOException e) {
            System.out.println("FLUJO nativa: LANZA " + e.getMessage());
            assertEquals("Overloaded", e.getMessage());
            return;
        }
        fail("FLUJO nativa: DEVUELVE SIN ERROR [" + r + "]");
    }

    /** (c) error a mitad de flujo, forma del dialecto (data: {"error":{...}}). */
    @Test
    public void errorAMitadDeFlujoFormaDialecto() throws Exception {
        payload = chunk("{\"role\":\"assistant\",\"content\":\"\"}", "null")
                + "data: {\"error\":{\"message\":\"Overloaded\",\"type\":\"overloaded_error\",\"param\":null,\"code\":null}}\n\n";
        String r;
        try {
            r = chat();
        } catch (IOException e) {
            System.out.println("FLUJO dialecto: LANZA " + e.getMessage());
            return;
        }
        fail("FLUJO dialecto: DEVUELVE SIN ERROR [" + r + "]");
    }

    /** (d) el tope se agota razonando: ni un trozo de texto, finish_reason length. */
    @Test
    public void topeAgotadoRazonando() throws Exception {
        payload = chunk("{\"role\":\"assistant\",\"content\":\"\"}", "null")
                + chunk("{}", "\"length\"")
                + "data: " + HEAD + "\"choices\":[],\"usage\":{\"prompt_tokens\":30,\"completion_tokens\":2168,\"total_tokens\":2198}}\n\n"
                + "data: [DONE]\n\n";
        try { chat(); fail("debia decir que el tope se agoto"); } catch (IOException e) {
            System.out.println("FLUJO tope: LANZA " + e.getMessage());
            assertTrue(!(e instanceof AiRemote.HttpStatus));
        }
        AiRemote.ping(base, "clave", "modelo-a");      // a la prueba de conexion le basta el 2xx: direccion, clave y modelo valen
    }

    /** (e)(h) 429 y 529: no se repiten y el mensaje sale del cuerpo, en las dos formas de error. */
    @Test
    public void erroresHttp() throws Exception {
        type = "application/json";
        code = 529;
        payload = "{\"error\":{\"message\":\"Overloaded\",\"type\":\"overloaded_error\",\"param\":null,\"code\":null}}";
        try { chat(); fail(); } catch (AiRemote.HttpStatus e) {
            assertEquals(529, e.code);
            assertEquals("HTTP 529 · Overloaded", e.getMessage());
        }
        assertEquals(1, bodies.size());
        code = 429;
        payload = "{\"type\":\"error\",\"error\":{\"type\":\"rate_limit_error\",\"message\":\"This request would exceed your organization's rate limit of 4,000 requests per minute. For details, refer to the docs.\"},\"request_id\":\"req_1\"}";
        try { chat(); fail(); } catch (AiRemote.HttpStatus e) {
            assertEquals(429, e.code);
            System.out.println("FLUJO 429: " + e.getMessage());
            assertTrue(e.getMessage().startsWith("HTTP 429 · This request would exceed"));
        }
        assertEquals(2, bodies.size());
        // la completa da 400 y la minima tambien (clave sin area de trabajo): sale el error de la segunda y no se recuerda
        code = 400;
        payload = "{\"error\":{\"message\":\"This API key is not scoped to a workspace\",\"type\":\"invalid_request_error\"}}";
        try { chat(); fail(); } catch (AiRemote.HttpStatus e) {
            System.out.println("FLUJO 400x2: " + e.getMessage());
        }
        assertEquals(4, bodies.size());
        assertTrue(bodies.get(2).has("temperature"));
        assertTrue(bodies.get(3).has("max_completion_tokens"));
        try { chat(); fail(); } catch (AiRemote.HttpStatus e) { /* igual */ }
        assertEquals("no se recordo: vuelve a mandar la completa y luego la minima", 6, bodies.size());
    }

    /** (f) lista de modelos en la forma nativa: el primero es el mas reciente. */
    @Test
    public void listaDeModelosFormaNativa() throws Exception {
        modelsPayload = "{\"data\":[{\"type\":\"model\",\"id\":\"modelo-nuevo-caro\",\"display_name\":\"Nuevo\",\"created_at\":\"2026-10-01T00:00:00Z\"},"
                + "{\"type\":\"model\",\"id\":\"modelo-barato\",\"display_name\":\"Barato\",\"created_at\":\"2026-06-01T00:00:00Z\"}],"
                + "\"has_more\":true,\"first_id\":\"modelo-nuevo-caro\",\"last_id\":\"modelo-barato\"}";
        assertEquals(java.util.Arrays.asList("modelo-nuevo-caro", "modelo-barato"), AiRemote.models(base, "clave"));
    }
}
