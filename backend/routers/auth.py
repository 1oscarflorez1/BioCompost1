from fastapi import APIRouter, Depends

from routers.dependencias import usuario_actual
from schemas.auth import FirebaseLoginEntrada, LoginEntrada, TokenRespuesta, UsuarioSesion
from services import auth_service

router = APIRouter(prefix="/api/auth", tags=["Autenticación"])


@router.post(
    "/login",
    response_model=TokenRespuesta,
    summary="Iniciar sesión",
    responses={401: {"description": "Correo o contraseña incorrectos"}, 403: {"description": "Usuario inactivo"}},
)
def login(datos: LoginEntrada):
    """Valida las credenciales y devuelve un token JWT.

    En Swagger: copie el `access_token`, pulse **Authorize** y péguelo.
    """
    return auth_service.iniciar_sesion(datos.correo, datos.contrasena)


@router.post(
    "/firebase",
    response_model=TokenRespuesta,
    summary="Iniciar sesión con Firebase (app móvil)",
    responses={
        401: {"description": "El token de Firebase no es válido o expiró"},
        403: {"description": "Correo no verificado, no registrado en BioCompost o usuario inactivo"},
        503: {"description": "El servidor no tiene configuradas las credenciales de Firebase"},
    },
)
def login_firebase(datos: FirebaseLoginEntrada):
    """Intercambia el ID token de Firebase por el token JWT de BioCompost.

    1. La app móvil inicia sesión con Firebase Authentication (correo y contraseña).
    2. Envía aquí el `id_token` que le entregó Firebase.
    3. La API verifica ese token con firebase-admin, busca el correo en la tabla USUARIOS
       (debe existir y estar activo) y responde igual que `POST /api/auth/login`.

    Desde ese momento la app usa el `access_token` de BioCompost en el encabezado
    `Authorization`, igual que el frontend web. Los permisos salen del rol guardado en la base
    de datos, nunca de Firebase.
    """
    return auth_service.iniciar_sesion_firebase(datos.id_token)


@router.get("/me", response_model=UsuarioSesion, summary="Usuario de la sesión actual")
def usuario_sesion(usuario: dict = Depends(usuario_actual)):
    return usuario
