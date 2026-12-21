"""HTTP API for the companion app."""

from __future__ import annotations

from http import HTTPStatus
from typing import Any

from aiohttp import web
from homeassistant.components.http import HomeAssistantView
from homeassistant.components.cover import CoverEntityFeature
from homeassistant.core import HomeAssistant, State

from .const import ALLOWED_DATA_KEYS, ALLOWED_SERVICES, CONF_ASSIGNMENTS, CONF_NAMES, DOMAIN


def _allowed_entities(hass: HomeAssistant, request: web.Request) -> list[str] | None:
    entry = hass.data.get(DOMAIN)
    user = request.get("hass_user")
    if entry is None or user is None:
        return None
    return list(entry.options.get(CONF_ASSIGNMENTS, {}).get(user.id, []))


def _describe(
    entity_id: str, domain: str, state: State, custom_name: str | None = None
) -> dict[str, Any]:
    attrs = state.attributes
    info: dict[str, Any] = {
        "entity_id": entity_id,
        "name": custom_name or state.name,
        "domain": domain,
        "state": state.state,
        "services": sorted(ALLOWED_SERVICES.get(domain, set())),
    }
    if domain == "light":
        modes = set(attrs.get("supported_color_modes") or [])
        brightness = attrs.get("brightness")
        info.update(
            can_dim=bool(modes - {"onoff"}),
            can_color=bool(modes & {"hs", "xy", "rgb", "rgbw", "rgbww"}),
            can_temp="color_temp" in modes,
            brightness_pct=round(brightness * 100 / 255) if brightness else None,
            rgb_color=attrs.get("rgb_color"),
            color_temp_kelvin=attrs.get("color_temp_kelvin"),
        )
    elif domain == "cover":
        features = attrs.get("supported_features", 0)
        info.update(
            position=attrs.get("current_position"),
            can_position=bool(features & CoverEntityFeature.SET_POSITION),
            can_stop=bool(features & CoverEntityFeature.STOP),
        )
    return info


def _is_int(v: Any, lo: int, hi: int) -> bool:
    return isinstance(v, int) and not isinstance(v, bool) and lo <= v <= hi


def _valid_data(data: dict[str, Any]) -> bool:
    ranges = {"brightness_pct": (0, 100), "position": (0, 100), "color_temp_kelvin": (1000, 10000)}
    for key, (lo, hi) in ranges.items():
        if key in data and not _is_int(data[key], lo, hi):
            return False
    rgb = data.get("rgb_color")
    if "rgb_color" in data and not (
        isinstance(rgb, list) and len(rgb) == 3 and all(_is_int(c, 0, 255) for c in rgb)
    ):
        return False
    return True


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
        names = hass.data[DOMAIN].options.get(CONF_NAMES, {}).get(request["hass_user"].id, {})
        result = []
        for entity_id in allowed:
            state = hass.states.get(entity_id)
            if state is None:
                continue
            domain = entity_id.split(".")[0]
            result.append(_describe(entity_id, domain, state, names.get(entity_id)))
        user = request["hass_user"]
        return self.json(
            {"user": {"id": user.id, "name": user.name}, "entities": result}
        )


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
        if not _valid_data(clean):
            return self.json_message("Invalid data", HTTPStatus.BAD_REQUEST)
        await hass.services.async_call(
            domain,
            service,
            {**clean, "entity_id": entity_id},
            blocking=True,
        )
        return self.json({"ok": True})
