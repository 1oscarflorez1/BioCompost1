"""Configuración de la aplicación leída desde variables de entorno.

Las credenciales NUNCA se escriben en el código: se leen del archivo .env
(ubicado en la raíz del repositorio) o de las variables del sistema.
"""
import os
from pathlib import Path

from dotenv import load_dotenv

BACKEND_DIR = Path(__file__).resolve().parent.parent
RAIZ_PROYECTO = BACKEND_DIR.parent

# ARCHIVO_ENV permite usar otro archivo de variables, por ejemplo .env.nube
# para cargar los datos en la base de Oracle Cloud desde este computador.
if os.getenv("ARCHIVO_ENV"):
    load_dotenv(RAIZ_PROYECTO / os.environ["ARCHIVO_ENV"], override=True)
load_dotenv(RAIZ_PROYECTO / ".env")  # .env en la raíz del repositorio
load_dotenv(BACKEND_DIR / ".env")  # alternativa: .env dentro de backend/


def _requerida(nombre: str) -> str:
    valor = os.getenv(nombre)
    if not valor:
        raise RuntimeError(
            f"Falta la variable de entorno {nombre}. Copie .env.example como .env y complete los valores."
        )
    return valor


# Base de datos Oracle
DB_USER = _requerida("DB_USER")
DB_PASSWORD = _requerida("DB_PASSWORD")
DB_DSN = os.getenv("DB_DSN", "localhost:1521/FREEPDB1")

# Solo para Oracle Autonomous Database (nube): carpeta del wallet y su contraseña.
# En local (Docker) se dejan vacías.
DB_WALLET_DIR = os.getenv("DB_WALLET_DIR")
if DB_WALLET_DIR and not Path(DB_WALLET_DIR).is_absolute():
    DB_WALLET_DIR = str(RAIZ_PROYECTO / DB_WALLET_DIR)
DB_WALLET_PASSWORD = os.getenv("DB_WALLET_PASSWORD")

# Seguridad (JWT)
JWT_SECRET = _requerida("JWT_SECRET")
JWT_ALGORITHM = "HS256"
JWT_EXPIRE_MINUTES = int(os.getenv("JWT_EXPIRE_MINUTES", "480"))

# Firebase: inicio de sesión de la app móvil (POST /api/auth/firebase).
# Ambas variables son opcionales: sin ellas la API funciona igual y esa ruta responde 503.
# - FIREBASE_CREDENTIALS_FILE: ruta al JSON de la cuenta de servicio (service account) de Firebase.
#   Si es relativa, se toma desde la raíz del repositorio (igual que DB_WALLET_DIR).
# - FIREBASE_CREDENTIALS: el contenido de ese mismo JSON como texto (alternativa para Render).
FIREBASE_CREDENTIALS_FILE = os.getenv("FIREBASE_CREDENTIALS_FILE") or None
if FIREBASE_CREDENTIALS_FILE and not Path(FIREBASE_CREDENTIALS_FILE).is_absolute():
    FIREBASE_CREDENTIALS_FILE = str(RAIZ_PROYECTO / FIREBASE_CREDENTIALS_FILE)
FIREBASE_CREDENTIALS = os.getenv("FIREBASE_CREDENTIALS") or None

# Orígenes del frontend autorizados a consumir la API (CORS)
CORS_ORIGINS = [
    origen.strip()
    for origen in os.getenv("CORS_ORIGINS", "http://localhost:5500,http://127.0.0.1:5500").split(",")
    if origen.strip()
]
