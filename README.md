# AETHERIUM LOGIN & SECURITY

Plugin Paper para cuentas AETHERIUM, autenticación y controles de seguridad.

## Estado de la rama 0.5.0

Esta versión adapta la base 0.4.0 al servidor Paper 26.4.1 y Java 25, conservando el flujo de credenciales y las medidas de seguridad existentes:

- **Registro:** usuario privado de AETHERIUM elegido por el jugador, contraseña y repetición de contraseña. El registro sólo continúa si ambas contraseñas coinciden.
- **Inicio de sesión:** únicamente usuario privado de AETHERIUM y contraseña. La repetición de contraseña nunca se solicita al iniciar sesión.
- **El usuario privado NO cambia el nombre visible del jugador en Minecraft.** Por ejemplo, el perfil puede seguir apareciendo como `alcusero` dentro del servidor mientras usa `aetherium` como identificador privado para entrar a su cuenta.
- Cada cuenta AETHERIUM queda vinculada al UUID real que Paper obtiene de la conexión. En el login se comprueba que ese UUID coincida con el propietario de la cuenta.
- Las credenciales no se aceptan como argumentos de comandos ni en el chat.
- SQLite, Argon2id, bloqueo temporal por intentos fallidos y TOTP RFC 6238 con semillas cifradas AES-256-GCM.
- Tokens de sesión aleatorios; sólo se almacena su hash y expiran a las 12 horas.
- Revocación de sesión al cerrar sesión, desconectarse o apagar el plugin.
- El gate previo al login bloquea las acciones de juego configuradas hasta completar la autenticación.
- Las operaciones Argon2id/SQLite se ejecutan fuera del hilo principal de Paper.

## Requisitos de compilación y servidor

- Paper 26.4.1
- Java 25
- Paper API `26.4.1.build.+`
- Gradle 9.9.4

## Clave de cifrado TOTP

En el primer arranque el plugin genera `plugins/AetheriumLogin/totp.key`, con 32 bytes aleatorios codificados en Base64. El archivo debe mantenerse privado y respaldarse de forma segura fuera del servidor.

**No borres ni reemplaces esta clave después de activar 2FA:** las semillas existentes no podrán descifrarse. No subas el archivo a Git ni lo compartas.

## Compilar

```bash
gradle clean verifyPluginJar
```

El JAR se genera en `build/libs/`. GitHub Actions publica el artefacto `aetherium-login-security-0.5.0` cuando la compilación termina correctamente.

## Estado de producción: todavía no listo

La entrada temporal continúa usando ventanas anvil de Paper. El endpoint HTTPS privado que conectará Visual2 Extension con este plugin todavía no está implementado. Tampoco están terminados el alta guiada de 2FA ni la recuperación de cuentas.

Visual2 Extension no debe enviar contraseñas por chat, argumentos de comandos ni plugin messages sin cifrado. La siguiente fase implementará un canal HTTPS con certificado válido, desafíos de un solo uso vinculados a la conexión real de Paper, protección contra replay, límites por IP/cuenta y validación de identidad exclusivamente del lado servidor. No se confiará en UUID declarados libremente por el cliente.

Hasta que ese transporte exista y se pruebe, no habilites este plugin como sistema de autenticación de producción ni expongas credenciales.

## Integración CORE

Se registra opcionalmente el módulo `aetherium:login-security` mediante el servicio público `ModuleRegistry` de AETHERIUM-CORE. CORE no es obligatorio para el almacenamiento ni para la API de autenticación.

## Política de cuentas

Minecraft Premium ya autentica la sesión Microsoft; eso no reemplaza la cuenta AETHERIUM. Todos los jugadores, incluidos los Premium, tendrán credenciales AETHERIUM propias. El 2FA será obligatorio para administradores y opcional para jugadores.
