package Ape12automatas;

/**
 * Representa un token detectado en el análisis léxico.
 */
public record Token(String tipo, String lexema, String hiloEmisor) {
    @Override
    public String toString() {
        return String.format("Token[tipo=%s, lexema='%s', hiloEmisor=%s]", tipo, lexema, hiloEmisor);
    }
}
