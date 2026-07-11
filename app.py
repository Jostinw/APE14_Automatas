from flask import Flask, render_template, request, jsonify
from services.scanner_service import ServicioEscaneo

app = Flask(__name__, template_folder='templates', static_folder='static')

@app.route('/')
def inicio():
    """Ruta principal que renderiza el panel de control del compilador."""
    return render_template('index.html')

@app.route('/api/scan', methods=['POST'])
def escanear_api():
    """Ruta API que ejecuta el proceso completo de compilación en Java (Léxico, Sintáctico y Semántico)."""
    datos = request.get_json() or {}
    texto = datos.get('text', '').strip()
    
    if not texto:
        return jsonify({
            "error": True,
            "message": "Por favor ingrese código fuente para analizar.",
            "tokens": [],
            "tiempo_segundos": 0.0
        }), 200

    resultado = ServicioEscaneo.compilar_y_ejecutar(texto)
    return jsonify(resultado)

if __name__ == '__main__':
    app.run(host='0.0.0.0', port=5000, debug=True)
