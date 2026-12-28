# AETHERIUM LOGIN & SECURITY

Plugin Paper para cuentas AETHERIUM, autenticación y controles de seguridad.

## Estado de esta rama 0.1.0

Implementación inicial del backend:
- Persistencia SQLite con cuentas ligadas al UUID de Minecraft.
- Contraseñas con Argon2id; política mínima de 12 caracteres.
- Límite de intentos y bloqueo temporal por cuenta.
- TOTP RFC 6238, secretos cifrados con AES-256-GCM.
- Tokens de sesión aleatorios, almacenados en memoria como hashes y con expiración de 12 horas.
- Puente opcional al `ModuleRegistry` de AETHERIUM-CORE.
- Workflow CI con Gradle 8.12.1 y Java 21.

**No es una versión lista para producción.** Todavía no existe el canal HTTPS privado ni la interfaz Fabric/Visual para que los jugadores envíen credenciales de forma segura. No se bloquea el acceso al servidor ni se solicitan contraseñas por chat.

## Requisitos

- Paper 1.21.4
- Java 21
- Gradle 8.12.1

## Clave de cifrado TOTP

El plugin necesita una clave externa llamada `AETHERIUM_TOTP_KEY`. Generá 32 bytes aleatorios y codificalos en Base64; configurala como variable de entorno del proceso que ejecuta Paper. Nunca la guardes en Git, en `config.yml` ni en mensajes de consola.

Ejemplo de generación local (no subir el resultado al repositorio):

```bash
openssl rand -base64 32
```

Sin esta variable, SQLite puede inicializarse pero la API de autenticación permanece deshabilitada. La pérdida de la clave impide descifrar las semillas TOTP existentes; guardá una copia segura fuera del servidor.

## Compilar

```bash
gradle clean verifyPluginJar
```

El JAR se genera en `build/libs/`.

## Interfaz y transporte pendiente

La interfaz debe enviar credenciales desde un cliente confiable a un endpoint HTTPS con certificado válido, protección anti-CSRF/replay, límites por IP y cuenta, y validación estricta del UUID en el servidor. No se aceptarán contraseñas en chat, comandos, plugin messages sin cifrado ni datos de identidad declarados por el cliente.

## Integración CORE

Se registra opcionalmente el módulo `aetherium:login-security` mediante el servicio público `ModuleRegistry` de AETHERIUM-CORE. CORE no es obligatorio para el almacenamiento y la API de autenticación.

## Política

Minecraft Premium ya autentica la sesión Microsoft; eso no reemplaza la cuenta AETHERIUM. La cuenta AETHERIUM tiene credenciales propias. 2FA obligatorio para administradores y opcional para jugadores, activable por cuenta.
