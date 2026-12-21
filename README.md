# Kids Panel

Integración de Home Assistant que expone, por usuario, solo las entidades que elijas a una app companion (Android), sin dar acceso a toda la interfaz de HA.

## Instalación

**HACS:** ⋮ → Repositorios personalizados → pega la URL de este repo → categoría *Integración*.

**Manual:** copia `custom_components/kids_panel/` a `/config/custom_components/` y reinicia.

Después: Ajustes → Dispositivos y servicios → Añadir integración → *Kids Panel*.

## Configuración

1. Crea un usuario **no administrador** por cada hijo.
2. En la integración, pulsa *Configurar*, elige el usuario y las entidades visibles.

## App Android

Código en `android/` (Kotlin + Compose). El APK se compila con GitHub Actions: pestaña *Actions* → *Build Android APK* → artefacto `kids-panel-debug-apk`. Instálalo en el móvil (permitir orígenes desconocidos) e inicia sesión con la URL de HA (`http://IP:8123`), usuario y contraseña del hijo.

## API

Requiere `Authorization: Bearer <token>` del usuario.

- `GET /api/kids_panel/entities`: entidades asignadas al usuario.
- `POST /api/kids_panel/call_service` con `{"entity_id", "service", "data"}`: solo servicios de la lista blanca (`const.py`) sobre entidades asignadas.
