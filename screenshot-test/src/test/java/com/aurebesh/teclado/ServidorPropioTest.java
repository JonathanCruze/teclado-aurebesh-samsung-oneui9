package com.aurebesh.teclado;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
 * El cliente de "Servidor propio" contra un servidor de mentira en esta maquina: el dialecto de siempre (Ollama, LM
 * Studio), los servicios que rechazan los parametros de muestreo y piden la peticion minima, los que no publican su
 * lista de modelos, y el esquema por defecto de la direccion (https fuera de la red local).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
public class ServidorPropioTest {

    private HttpServer server;
    private String base;
    private final List<JSONObject> bodies = new ArrayList<>();
    private final List<String> auth = new ArrayList<>();
    private boolean estricto;          // rechaza temperature, top_p y stop con un 400
    private boolean sinLista;          // GET /models -> 404
    private String claveBuena;         // si no es null, cualquier otra clave -> 401

    @Before
    public void setUp() throws Exception {
        AiRemote.forgetStrict();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override public void handle(HttpExchange x) throws IOException {
                try {
                    String a = x.getRequestHeaders().getFirst("Authorization");
                    auth.add(a);
                    JSONObject b = new JSONObject(read(x.getRequestBody()));
                    bodies.add(b);
                    if (claveBuena != null && !("Bearer " + claveBuena).equals(a)) {
                        reply(x, 401, "application/json", "{\"error\":{\"message\":\"clave no valida\"}}");
                    } else if (estricto && (b.has("temperature") || b.has("top_p") || b.has("stop"))) {
                        reply(x, 400, "application/json", "{\"error\":{\"message\":\"temperature and top_p cannot both be set\"}}");
                    } else {
                        reply(x, 200, "text/event-stream",
                                "data: {\"choices\":[{\"delta\":{\"role\":\"assistant\",\"content\":\"\"}}]}\n\n"
                                        + "data: {\"choices\":[{\"delta\":{\"content\":\"Hola\"}}]}\n\n"
                                        + "data: {\"choices\":[{\"delta\":{\"content\":\" mundo\"}}]}\n\n"
                                        + "data: [DONE]\n\n");
                    }
                } catch (Exception e) {
                    reply(x, 500, "text/plain", String.valueOf(e));
                }
            }
        });
        server.createContext("/v1/models", new HttpHandler() {
            @Override public void handle(HttpExchange x) throws IOException {
                if (sinLista) reply(x, 404, "application/json", "{\"error\":{\"message\":\"not found\"}}");
                else reply(x, 200, "application/json", "{\"data\":[{\"id\":\"modelo-a\"},{\"id\":\"modelo-b\"}]}");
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

    private String chat(String key) throws IOException {
        List<ChatMessage> m = new ArrayList<>();
        m.add(new ChatMessage("system", "Corrige el texto."));
        m.add(new ChatMessage("user", "ola mundo"));
        LlmEngine.Options o = new LlmEngine.Options();
        o.maxTokens = 120;
        final StringBuilder seen = new StringBuilder();
        String r = new AiRemote().chat(base, key, "modelo-a", m, o, new LlmEngine.TokenListener() {
            @Override public boolean onToken(String piece) { seen.append(piece); return true; }
        });
        assertEquals("lo entregado a trozos es lo devuelto", r, seen.toString());
        return r;
    }

    @Test
    public void elServidorDeSiempreRecibeLaPeticionCompleta() throws Exception {
        assertEquals("Hola mundo", chat(""));
        assertEquals(1, bodies.size());
        JSONObject b = bodies.get(0);
        assertTrue(b.has("temperature") && b.has("top_p") && b.has("stop"));
        assertEquals(120, b.getInt("max_tokens"));
        assertTrue(b.getBoolean("stream"));
        assertEquals("sin clave no hay cabecera", null, auth.get(0));
    }

    @Test
    public void siRechazaElMuestreoSeRepiteConLaPeticionMinimaYSeRecuerda() throws Exception {
        estricto = true;
        assertEquals("Hola mundo", chat("mi-clave"));
        assertEquals("la completa, rechazada, y la minima", 2, bodies.size());
        JSONObject m = bodies.get(1);
        assertFalse(m.has("temperature") || m.has("top_p") || m.has("stop") || m.has("max_tokens"));
        assertEquals("tope de salida con margen para el razonamiento", 120 + AiRemote.STRICT_ROOM, m.getInt("max_completion_tokens"));
        assertEquals("modelo-a", m.getString("model"));
        assertEquals(2, m.getJSONArray("messages").length());
        assertEquals("system", m.getJSONArray("messages").getJSONObject(0).getString("role"));
        assertEquals("Bearer mi-clave", auth.get(1));
        // la siguiente va directa en su forma minima: un solo viaje
        assertEquals("Hola mundo", chat("mi-clave"));
        assertEquals(3, bodies.size());
        assertFalse(bodies.get(2).has("temperature"));
    }

    @Test
    public void unaClaveMalaNoSeReintentaYSeDiceElError() throws Exception {
        estricto = true;
        claveBuena = "mi-clave";
        try {
            chat("otra");
            fail("debia fallar");
        } catch (AiRemote.HttpStatus e) {
            assertEquals(401, e.code);
            assertTrue(e.getMessage(), e.getMessage().contains("401") && e.getMessage().contains("clave no valida"));
        }
        assertEquals("un 401 no se repite", 1, bodies.size());
    }

    @Test
    public void laListaDeModelosYLaPruebaDeRespaldo() throws Exception {
        assertEquals(java.util.Arrays.asList("modelo-a", "modelo-b"), AiRemote.models(base, ""));
        sinLista = true;
        try {
            AiRemote.models(base, "");
            fail("sin lista");
        } catch (AiRemote.HttpStatus e) {
            assertEquals(404, e.code);
        }
        estricto = true;
        AiRemote.ping(base, "", "modelo-a");               // no lanza: el modelo responde
        assertEquals("la prueba deja aprendido que el servidor pide la peticion minima", 2, bodies.size());
        assertEquals("Hola mundo", chat(""));
        assertEquals(3, bodies.size());
    }

    @Test
    public void fueraDeLaRedLocalLaDireccionEsHttps() {
        assertEquals("https://api.ejemplo.com/v1", AiRemote.normalize("api.ejemplo.com"));
        assertEquals("https://api.ejemplo.com/v1", AiRemote.normalize("api.ejemplo.com/v1/chat/completions"));
        assertEquals("https://api.ejemplo.com:8443/v1", AiRemote.normalize("api.ejemplo.com:8443"));
        assertEquals("https://8.8.8.8/v1", AiRemote.normalize("8.8.8.8"));
        assertEquals("un esquema escrito a mano se respeta", "http://api.ejemplo.com/v1", AiRemote.normalize("http://api.ejemplo.com"));
        for (String local : new String[]{"192.168.1.20:11434", "10.0.0.5", "172.16.3.4:8080", "127.0.0.1:1234", "localhost:1234",
                "mi-pc:11434", "servidor.local", "100.101.102.103:11434", "169.254.1.2"}) {
            assertTrue(local, AiRemote.normalize(local).startsWith("http://"));
        }
        assertEquals("http://192.168.1.20:11434/v1", AiRemote.normalize("192.168.1.20:11434"));
        assertEquals("http://192.168.1.20:11434/v1", AiRemote.normalize("http://192.168.1.20:11434/v1/"));
        assertFalse(AiRemote.localHost("172.32.0.1"));
        assertFalse(AiRemote.localHost("100.128.0.1"));
        assertTrue(AiRemote.localHost("[fe80::1]:11434"));
    }
}
