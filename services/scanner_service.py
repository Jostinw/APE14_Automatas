import subprocess
import json

class ServicioEscaneo:
    """Clase adaptadora ligera que ejecuta el compilador híbrido en Java."""
    
    @staticmethod
    def compilar_y_ejecutar(texto_usuario: str) -> dict:
        try:
            # Ejecutar el subproceso Java con la lista rígida especificada
            resultado = subprocess.run(
                ["java", "-cp", "bin", "Ape12automatas.Main", "--json", texto_usuario],
                capture_output=True,
                text=True
            )
            
            if resultado.returncode != 0:
                return {
                    "error": True,
                    "message": f"Error del compilador Java (código de salida {resultado.returncode}): {resultado.stderr.strip()}",
                    "tokens": [],
                    "ast": {},
                    "tiempo_segundos": 0.0,
                    "tiempos": {
                        "total_ms": 0, "lexer_ms": 0, "dfa_ms": 0, "llm_ms": 0, "parser_ms": 0, "semantic_ms": 0
                    }
                }
            
            # Parsear la salida JSON del Main de Java
            salida_json = json.loads(resultado.stdout.strip())
            
            # Mapear los tiempos obtenidos a la estructura esperada por el frontend
            tiempos_java = salida_json.get("tiempos", {})
            dfa_ms = tiempos_java.get("dfa_ms", 0)
            llm_ms = tiempos_java.get("llm_ms", 0)
            parser_ms = tiempos_java.get("parser_ms", 0)
            semantic_ms = tiempos_java.get("semantic_ms", 0)
            total_ms = tiempos_java.get("total_ms", 0)
            
            tiempos_mapeados = {
                "total_ms": total_ms,
                "lexer_ms": dfa_ms + llm_ms,
                "dfa_ms": dfa_ms,
                "llm_ms": llm_ms,
                "parser_ms": parser_ms,
                "semantic_ms": semantic_ms
            }
            
            return {
                "error": salida_json.get("error", False),
                "message": salida_json.get("mensaje", ""),
                "entrada": salida_json.get("entrada", texto_usuario),
                "tokens": salida_json.get("tokens", []),
                "ast": salida_json.get("ast", {}),
                "tiempo_segundos": total_ms / 1000.0,
                "tiempos": tiempos_mapeados
            }
            
        except Exception as e:
            return {
                "error": True,
                "message": f"Error de ejecución del subproceso Java: {str(e)}",
                "tokens": [],
                "ast": {},
                "tiempo_segundos": 0.0,
                "tiempos": {
                    "total_ms": 0, "lexer_ms": 0, "dfa_ms": 0, "llm_ms": 0, "parser_ms": 0, "semantic_ms": 0
                }
            }
