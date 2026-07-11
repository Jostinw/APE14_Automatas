package Ape12automatas;

import java.util.List;

/**
 * Punto de entrada principal para el compilador híbrido de conversión de unidades.
 * Coordina las fases del Lexer, Parser y Análisis Semántico, deteniendo el flujo
 * inmediatamente ante cualquier error y reportando la respuesta en formato JSON.
 */
public class Main {

    public static void main(String[] args) {
        String entrada = "convertir 100 grados centígrados a fahrenheit";
        boolean jsonMode = false;

        // Procesar argumentos
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--json")) {
                jsonMode = true;
                if (i + 1 < args.length && !args[i + 1].startsWith("-")) {
                    entrada = args[i + 1];
                    i++;
                }
            } else if (!args[i].startsWith("-")) {
                entrada = args[i];
            }
        }

        // 1. Inicializar servicios del compilador
        ServicioEscaneo servicioEscaneo = new ServicioEscaneo();
        ServicioParser servicioParser = new ServicioParser();
        ServicioSemantico servicioSemantico = new ServicioSemantico();

        // 2. Ejecutar análisis léxico (DFA + LLM)
        List<Token> tokens = servicioEscaneo.escanear(entrada);

        // Validar si ocurrió un error léxico
        boolean errorFinal = false;
        String mensajeFinal = "";
        for (Token t : tokens) {
            if (t.tipo().equals("ERROR_LEXICO") || t.tipo().equals("ERROR_LLM") || t.tipo().equals("DESCONOCIDO")) {
                errorFinal = true;
                mensajeFinal = "Error léxico: Token no reconocido '" + t.lexema() + "'.";
                break;
            }
        }

        ServicioParser.ParserResult parserResult = new ServicioParser.ParserResult(false, "Sintaxis válida");
        ServicioSemantico.ResultadoSemantico semanticoResult = new ServicioSemantico.ResultadoSemantico(false, "Análisis semántico exitoso.");

        // 3. Ejecutar análisis sintáctico (si no hay error léxico)
        if (!errorFinal) {
            parserResult = servicioParser.parsear(tokens, entrada);
            errorFinal = parserResult.error();
            mensajeFinal = parserResult.mensaje();
        }

        // 4. Ejecutar análisis semántico (si no hay error sintáctico)
        if (!errorFinal) {
            semanticoResult = servicioSemantico.analizar(tokens, entrada);
            errorFinal = semanticoResult.error();
            mensajeFinal = semanticoResult.mensaje();
        }

        // 5. Medir tiempos de fase
        long dfaMs = servicioEscaneo.getTiempoDfaMs();
        long llmLexicaMs = servicioEscaneo.getTiempoLlmMs();
        long parserMs = servicioParser.getTiempoParserMs();
        long semanticMs = servicioSemantico.getTiempoSemanticoMs();
        long totalMs = dfaMs + llmLexicaMs + parserMs + semanticMs;

        String astJson = astComoJson(tokens, errorFinal);

        if (jsonMode) {
            imprimirJson(entrada, tokens, errorFinal, mensajeFinal, astJson, dfaMs, llmLexicaMs, parserMs, semanticMs, totalMs);
        } else {
            imprimirConsola(entrada, tokens, errorFinal, mensajeFinal, astJson, dfaMs, llmLexicaMs, parserMs, semanticMs, totalMs);
        }
    }

    private static String astComoJson(List<Token> tokens, boolean hayError) {
        if (hayError) {
            return "{}";
        }
        String valor = "";
        String origen = "";
        String destino = "";
        for (Token t : tokens) {
            if (t.tipo().equals("VALOR")) {
                valor = t.lexema();
            } else if (t.tipo().startsWith("UNIDAD_ORIGEN_")) {
                origen = obtenerNombreUnidad(t.tipo());
            } else if (t.tipo().startsWith("UNIDAD_DESTINO_")) {
                destino = obtenerNombreUnidad(t.tipo());
            }
        }
        return String.format("{\n    \"tipo\": \"Conversión\",\n    \"valor\": \"%s\",\n    \"unidad_origen\": \"%s\",\n    \"unidad_destino\": \"%s\"\n  }", valor, origen, destino);
    }

    private static String obtenerNombreUnidad(String tipo) {
        if (tipo.endsWith("_C")) return "Celsius";
        if (tipo.endsWith("_F")) return "Fahrenheit";
        if (tipo.endsWith("_K")) return "Kelvin";
        if (tipo.endsWith("_M")) return "Masa";
        return "Desconocida";
    }

    private static void imprimirJson(String entrada, List<Token> tokens, 
                                     boolean error, String mensaje, String astJson,
                                     long dfaMs, long llmLexicaMs, long parserMs, long semanticMs, long totalMs) {
        StringBuilder json = new StringBuilder();
        json.append("{\n");
        json.append("  \"entrada\": \"").append(entrada.replace("\"", "\\\"").replace("\n", "\\n")).append("\",\n");
        json.append("  \"error\": ").append(error).append(",\n");
        json.append("  \"mensaje\": \"").append(mensaje.replace("\"", "\\\"")).append("\",\n");
        json.append("  \"tokens\": [\n");
        for (int i = 0; i < tokens.size(); i++) {
            Token t = tokens.get(i);
            json.append("    {\n");
            json.append("      \"tipo\": \"").append(t.tipo().replace("\"", "\\\"")).append("\",\n");
            String lexemaLimpio = t.lexema().replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
            json.append("      \"lexema\": \"").append(lexemaLimpio).append("\",\n");
            json.append("      \"hilo_emisor\": \"").append(t.hiloEmisor().replace("\"", "\\\"")).append("\"\n");
            json.append("    }");
            if (i < tokens.size() - 1) {
                json.append(",");
            }
            json.append("\n");
        }
        json.append("  ],\n");
        json.append("  \"ast\": ").append(astJson).append(",\n");
        json.append("  \"tiempos\": {\n");
        json.append("    \"dfa_ms\": ").append(dfaMs).append(",\n");
        json.append("    \"llm_ms\": ").append(llmLexicaMs).append(",\n");
        json.append("    \"parser_ms\": ").append(parserMs).append(",\n");
        json.append("    \"semantic_ms\": ").append(semanticMs).append(",\n");
        json.append("    \"total_ms\": ").append(totalMs).append("\n");
        json.append("  }\n");
        json.append("}");

        System.out.println(json.toString());
    }

    private static void imprimirConsola(String entrada, List<Token> tokens, 
                                        boolean error, String mensaje, String astJson,
                                        long dfaMs, long llmLexicaMs, long parserMs, long semanticMs, long totalMs) {
        System.out.println("==========================================================");
        System.out.println("ANÁLISIS DE ENTRADA: \"" + entrada + "\"");
        System.out.println("==========================================================");
        System.out.println("TOKENS ENCONTRADOS:");
        for (Token t : tokens) {
            System.out.printf("  %-20s | %-20s | [%s]\n", t.tipo(), t.lexema(), t.hiloEmisor());
        }
        System.out.println("==========================================================");
        System.out.println("RESULTADO DE COMPILACIÓN:");
        System.out.println("  Error:   " + error);
        System.out.println("  Mensaje: " + mensaje);
        System.out.println("==========================================================");
        System.out.println("ÁRBOL DE SINTAXIS ABSTRACTA (AST):");
        System.out.println(astJson);
        System.out.println("==========================================================");
        System.out.println("DESGLOSE DE TIEMPOS:");
        System.out.printf("  Fase DFA:           %4d ms\n", dfaMs);
        System.out.printf("  Fase LLM Léxico:    %4d ms\n", llmLexicaMs);
        System.out.printf("  Fase Parser:        %4d ms\n", parserMs);
        System.out.printf("  Fase Semántica:     %4d ms\n", semanticMs);
        System.out.printf("  Tiempo Total:       %4d ms\n", totalMs);
        System.out.println("==========================================================");
    }
}
