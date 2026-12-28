# AETHERIUM LOGIN & SECURITY

## Versión 0.6.0 — Paper 26.4.1 / Java 25

Esta actualización completa el flujo básico de inscripción de 2FA que faltaba en 0.5.0:

- Registro: usuario privado AETHERIUM, contraseña y repetición de contraseña.
- Login: usuario privado y contraseña; el identificador privado no modifica el nickname de Minecraft.
- Vinculación de cada cuenta al UUID autenticado por Paper.
- SQLite, Argon2id, bloqueo temporal por intentos fallidos y sesiones aleatorias de 12 horas.
- TOTP RFC 6238 con secreto cifrado mediante AES-256-GCM.
- Los administradores que todavía no tengan 2FA deben completar la inscripción antes de iniciar sesión.
- Los jugadores pueden activar 2FA con `/2fa` después de iniciar sesión, si `accounts.allow-player-2fa` está habilitado.
- La semilla de configuración se muestra únicamente al jugador; debe agregarse a una aplicación autenticadora y confirmarse con el código de seis dígitos.
- Contraseñas y códigos nunca se aceptan como argumentos de comandos o mensajes de chat.

## Requisitos

- Paper 26.4.1
- Java 25
- Gradle 9.9.4
- Paper API `26.4.1.build.+`

## Clave TOTP

El primer inicio genera `plugins/AetheriumLogin/totp.key`. Conservá una copia privada y segura. No la borres ni reemplaces: las semillas 2FA existentes quedarían irrecuperables. No subas este archivo a Git.

## Compilar

```bash
gradle clean verifyPluginJar
```

El JAR se genera en `build/libs/`; GitHub Actions publica `aetherium-login-security-0.6.0` si todas las verificaciones pasan.

## Pendiente antes de producción

Esta versión todavía usa ventanas anvil como entrada temporal. El endpoint HTTPS entre Visual2 Extension y Paper no está implementado; tampoco existen recuperación de cuentas ni códigos de recuperación 2FA. La semilla se muestra en el chat privado del jugador, por lo que se recomienda configurar el registro del servidor para no almacenar mensajes privados de plugins.

No usar como autenticación de producción ni exponer credenciales hasta implementar y probar HTTPS con certificado válido, desafíos de un solo uso vinculados a la conexión real de Paper, protección contra replay y límites por IP/cuenta. El servidor debe seguir siendo la única autoridad sobre el UUID; nunca confiar en un UUID declarado por el cliente.

## Integración CORE

El módulo `aetherium:login-security` se registra opcionalmente mediante la API pública de AETHERIUM-CORE. CORE no es requisito para la autenticación ni el almacenamiento.
