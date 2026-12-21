"""Kids Panel: expose a per-user subset of entities to a companion app."""

from __future__ import annotations

from homeassistant.config_entries import ConfigEntry
from homeassistant.core import HomeAssistant

from .const import DOMAIN
from .views import KidsPanelCallServiceView, KidsPanelEntitiesView


async def async_setup_entry(hass: HomeAssistant, entry: ConfigEntry) -> bool:
    """Set up from a config entry."""
    hass.data[DOMAIN] = entry
    if not hass.data.get(f"{DOMAIN}_views"):
        hass.http.register_view(KidsPanelEntitiesView())
        hass.http.register_view(KidsPanelCallServiceView())
        hass.data[f"{DOMAIN}_views"] = True
    return True


async def async_unload_entry(hass: HomeAssistant, entry: ConfigEntry) -> bool:
    """Unload; views stay registered but return 404 without an entry."""
    hass.data.pop(DOMAIN, None)
    return True
