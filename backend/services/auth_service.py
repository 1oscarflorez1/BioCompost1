from core.errores import NoAutorizado, Prohibido
from core.firebase import verificar_token
from core.security import crear_token, verificar_contrasena
from database.connection import consultar_uno

# rol = código interno fijo (permisos); rol_nombre = nombre visible editable
SQL_USUARIO = """
    SELECT u.id_usuario, u.nombre, u.correo, u.contrasena_hash, u.activo,
           r.codigo AS rol, r.nombre AS rol_nombre
      FROM usuarios u
      JOIN roles r ON r.id_rol = u.id_rol
"""


def iniciar_sesion(correo: str, contrasena: str) -> dict:
    usuario = consultar_uno(SQL_USUARIO + " WHERE LOWER(u.correo) = LOWER(:correo)", {"correo": correo})
    if not usuario or not verificar_contrasena(contrasena, usuario["contrasena_hash"]):
        raise NoAutorizado("Correo o contraseña incorrectos")
    if usuario["activo"] != "S":
        raise Prohibido("El usuario está inactivo. Contacte al administrador de planta")
    return {"access_token": crear_token(usuario), "token_type": "bearer", "usuario": usuario}


def iniciar_sesion_firebase(id_token: str) -> dict:
    """Cambia el ID token de Firebase (app móvil) por el token JWT propio de BioCompost.

    Firebase solo confirma QUIÉN es la persona (su correo). Quién puede entrar y con qué
    permisos lo sigue decidiendo la tabla USUARIOS: el correo debe estar registrado y activo.
    """
    datos_token = verificar_token(id_token)
    if not datos_token.get("email_verified"):
        raise Prohibido("La cuenta de Firebase no tiene el correo verificado")
    correo = datos_token.get("email")
    if not correo:
        raise NoAutorizado("La sesión de Firebase no tiene un correo electrónico asociado")

    usuario = consultar_uno(SQL_USUARIO + " WHERE LOWER(u.correo) = LOWER(:correo)", {"correo": correo})
    if not usuario:
        raise Prohibido("El correo no está registrado en BioCompost. Solicite acceso al administrador")
    if usuario["activo"] != "S":
        raise Prohibido("El usuario está inactivo. Contacte al administrador de planta")
    # Misma respuesta que el login con contraseña: la app usa este token en el resto de la API
    return {"access_token": crear_token(usuario), "token_type": "bearer", "usuario": usuario}


def obtener_usuario_sesion(id_usuario: int) -> dict | None:
    return consultar_uno(SQL_USUARIO + " WHERE u.id_usuario = :id", {"id": id_usuario})
