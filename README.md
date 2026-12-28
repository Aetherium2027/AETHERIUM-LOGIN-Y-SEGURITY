# AETHERIUM LOGIN & SECURITY

Plugin Paper para cuentas AETHERIUM, autenticación y controles de seguridad.

## Estado 0.1.0

Esta rama contiene la estructura inicial, almacenamiento SQLite, hash Argon2id, verificación TOTP RFC 6238 y puente opcional hacia el registro de módulos de AETHERIUM-CORE.

**No es todavía una versión lista para producción ni debe instalarse en un servidor público.** La interfaz segura de registro/login, el cifrado de secretos TOTP, la recuperación de cuentas, las sesiones y la aplicación efectiva de límites de intentos siguen pendientes.

## Requisitos

- Paper 1.21.4
- Java 21
- Gradle 8.12.1

## Compilar

```bash
gradle clean verifyPluginJar
```

El JAR se genera en `build/libs/`.

## Seguridad

- No se solicitan contraseñas por chat ni comandos.
- Argon2id con sal aleatoria incorporada en el formato codificado.
- TOTP de seis dígitos con ventana configurable.
- SQLite local; el secreto TOTP no se persiste hasta implementar cifrado con una clave externa.
- Nunca guardar claves, contraseñas ni tokens en el repositorio.

## Integración CORE

El plugin intenta localizar el servicio `ModuleRegistry` de AETHERIUM-CORE y registrar `aetherium:login-security`. Si CORE no está instalado, continúa en modo independiente.
