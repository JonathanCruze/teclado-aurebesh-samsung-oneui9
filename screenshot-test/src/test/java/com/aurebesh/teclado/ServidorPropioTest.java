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
    public void laPruebaDeConexionCuestaUnosPocosTokens() throws Exception {
        sinLista = true;
        estricto = true;
        AiRemote.ping(base, "", "modelo-a");
        assertEquals(2, bodies.size());
        assertEquals("completa: tope minusculo", 16, bodies.get(0).getInt("max_tokens"));
        assertEquals("minima: sin el margen de razonar", 16, bodies.get(1).getInt("max_completion_tokens"));
    }

    @Test
    public void elModoMinimoSeRecuerdaPorDireccionYModelo() throws Exception {
        estricto = true;
        assertEquals("Hola mundo", chat("k"));                       // modelo-a: completa (400) + minima
        assertEquals(2, bodies.size());
        estricto = false;                                            // otro modelo de la misma direccion admite el muestreo
        List<ChatMessage> m = new ArrayList<>();
        m.add(new ChatMessage("user", "hola"));
        new AiRemote().chat(base, "k", "modelo-b", m, new LlmEngine.Options(), new LlmEngine.TokenListener() {
            @Override public boolean onToken(String piece) { return true; }
        });
        assertEquals(3, bodies.size());
        assertTrue("al otro modelo se le manda la peticion completa", bodies.get(2).has("temperature"));
    }

    @Test
    public void sinEsquemaHttpsSoloCuandoHayClaveQueProtegerFueraDeLaRedLocal() {
        // con clave y fuera de la red local: https
        assertEquals("https://api.ejemplo.com/v1", AiRemote.normalize("api.ejemplo.com", "clave"));
        assertEquals("https://api.ejemplo.com/v1", AiRemote.normalize("api.ejemplo.com/v1/chat/completions", "clave"));
        assertEquals("https://api.ejemplo.com:8443/v1", AiRemote.normalize("api.ejemplo.com:8443", "clave"));
        assertEquals("https://8.8.8.8/v1", AiRemote.normalize("8.8.8.8", "clave"));
        assertEquals("https://[2001:db8::10]:8443/v1", AiRemote.normalize("[2001:db8::10]:8443", "clave"));
        // sin clave, http como siempre (Ollama y compania no hablan TLS)
        assertEquals("http://micasa.duckdns.org:11434/v1", AiRemote.normalize("micasa.duckdns.org:11434", ""));
        assertEquals("http://api.ejemplo.com/v1", AiRemote.normalize("api.ejemplo.com", null));
        assertEquals("http://api.ejemplo.com/v1", AiRemote.normalize("api.ejemplo.com"));
        // un esquema escrito a mano se respeta
        assertEquals("http://api.ejemplo.com/v1", AiRemote.normalize("http://api.ejemplo.com", "clave"));
        // la red local va por http tambien con clave
        for (String local : new String[]{"192.168.1.20:11434", "10.0.0.5", "172.16.3.4:8080", "127.0.0.1:1234", "localhost:1234",
                "LOCALHOST:1234", "mi-pc:11434", "servidor.local", "nas.local.", "100.101.102.103:11434", "169.254.1.2",
                "0.0.0.0:11434", "mi-pc.fritz.box:11434", "pc.tail1234.ts.net:11434", "servidor.localdomain:8080",
                "[::1]:11434", "[fe80::1]:11434", "[fd12:3456::1]:11434"}) {
            assertTrue(local, AiRemote.normalize(local, "clave").startsWith("http://"));
        }
        assertEquals("http://192.168.1.20:11434/v1", AiRemote.normalize("192.168.1.20:11434", "clave"));
        assertEquals("http://192.168.1.20:11434/v1", AiRemote.normalize("http://192.168.1.20:11434/v1/", "clave"));
        assertFalse(AiRemote.localHost("172.32.0.1"));
        assertFalse(AiRemote.localHost("100.128.0.1"));
        assertFalse(AiRemote.localHost("192.168.1.300"));
        assertFalse(AiRemote.localHost("ollama.midominio.com"));
    }

    @Test
    public void seAvisaCuandoLaClaveIriaEnClaro() {
        assertTrue(AiRemote.keyInClear("http://api.ejemplo.com", "clave"));
        assertFalse("sin clave no hay nada que avisar", AiRemote.keyInClear("http://api.ejemplo.com", ""));
        assertFalse(AiRemote.keyInClear("api.ejemplo.com", "clave"));              // sin esquema ya va por https
        assertFalse(AiRemote.keyInClear("https://api.ejemplo.com", "clave"));
        assertFalse("en la red local es lo normal", AiRemote.keyInClear("http://192.168.1.20:11434", "clave"));
    }

    @Test
    public void laDireccionYaGuardadaSinEsquemaConservaSuHttp() throws Exception {
        android.app.Application app = (android.app.Application) org.robolectric.RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().clear().putString(AiModels.REMOTE_URL, "micasa.duckdns.org:11434").putString(AiModels.REMOTE_KEY, "k").apply();
        Prefs.ui(app).edit().clear().putInt("migrated", 4).apply();              // usuario de la 2.9.1
        Prefs.migrate(app);
        assertEquals("http://micasa.duckdns.org:11434", AiModels.remoteUrl(app));
        assertEquals("y se le sigue hablando por http", "http://micasa.duckdns.org:11434/v1",
                AiRemote.normalize(AiModels.remoteUrl(app), AiModels.remoteKey(app)));
        // lo que se escriba despues sigue la regla nueva, y la migracion no se repite
        Prefs.get(app).edit().putString(AiModels.REMOTE_URL, "api.ejemplo.com").apply();
        Prefs.migrate(app);
        assertEquals("api.ejemplo.com", AiModels.remoteUrl(app));
        assertEquals("https://api.ejemplo.com/v1", AiRemote.normalize(AiModels.remoteUrl(app), AiModels.remoteKey(app)));
        // una con esquema o vacia no se toca
        Prefs.get(app).edit().putString(AiModels.REMOTE_URL, "https://x.ejemplo.com").apply();
        Prefs.keepHttp(app);
        assertEquals("https://x.ejemplo.com", AiModels.remoteUrl(app));
    }
}
