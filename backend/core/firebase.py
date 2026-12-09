"""Verificación de los tokens de Firebase Authentication (inicio de sesión de la app móvil).

La app Android inicia sesión con Firebase (correo y contraseña) y envía a la API el
"ID token" que le entrega Firebase. Aquí se comprueba ese token con el SDK oficial
firebase-admin, usando la llave de la cuenta de servicio (service account) del proyecto
de Firebase (variables FIREBASE_CREDENTIALS_FILE o FIREBASE_CREDENTIALS del .env).

La inicialización es perezosa: firebase_admin se importa y se configura solo la primera
vez que se necesita. Así el backend arranca aunque falten la librería o las credenciales,
y el resto de la API (y el login web) siguen funcionando.
"""
import json
import logging
import threading

from core import config
from core.errores import NoAutorizado, ServicioNoDisponible

log = logging.getLogger("biocompost")

MENSAJE_NO_CONFIGURADO = "El inicio de sesión con Firebase no está configurado en el servidor"
MENSAJE_TOKEN_INVALIDO = "La sesión de Firebase no es válida o expiró. Inicie sesión nuevamente"
MENSAJE_SIN_VERIFICACION = "No fue posible verificar la sesión de Firebase en este momento. Intente nuevamente"

_app_firebase = None  # aplicación de firebase_admin ya inicializada (se crea una sola vez)
_candado = threading.Lock()  # evita inicializarla dos veces si llegan dos peticiones al tiempo


def credenciales_configuradas() -> bool:
    """True si el .env trae la ruta del JSON o el JSON como texto."""
    return bool(config.FIREBASE_CREDENTIALS_FILE or config.FIREBASE_CREDENTIALS)


def inicializar_firebase():
    """Devuelve la aplicación de firebase_admin, creándola la primera vez.

    Lanza ServicioNoDisponible (503) si faltan las credenciales, la librería
    firebase-admin no está instalada o el JSON de la llave no es válido.
    También la usa el script scripts/crear_cuentas_firebase.py.
    """
    global _app_firebase
    if not credenciales_configuradas():
        raise ServicioNoDisponible(MENSAJE_NO_CONFIGURADO)

    with _candado:
        if _app_firebase is not None:
            return _app_firebase

        try:
            import firebase_admin
            from firebase_admin import credentials
        except ImportError:
            log.error("Falta la librería firebase-admin. Ejecute: pip install -r requirements.txt")
            raise ServicioNoDisponible(MENSAJE_NO_CONFIGURADO)

        try:
            if config.FIREBASE_CREDENTIALS_FILE:
                credencial = credentials.Certificate(config.FIREBASE_CREDENTIALS_FILE)
            else:
                credencial = credentials.Certificate(json.loads(config.FIREBASE_CREDENTIALS))
            _app_firebase = firebase_admin.initialize_app(credencial)
        except (OSError, ValueError) as error:
            # OSError: no existe el archivo. ValueError: JSON mal formado o no es una service account.
            log.error("No fue posible cargar las credenciales de Firebase: %s", error)
            raise ServicioNoDisponible(MENSAJE_NO_CONFIGURADO)

        log.info("Firebase inicializado para el proyecto %s", credencial.project_id)
        return _app_firebase


def verificar_token(id_token: str) -> dict:
    """Verifica un ID token de Firebase y devuelve sus datos (email, email_verified, uid, ...).

    - Sin credenciales en el servidor -> ServicioNoDisponible (503).
    - Token inválido, alterado o expirado -> NoAutorizado (401).
    """
    app = inicializar_firebase()
    from firebase_admin import auth

    try:
        # check_revoked=False: no consulta a Firebase en cada inicio de sesión. Quien puede
        # entrar lo decide la tabla USUARIOS (columna activo), no Firebase.
        # clock_skew_seconds: tolera unos segundos de diferencia con el reloj del computador.
        return auth.verify_id_token(id_token, app=app, check_revoked=False, clock_skew_seconds=10)
    except auth.CertificateFetchError as error:
        # No se pudieron descargar las llaves públicas de Google (problema de red del servidor)
        log.error("No fue posible descargar los certificados de Firebase: %s", error)
        raise ServicioNoDisponible(MENSAJE_SIN_VERIFICACION)
    except (auth.InvalidIdTokenError, ValueError):
        raise NoAutorizado(MENSAJE_TOKEN_INVALIDO)
