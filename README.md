# AETHERIUM LOGIN & SECURITY

Sistema centralizado de cuentas, autenticación y seguridad para el ecosistema AETHERIUM.

## Estado del proyecto

- Versión inicial planificada: **0.1.0**
- Plataforma objetivo: **Paper 1.21.4 / Java 21**
- Integración: **AETHERIUM-CORE** mediante su API pública de módulos.
- Estado: inicialización del repositorio. La implementación se realizará en una rama de trabajo y mediante Pull Request; no se desarrollará directamente sobre `main`.

## Alcance

- Registro e inicio de sesión de cuentas AETHERIUM, incluidas cuentas que también utilizan Minecraft Premium.
- Contraseñas almacenadas únicamente como hashes Argon2id con sal individual.
- Segundo factor (TOTP): obligatorio para administradores y opcional para jugadores.
- Recuperación segura de cuentas, limitación de intentos, protección contra fuerza bruta y gestión de sesiones.
- Auditoría de seguridad sin registrar contraseñas, códigos 2FA ni tokens secretos.
- Integración con AETHERIUM-CORE sin dependencia obligatoria para el arranque independiente.

## Principios de seguridad

La autenticación oficial de Minecraft y la cuenta AETHERIUM son pruebas de identidad distintas. Una sesión Premium válida no sustituye la contraseña ni el segundo factor de AETHERIUM. El servidor nunca debe confiar en datos de identidad enviados por el cliente.

Los secretos, claves de recuperación y credenciales de base de datos se gestionarán fuera del repositorio. No se deben subir secretos reales a Git.

## Desarrollo

El trabajo se realizará en ramas versionadas, con compilación automatizada y revisión mediante Pull Request. Ningún cambio se fusionará en `main` sin autorización explícita.

## Próxima etapa

Crear la estructura Gradle y el plugin Paper 0.1.0, implementar el contrato de módulo para AETHERIUM-CORE y construir la primera capa de persistencia y autenticación.
