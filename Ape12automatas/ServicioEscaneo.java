package Ape12automatas;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Servicio encargado de orquestar el escaneo híbrido (DFA + LLM)
 * y de calcular los tiempos detallados de ejecución.
 */
public class ServicioEscaneo {

    private final EstrategiaAutomata estrategiaAutomata;
    private final EstrategiaLLM estrategiaLLM;
    
    private long tiempoDfaMs = 0;
    private long tiempoLlmMs = 0;

    public ServicioEscaneo() {
        this.estrategiaAutomata = new EstrategiaAutomata();
        this.estrategiaLLM = new EstrategiaLLM();
    }

    /**
     * Realiza el análisis léxico híbrido y retorna los tokens.
     */
    public List<Token> escanear(String entrada) {
        // 1. Ejecutar DFA (Autómata) en el hilo principal
        long startDfa = System.nanoTime();
        
        List<Token> tokensFinales = new ArrayList<>();
        List<String> bloquesPendientes = new ArrayList<>();
        
        estrategiaAutomata.procesar(entrada, tokensFinales, bloquesPendientes);
        
        long endDfa = System.nanoTime();
        this.tiempoDfaMs = (endDfa - startDfa) / 1_000_000;

        // 2. Ejecutar LLM de forma concurrente para los bloques de lenguaje natural
        long startLlm = System.nanoTime();
        
        if (!bloquesPendientes.isEmpty()) {
            ExecutorService executor = Executors.newFixedThreadPool(bloquesPendientes.size());
            List<Callable<Token>> tareas = new ArrayList<>();
            
            for (int i = 0; i < bloquesPendientes.size(); i++) {
                final String bloque = bloquesPendientes.get(i);
                final int index = i;
                tareas.add(() -> estrategiaLLM.clasificarBloque(bloque, index));
            }
            
            try {
                List<Future<Token>> resultados = executor.invokeAll(tareas);
                for (Future<Token> resultado : resultados) {
                    tokensFinales.add(resultado.get()); // Espera bloqueante para cada hilo
                }
            } catch (Exception e) {
                System.err.println("Error en escaneo concurrente LLM: " + e.getMessage());
            } finally {
                executor.shutdown();
            }
        }
        
        long endLlm = System.nanoTime();
        this.tiempoLlmMs = (endLlm - startLlm) / 1_000_000;

        return tokensFinales;
    }

    public long getTiempoDfaMs() {
        return Math.max(1, tiempoDfaMs); // Al menos 1ms para visualización si es extremadamente rápido
    }

    public long getTiempoLlmMs() {
        return tiempoLlmMs;
    }
}
