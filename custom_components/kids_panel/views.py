"""HTTP API for the companion app."""

from __future__ import annotations

from http import HTTPStatus
from typing import Any

from aiohttp import web
from homeassistant.components.http import HomeAssistantView
from homeassistant.core import HomeAssistant

from .const import ALLOWED_DATA_KEYS, ALLOWED_SERVICES, CONF_ASSIGNMENTS, DOMAIN


def _allowed_entities(hass: HomeAssistant, request: web.Request) -> list[str] | None:
    entry = hass.data.get(DOMAIN)
    user = request.get("hass_user")
    if entry is None or user is None:
        return None
    return list(entry.options.get(CONF_ASSIGNMENTS, {}).get(user.id, []))


class KidsPanelEntitiesView(HomeAssistantView):
    """List entities assigned to the calling user."""

    url = "/api/kids_panel/entities"
    name = "api:kids_panel:entities"
    requires_auth = True

    async def get(self, request: web.Request) -> web.Response:
        hass: HomeAssistant = request.app["hass"]
        allowed = _allowed_entities(hass, request)
        if allowed is None:
            return self.json_message("Not configured", HTTPStatus.NOT_FOUND)
        result = []
        for entity_id in allowed:
            state = hass.states.get(entity_id)
            if state is None:
                continue
            domain = entity_id.split(".")[0]
            result.append(
                {
                    "entity_id": entity_id,
                    "name": state.name,
                    "domain": domain,
                    "state": state.state,
                    "icon": state.attributes.get("icon"),
                    "attributes": {
                        k: state.attributes.get(k)
                        for k in ("brightness", "current_position", "rgb_color")
                        if k in state.attributes
                    },
                    "services": sorted(ALLOWED_SERVICES.get(domain, set())),
                }
            )
        return self.json(result)


class KidsPanelCallServiceView(HomeAssistantView):
    """Call a whitelisted service on an assigned entity."""

    url = "/api/kids_panel/call_service"
    name = "api:kids_panel:call_service"
    requires_auth = True

    async def post(self, request: web.Request) -> web.Response:
        hass: HomeAssistant = request.app["hass"]
        allowed = _allowed_entities(hass, request)
        if allowed is None:
            return self.json_message("Not configured", HTTPStatus.NOT_FOUND)
        try:
            body: dict[str, Any] = await request.json()
            entity_id = body["entity_id"]
            service = body["service"]
            data = body.get("data") or {}
            if not isinstance(entity_id, str) or not isinstance(service, str):
                raise TypeError
            if not isinstance(data, dict):
                raise TypeError
        except (ValueError, KeyError, TypeError):
            return self.json_message("Bad request", HTTPStatus.BAD_REQUEST)

        if entity_id not in allowed:
            return self.json_message("Forbidden", HTTPStatus.FORBIDDEN)
        domain = entity_id.split(".")[0]
        if service not in ALLOWED_SERVICES.get(domain, set()):
            return self.json_message("Service not allowed", HTTPStatus.FORBIDDEN)

        clean = {k: v for k, v in data.items() if k in ALLOWED_DATA_KEYS}
        await hass.services.async_call(
            domain,
            service,
            {**clean, "entity_id": entity_id},
            blocking=True,
        )
        return self.json({"ok": True})
