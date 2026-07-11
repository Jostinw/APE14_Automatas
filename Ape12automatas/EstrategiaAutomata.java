package Ape12automatas;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Estrategia de Autómata Finito Determinista (AFD) basada en expresiones regulares
 * para extraer tokens numéricos de forma inmediata y recolectar bloques de texto.
 */
public class EstrategiaAutomata implements EstrategiaLexica {
    
    private static final Pattern PATRON_NUMERO = Pattern.compile("\\b\\d+(\\.\\d+)?\\b");

    @Override
    public void procesar(String entrada, List<Token> tokensResultado, List<String> bloquesPendientes) {
        // Extraer números usando regex (< 1ms)
        Matcher matcherNumero = PATRON_NUMERO.matcher(entrada);
        while (matcherNumero.find()) {
            tokensResultado.add(new Token("VALOR", matcherNumero.group(), Thread.currentThread().getName()));
        }

        // Limpiar la palabra clave inicial opcional "convertir"
        String textoProcesar = entrada.toLowerCase().replace("convertir", "").trim();
        
        // Dividir el texto utilizando los números como separadores para aislar los textos de las unidades
        String[] partesPorNumeros = textoProcesar.split("\\b\\d+(\\.\\d+)?\\b");
        
        for (String parte : partesPorNumeros) {
            String bloqueLimpiado = parte.trim();
            if (!bloqueLimpiado.isEmpty()) {
                // Separar usando la preposición "a" como delimitador de destino (ej. "a fahrenheit")
                String[] subBloques = bloqueLimpiado.split("(?=\\ba\\b)");
                for (String sub : subBloques) {
                    String subTrim = sub.trim();
                    if (!subTrim.isEmpty()) {
                        bloquesPendientes.add(subTrim);
                    }
                }
            }
        }
    }
}
