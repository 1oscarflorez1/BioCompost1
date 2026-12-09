from pydantic import BaseModel, EmailStr, Field


class LoginEntrada(BaseModel):
    correo: EmailStr = Field(examples=["admin@biocompost.com"])
    contrasena: str = Field(min_length=1, max_length=50)


class FirebaseLoginEntrada(BaseModel):
    id_token: str = Field(
        min_length=20,
        max_length=5000,
        description="ID token que entrega Firebase Authentication a la app móvil al iniciar sesión",
    )


class UsuarioSesion(BaseModel):
    id_usuario: int
    nombre: str
    correo: str
    rol: str = Field(description="Código interno del rol: ADMINISTRADOR o RECOLECTOR")
    rol_nombre: str = Field(description="Nombre visible del rol")


class TokenRespuesta(BaseModel):
    access_token: str
    token_type: str = "bearer"
    usuario: UsuarioSesion
