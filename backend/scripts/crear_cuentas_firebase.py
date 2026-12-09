"""Crea en Firebase Authentication las cuentas de los usuarios de BioCompost (app móvil).

La app móvil inicia sesión con Firebase; luego la API busca ese correo en la tabla
USUARIOS. Este script crea la cuenta de Firebase de cada usuario ACTIVO de BioCompost,
con el correo ya verificado y una contraseña temporal que se pide por teclado.

Requisitos:
    - Variable FIREBASE_CREDENTIALS_FILE (o FIREBASE_CREDENTIALS) en el .env.
    - Oracle en ejecución con los usuarios cargados.

Uso (desde la carpeta backend, con el entorno virtual activo):
    python scripts/crear_cuentas_firebase.py correo1 correo2 ...
Ejemplo:
    python scripts/crear_cuentas_firebase.py admin@biocompost.com carlos.rodriguez@biocompost.com

Todas las cuentas creadas en una misma ejecución reciben la misma contraseña temporal.
Si una cuenta ya existe en Firebase, se informa y no se modifica.

Contraseña olvidada: la contraseña no se guarda en ningún lado. Para poner una nueva a
cuentas que ya existen, agregue --restablecer:
    python scripts/crear_cuentas_firebase.py --restablecer admin@biocompost.com
"""
import sys
from getpass import getpass
from pathlib import Path

# Permite importar core/ y database/ aunque el script esté dentro de backend/scripts
sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from core.errores import ServicioNoDisponible  # noqa: E402
from core.firebase import inicializar_firebase  # noqa: E402
from database.connection import cerrar_pool, consultar_uno  # noqa: E402

SQL_USUARIO = "SELECT nombre, correo, activo FROM usuarios WHERE LOWER(correo) = LOWER(:correo)"


def pedir_contrasena() -> str:
    """Pide la contraseña temporal dos veces (no se muestra en pantalla ni se imprime)."""
    while True:
        contrasena = getpass("Contraseña temporal para las cuentas (mín. 8, letras y números): ")
        if len(contrasena) < 8:
            print("  La contraseña debe tener al menos 8 caracteres.")
            continue
        if not (any(c.isalpha() for c in contrasena) and any(c.isdigit() for c in contrasena)):
            print("  La contraseña debe contener letras y números.")
            continue
        if getpass("Repita la contraseña: ") != contrasena:
            print("  Las contraseñas no coinciden. Intente de nuevo.")
            continue
        return contrasena


def buscar_usuarios(correos: list[str]) -> list[dict]:
    """Devuelve los usuarios ACTIVOS de BioCompost que corresponden a los correos dados."""
    usuarios = []
    for correo in correos:
        usuario = consultar_uno(SQL_USUARIO, {"correo": correo})
        if not usuario:
            print(f"  - {correo}: no está registrado en BioCompost; se omite.")
        elif usuario["activo"] != "S":
            print(f"  - {correo}: el usuario está inactivo en BioCompost; se omite.")
        else:
            usuarios.append(usuario)
    return usuarios


def main() -> int:
    argumentos = [a.strip() for a in sys.argv[1:] if a.strip()]
    restablecer = "--restablecer" in argumentos
    correos = [a for a in argumentos if a != "--restablecer"]
    if not correos:
        print("Uso: python scripts/crear_cuentas_firebase.py [--restablecer] correo1 correo2 ...")
        return 1

    try:
        app = inicializar_firebase()
    except ServicioNoDisponible:
        print("No fue posible conectar con Firebase. Revise FIREBASE_CREDENTIALS_FILE en el .env,")
        print("que el archivo JSON exista y que firebase-admin esté instalado (pip install -r requirements.txt).")
        return 1
    from firebase_admin import auth

    print("Buscando los usuarios en BioCompost...")
    try:
        usuarios = buscar_usuarios(correos)
    finally:
        cerrar_pool()
    if not usuarios:
        print("No hay usuarios activos para crear.")
        return 1

    contrasena = pedir_contrasena()
    creadas, fallidas = 0, 0
    print("\nCreando cuentas en Firebase...")
    for usuario in usuarios:
        try:
            auth.create_user(
                email=usuario["correo"],
                password=contrasena,
                email_verified=True,  # la API exige correo verificado
                display_name=usuario["nombre"],
                app=app,
            )
            print(f"  + {usuario['correo']}: cuenta creada ({usuario['nombre']}).")
            creadas += 1
        except auth.EmailAlreadyExistsError:
            if not restablecer:
                print(f"  = {usuario['correo']}: ya existe en Firebase; no se modifica "
                      "(use --restablecer para ponerle esta contraseña).")
                continue
            try:
                existente = auth.get_user_by_email(usuario["correo"], app=app)
                auth.update_user(existente.uid, password=contrasena, email_verified=True, app=app)
                print(f"  * {usuario['correo']}: contraseña restablecida ({usuario['nombre']}).")
                creadas += 1
            except Exception as error:
                print(f"  ! {usuario['correo']}: no se pudo restablecer la contraseña ({error}).")
                fallidas += 1
        except Exception as error:  # por ejemplo, contraseña rechazada o sin conexión
            print(f"  ! {usuario['correo']}: no se pudo crear la cuenta ({error}).")
            fallidas += 1

    print(f"\nListo: {creadas} cuenta(s) creada(s) o restablecida(s), {fallidas} con error.")
    print("Entregue la contraseña temporal a cada persona por un medio privado.")
    return 1 if fallidas else 0


if __name__ == "__main__":
    sys.exit(main())
