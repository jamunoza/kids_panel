# Kids Panel

Integración de Home Assistant que expone, por usuario, solo las entidades que elijas a una app companion (Android), sin dar acceso a toda la interfaz de HA.

## Instalación

**HACS:** ⋮ → Repositorios personalizados → pega la URL de este repo → categoría *Integración*.

**Manual:** copia `custom_components/kids_panel/` a `/config/custom_components/` y reinicia.

Después: Ajustes → Dispositivos y servicios → Añadir integración → *Kids Panel*.

## Configuración

1. Crea un usuario **no administrador** por cada hijo.
2. En la integración, pulsa *Configurar*, elige el usuario y las entidades visibles.

## API

Requiere `Authorization: Bearer <token>` del usuario.

- `GET /api/kids_panel/entities`: entidades asignadas al usuario.
- `POST /api/kids_panel/call_service` con `{"entity_id", "service", "data"}`: solo servicios de la lista blanca (`const.py`) sobre entidades asignadas.
