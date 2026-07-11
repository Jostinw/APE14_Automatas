package Ape12automatas;

import java.util.List;

/**
 * Interfaz para las estrategias de análisis léxico.
 */
public interface EstrategiaLexica {
    /**
     * Procesa la entrada y extrae tokens o llena los bloques de lenguaje natural pendientes.
     * 
     * @param entrada Entrada de texto a procesar.
     * @param tokensResultado Lista donde se añaden los tokens reconocidos.
     * @param bloquesPendientes Lista donde se añaden los bloques de lenguaje natural que requieren el LLM.
     */
    void procesar(String entrada, List<Token> tokensResultado, List<String> bloquesPendientes);
}
