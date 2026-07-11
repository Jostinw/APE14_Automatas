package Ape12automatas;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Clase que centraliza la definición de la gramática, las reglas de tipos
 * y los prompts de sistema para Ollama.
 */
public class Gramatica {

    // Reglas gramaticales escritas en formato EBNF
    public static final Map<String, String> PRODUCCIONES = new LinkedHashMap<>();

    static {
        PRODUCCIONES.put("Programa", "Programa ::= Sentencia");
        PRODUCCIONES.put("Sentencia", "Sentencia ::= [ \"convertir\" ] VALOR UnidadOrigen UnidadDestino");
        PRODUCCIONES.put("UnidadOrigen", "UnidadOrigen ::= UNIDAD_ORIGEN_C | UNIDAD_ORIGEN_F | UNIDAD_ORIGEN_K | UNIDAD_ORIGEN_M");
        PRODUCCIONES.put("UnidadDestino", "UnidadDestino ::= UNIDAD_DESTINO_C | UNIDAD_DESTINO_F | UNIDAD_DESTINO_K | UNIDAD_DESTINO_M");
    }

    // Prompt del sistema para la clasificación de unidades del Lexer (Práctica 12)
    public static final String SYSTEM_PROMPT_LEXER =
        "Actúa como un Tokenizador Normalizador estricto para un compilador de conversión de unidades. " +
        "Se te dará una palabra o frase en lenguaje natural, y debes clasificarla en uno de estos tokens:\n" +
        "- UNIDAD_ORIGEN_C: Celsius origen (ej. 'grados centígrados', 'celsius').\n" +
        "- UNIDAD_DESTINO_C: Celsius destino (ej. 'a celsius', 'a centígrados').\n" +
        "- UNIDAD_ORIGEN_F: Fahrenheit origen (ej. 'grados fahrenheit').\n" +
        "- UNIDAD_DESTINO_F: Fahrenheit destino (ej. 'a fahrenheit').\n" +
        "- UNIDAD_ORIGEN_K: Kelvin origen (ej. 'grados kelvin').\n" +
        "- UNIDAD_DESTINO_K: Kelvin destino (ej. 'a kelvin').\n" +
        "- UNIDAD_ORIGEN_M: Masa origen (ej. 'kilogramos', 'libras', 'gramos').\n" +
        "- UNIDAD_DESTINO_M: Masa destino (ej. 'a libras', 'a kilogramos', 'a gramos').\n\n" +
        "Devuelve ÚNICAMENTE el nombre del token (sin comillas, sin explicaciones, sin puntos). Solo el token.";

    // Prompt del sistema para el Parser en caso de error sintáctico (Práctica 13)
    public static final String SYSTEM_PROMPT_PARSER =
        "Eres un validador sintáctico. Debes responder estrictamente con un JSON en este formato:\n" +
        "Si 'Sintaxis Válida' es 'Sí':\n" +
        "{\n" +
        "  \"error\": false,\n" +
        "  \"mensaje\": \"Sintaxis válida\"\n" +
        "}\n" +
        "Si 'Sintaxis Válida' es 'No':\n" +
        "{\n" +
        "  \"error\": true,\n" +
        "  \"mensaje\": \"<Explicación clara en español de qué elemento obligatorio falta>\"\n" +
        "}";

    // Prompt del sistema para el Analizador Semántico en caso de error de tipos/compatibilidad (Práctica 14)
    public static final String SYSTEM_PROMPT_SEMANTICO =
        "Eres un validador semántico. Debes responder estrictamente con un JSON en este formato:\n" +
        "Si 'Físicamente Compatibles' es 'Sí':\n" +
        "{\n" +
        "  \"error\": false,\n" +
        "  \"mensaje\": \"Análisis semántico exitoso\"\n" +
        "}\n" +
        "Si 'Físicamente Compatibles' es 'No':\n" +
        "{\n" +
        "  \"error\": true,\n" +
        "  \"mensaje\": \"<Explicación educativa en español de por qué no se pueden mezclar estas magnitudes físicas>\"\n" +
        "}";
}
