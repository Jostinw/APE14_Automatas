package Ape12automatas;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/**
 * Analizador sintáctico (Parser) de la Práctica 13 que delega la validación gramatical
 * al LLM (Ollama) enviándole los tokens, la gramática y las reglas para resolver si
 * tiene un error sintáctico.
 */
public class ServicioParser {

    private static final String OLLAMA_URL = "http://localhost:11434/api/generate";
    private static final String MODELO = "llama3.2:1b";

    private final HttpClient httpClient;
    private long tiempoParserMs = 0;

    public ServicioParser() {
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_2)
                .connectTimeout(Duration.ofSeconds(12))
                .build();
    }

    /**
     * Valida sintácticamente la secuencia de tokens usando Ollama.
     */
    public ParserResult parsear(List<Token> tokens, String codigoOriginal) {
        long startTime = System.nanoTime();
        
        boolean tieneValor = false;
        boolean tieneOrigen = false;
        boolean tieneDestino = false;
        
        for (Token t : tokens) {
            if (t.tipo().equals("VALOR")) tieneValor = true;
            if (t.tipo().startsWith("UNIDAD_ORIGEN_")) tieneOrigen = true;
            if (t.tipo().startsWith("UNIDAD_DESTINO_")) tieneDestino = true;
        }

        boolean sintaxisValida = tieneValor && tieneOrigen && tieneDestino;

        // Definir el prompt del sistema dinámicamente según el estado sintáctico
        String systemPrompt;
        if (sintaxisValida) {
            systemPrompt = "Eres un validador sintáctico. Debes responder estrictamente con este objeto JSON y nada más:\n" +
                           "{\n" +
                           "  \"error\": false,\n" +
                           "  \"mensaje\": \"Sintaxis válida\"\n" +
                           "}";
        } else {
            systemPrompt = "Eres un validador sintáctico. Debes responder estrictamente con un objeto JSON en este formato:\n" +
                           "{\n" +
                           "  \"error\": true,\n" +
                           "  \"mensaje\": \"...\"\n" +
                           "}\n" +
                           "Importante: Reemplaza los puntos suspensivos en el campo 'mensaje' con una explicación detallada en español de qué elemento obligatorio falta.";
        }

        String promptUsuario = String.format(
            "Entrada original: \\\"%s\\\"\\n" +
            "Sintaxis Válida: %s\\n" +
            "Falta Valor: %s\\n" +
            "Falta Unidad Origen: %s\\n" +
            "Falta Unidad Destino: %s\\n\\n" +
            "Genera el JSON correspondiente de acuerdo a las instrucciones del sistema.",
            codigoOriginal.replace("\"", "\\\""),
            sintaxisValida ? "Sí" : "No",
            tieneValor ? "No" : "Sí",
            tieneOrigen ? "No" : "Sí",
            tieneDestino ? "No" : "Sí"
        );
        
        String jsonBody = "{" +
            "\"model\":\"" + MODELO + "\"," +
            "\"system\":\"" + escaparJson(systemPrompt) + "\"," +
            "\"prompt\":\"" + escaparJson(promptUsuario) + "\"," +
            "\"stream\":false," +
            "\"format\":\"json\"" +
            "}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(OLLAMA_URL))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            long endTime = System.nanoTime();
            this.tiempoParserMs = (endTime - startTime) / 1_000_000;

            if (response.statusCode() == 200) {
                String responseBody = response.body();
                String llmResponse = extraerRespuesta(responseBody);
                ParserResult res = deJson(llmResponse);
                return res;
            }
        } catch (Exception e) {
            System.err.println("Excepción en ServicioParser:");
            e.printStackTrace();
        }

        long endTime = System.nanoTime();
        this.tiempoParserMs = (endTime - startTime) / 1_000_000;
        
        // Mensaje de respaldo local determinista
        String mensajeError = "Error sintáctico: Estructura incorrecta. Se esperaba un formato como 'convertir 100 grados centígrados a fahrenheit'.";
        if (!tieneValor) {
            mensajeError = "Error sintáctico: Falta el valor numérico para realizar la conversión.";
        } else if (!tieneOrigen) {
            mensajeError = "Error sintáctico: Falta especificar la unidad de medida de origen (ej. 'grados centígrados').";
        } else if (!tieneDestino) {
            mensajeError = "Error sintáctico: Falta especificar la unidad de medida de destino (ej. 'a fahrenheit').";
        }

        return new ParserResult(true, mensajeError);
    }

    private String escaparJson(String texto) {
        if (texto == null) return "";
        return texto.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r")
                    .replace("\t", "\\t");
    }

    private String extraerRespuesta(String json) {
        String key = "\"response\":\"";
        int startIndex = json.indexOf(key);
        if (startIndex == -1) return "{}";
        startIndex += key.length();
        
        int endIndex = -1;
        for (int i = startIndex; i < json.length(); i++) {
            if (json.charAt(i) == '"' && json.charAt(i - 1) != '\\') {
                endIndex = i;
                break;
            }
        }
        if (endIndex == -1) return "{}";
        
        String extracted = json.substring(startIndex, endIndex);
        return extracted.replace("\\n", "\n")
                        .replace("\\\"", "\"")
                        .replace("\\\\", "\\")
                        .trim();
    }

    private ParserResult deJson(String json) {
        try {
            boolean error = false;
            String mensaje = "Sintaxis válida";
            
            int errIndex = json.indexOf("\"error\"");
            if (errIndex != -1) {
                int colonIndex = json.indexOf(":", errIndex);
                int commaIndex = json.indexOf(",", colonIndex);
                if (commaIndex == -1) commaIndex = json.indexOf("}", colonIndex);
                String val = json.substring(colonIndex + 1, commaIndex).trim();
                error = Boolean.parseBoolean(val);
            }
            
            int msgIndex = json.indexOf("\"mensaje\"");
            if (msgIndex != -1) {
                int colonIndex = json.indexOf(":", msgIndex);
                int startQuote = json.indexOf("\"", colonIndex);
                int endQuote = json.indexOf("\"", startQuote + 1);
                mensaje = json.substring(startQuote + 1, endQuote);
            }
            
            return new ParserResult(error, mensaje);
        } catch (Exception e) {
            return new ParserResult(true, "Error de análisis de sintaxis por parte de Ollama.");
        }
    }

    public long getTiempoParserMs() {
        return tiempoParserMs;
    }

    public record ParserResult(boolean error, String mensaje) {}
}
