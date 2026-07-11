package Ape12automatas;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Estrategia de análisis léxico basada en LLM (Ollama) para clasificar texto natural
 * en unidades de medida normalizadas, con un algoritmo de respaldo local.
 */
public class EstrategiaLLM {

    private static final String OLLAMA_URL = "http://localhost:11434/api/generate";
    private static final String MODELO = "llama3.2:1b";
    
    private final HttpClient httpClient;

    public EstrategiaLLM() {
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_2)
                .connectTimeout(Duration.ofSeconds(8))
                .build();
    }

    /**
     * Clasifica el bloque de texto consultando a Ollama, o usando el respaldo local en caso de error.
     */
    public Token clasificarBloque(String textoNatural, int indiceHilo) {
        String nombreHilo = "hilo-llm-" + (indiceHilo + 1);
        
        // Escapar comillas para el cuerpo JSON
        String textoEscapado = textoNatural.replace("\"", "\\\"");
        String jsonBody = String.format(
                "{\"model\": \"%s\", \"system\": \"%s\", \"prompt\": \"Texto a clasificar: %s\", \"stream\": false}",
                MODELO, Gramatica.SYSTEM_PROMPT_LEXER.replace("\"", "\\\"").replace("\n", "\\n"), textoEscapado
        );

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(OLLAMA_URL))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                String responseBody = response.body();
                String tokenExtraido = extraerRespuesta(responseBody);
                
                // Validar que el token sea uno de los esperados
                if (esTokenValido(tokenExtraido)) {
                    tokenExtraido = ajustarOrigenDestino(tokenExtraido, textoNatural);
                    return new Token(tokenExtraido, textoNatural, nombreHilo);
                }
            }
        } catch (Exception e) {
            // Ignorar y usar el respaldo determinista
        }

        // Respaldo determinista local
        String tokenRespaldo = clasificarRespaldo(textoNatural);
        return new Token(tokenRespaldo, textoNatural, nombreHilo);
    }

    /**
     * Corrige errores de clasificación de origen/destino del LLM.
     */
    private String ajustarOrigenDestino(String token, String texto) {
        String t = texto.toLowerCase().trim();
        boolean esDestino = t.startsWith("a ") || t.contains(" a ");
        if (esDestino) {
            return token.replace("ORIGEN", "DESTINO");
        } else {
            return token.replace("DESTINO", "ORIGEN");
        }
    }

    /**
     * Verifica si el token devuelto por el LLM coincide con las unidades del lenguaje.
     */
    private boolean esTokenValido(String token) {
        return token.equals("UNIDAD_ORIGEN_C") || token.equals("UNIDAD_DESTINO_C") ||
               token.equals("UNIDAD_ORIGEN_F") || token.equals("UNIDAD_DESTINO_F") ||
               token.equals("UNIDAD_ORIGEN_K") || token.equals("UNIDAD_DESTINO_K") ||
               token.equals("UNIDAD_ORIGEN_M") || token.equals("UNIDAD_DESTINO_M");
    }

    /**
     * Extrae el valor de la propiedad "response" de la respuesta JSON de Ollama.
     */
    private String extraerRespuesta(String json) {
        String key = "\"response\":\"";
        int startIndex = json.indexOf(key);
        if (startIndex == -1) return "DESCONOCIDO";
        startIndex += key.length();
        int endIndex = json.indexOf("\"", startIndex);
        if (endIndex == -1) return "DESCONOCIDO";
        
        String extracted = json.substring(startIndex, endIndex);
        return extracted.replace("\\n", "").trim();
    }

    /**
     * Clasificador de respaldo determinista local.
     */
    private String clasificarRespaldo(String texto) {
        String t = texto.toLowerCase().trim();
        boolean esDestino = t.startsWith("a ") || t.contains(" a ");
        
        if (t.contains("centigrad") || t.contains("celsius") || t.contains("centígrad")) {
            return esDestino ? "UNIDAD_DESTINO_C" : "UNIDAD_ORIGEN_C";
        } else if (t.contains("fahrenheit")) {
            return esDestino ? "UNIDAD_DESTINO_F" : "UNIDAD_ORIGEN_F";
        } else if (t.contains("kelvin")) {
            return esDestino ? "UNIDAD_DESTINO_K" : "UNIDAD_ORIGEN_K";
        } else if (t.contains("kilogram") || t.contains("kilo") || t.contains("libra") || t.contains("gram") || t.contains("tonelad") || t.contains("onza")) {
            return esDestino ? "UNIDAD_DESTINO_M" : "UNIDAD_ORIGEN_M";
        }
        return "DESCONOCIDO";
    }
}
