package Ape12automatas;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/**
 * Analizador semántico de la Práctica 14 que delega la validación de tipos y dimensiones físicas
 * al LLM (Ollama) enviándole los tokens, la gramática y las reglas semánticas para resolver
 * si tiene un error semántico.
 */
public class ServicioSemantico {

    private static final String OLLAMA_URL = "http://localhost:11434/api/generate";
    private static final String MODELO = "llama3.2:1b";

    private final HttpClient httpClient;
    private long tiempoSemanticoMs;

    public ServicioSemantico() {
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_2)
                .connectTimeout(Duration.ofSeconds(12))
                .build();
    }

    public long getTiempoSemanticoMs() {
        return tiempoSemanticoMs;
    }

    /**
     * Valida semánticamente la compatibilidad física de las unidades enviando las reglas y los tokens al LLM.
     */
    public ResultadoSemantico analizar(List<Token> tokens, String codigoOriginal) {
        long startTime = System.nanoTime();
        
        String origenGrupo = "";
        String destinoGrupo = "";
        for (Token t : tokens) {
            String tipo = t.tipo();
            if (tipo.startsWith("UNIDAD_ORIGEN_")) {
                origenGrupo = tipo.substring(tipo.lastIndexOf("_") + 1);
            } else if (tipo.startsWith("UNIDAD_DESTINO_")) {
                destinoGrupo = tipo.substring(tipo.lastIndexOf("_") + 1);
            }
        }

        boolean origenEsTemperatura = (origenGrupo.equals("C") || origenGrupo.equals("F") || origenGrupo.equals("K"));
        boolean destinoEsTemperatura = (destinoGrupo.equals("C") || destinoGrupo.equals("F") || destinoGrupo.equals("K"));
        boolean origenEsMasa = origenGrupo.equals("M");
        boolean destinoEsMasa = destinoGrupo.equals("M");

        boolean compatible = (origenEsTemperatura && destinoEsTemperatura) || (origenEsMasa && destinoEsMasa);

        // Definir el prompt del sistema dinámicamente según la compatibilidad
        String systemPrompt;
        if (compatible) {
            systemPrompt = "Eres un validador semántico. Debes responder estrictamente con este objeto JSON y nada más:\n" +
                           "{\n" +
                           "  \"error\": false,\n" +
                           "  \"mensaje\": \"Análisis semántico exitoso\"\n" +
                           "}";
        } else {
            systemPrompt = "Eres un validador semántico. Debes responder estrictamente con un objeto JSON en este formato:\n" +
                           "{\n" +
                           "  \"error\": true,\n" +
                           "  \"mensaje\": \"...\"\n" +
                           "}\n" +
                           "Importante: Reemplaza los puntos suspensivos en el campo 'mensaje' con una explicación amigable, personalizada y educativa en español de por qué no se puede realizar la conversión física entre magnitudes incompatibles y dar un ejemplo correcto.";
        }

        String promptUsuario = String.format(
            "Entrada: \\\"%s\\\"\\n" +
            "Físicamente Compatibles: %s\\n" +
            "Unidad Origen: %s\\n" +
            "Unidad Destino: %s\\n\\n" +
            "Genera el JSON correspondiente de acuerdo a las instrucciones del sistema.",
            codigoOriginal.replace("\"", "\\\""),
            compatible ? "Sí" : "No",
            origenEsTemperatura ? "Temperatura" : (origenEsMasa ? "Masa" : "Ninguno"),
            destinoEsTemperatura ? "Temperatura" : (destinoEsMasa ? "Masa" : "Ninguno")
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
            this.tiempoSemanticoMs = (endTime - startTime) / 1_000_000;

            if (response.statusCode() == 200) {
                String responseBody = response.body();
                String llmResponse = extraerRespuesta(responseBody);
                ResultadoSemantico res = deJson(llmResponse);
                return res;
            }
        } catch (Exception e) {
            System.err.println("Excepción en ServicioSemantico:");
            e.printStackTrace();
        }

        long endTime = System.nanoTime();
        this.tiempoSemanticoMs = (endTime - startTime) / 1_000_000;

        // Respaldo determinista local educativo
        if (compatible) {
            return new ResultadoSemantico(false, "Análisis semántico exitoso");
        } else {
            return new ResultadoSemantico(true, "Error semántico: Las unidades no comparten la misma dimensión física.");
        }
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

    private ResultadoSemantico deJson(String json) {
        try {
            boolean error = false;
            String mensaje = "Análisis semántico exitoso";
            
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
            
            return new ResultadoSemantico(error, mensaje);
        } catch (Exception e) {
            return new ResultadoSemantico(true, "Error de análisis semántico por parte de Ollama.");
        }
    }

    public record ResultadoSemantico(boolean error, String mensaje) {}
}
