"""Config and options flow: choose which entities each user can see."""

from __future__ import annotations

from typing import Any

import voluptuous as vol
from homeassistant.config_entries import (
    ConfigEntry,
    ConfigFlow,
    ConfigFlowResult,
    OptionsFlow,
)
from homeassistant.core import callback
from homeassistant.helpers import selector

from .const import ALLOWED_SERVICES, CONF_ASSIGNMENTS, CONF_NAMES, DOMAIN


class KidsPanelConfigFlow(ConfigFlow, domain=DOMAIN):
    """Single-instance config flow."""

    VERSION = 1

    async def async_step_user(
        self, user_input: dict[str, Any] | None = None
    ) -> ConfigFlowResult:
        if self._async_current_entries():
            return self.async_abort(reason="single_instance_allowed")
        if user_input is not None:
            return self.async_create_entry(
                title="Kids Panel", data={}, options={CONF_ASSIGNMENTS: {}}
            )
        return self.async_show_form(step_id="user")

    @staticmethod
    @callback
    def async_get_options_flow(config_entry: ConfigEntry) -> OptionsFlow:
        return KidsPanelOptionsFlow()


class KidsPanelOptionsFlow(OptionsFlow):
    """Pick a user, then the entities they may see."""

    def __init__(self) -> None:
        self._user_id: str | None = None
        self._entities: list[str] = []
        self._assignments: dict[str, list[str]] = {}

    async def async_step_init(
        self, user_input: dict[str, Any] | None = None
    ) -> ConfigFlowResult:
        users = [
            u
            for u in await self.hass.auth.async_get_users()
            if u.is_active and not u.system_generated and not u.is_admin
        ]
        if user_input is not None:
            self._user_id = user_input["user"]
            return await self.async_step_entities()
        if not users:
            return self.async_abort(reason="no_users")
        return self.async_show_form(
            step_id="init",
            data_schema=vol.Schema(
                {
                    vol.Required("user"): selector.SelectSelector(
                        selector.SelectSelectorConfig(
                            options=[
                                selector.SelectOptionDict(value=u.id, label=u.name or u.id)
                                for u in users
                            ],
                            mode=selector.SelectSelectorMode.DROPDOWN,
                        )
                    )
                }
            ),
        )

    async def async_step_entities(
        self, user_input: dict[str, Any] | None = None
    ) -> ConfigFlowResult:
        assignments = dict(self.config_entry.options.get(CONF_ASSIGNMENTS, {}))
        if user_input is not None:
            self._entities = user_input["entities"]
            assignments[self._user_id] = self._entities
            self._assignments = assignments
            return await self.async_step_names()
        return self.async_show_form(
            step_id="entities",
            data_schema=vol.Schema(
                {
                    vol.Required(
                        "entities", default=assignments.get(self._user_id, [])
                    ): selector.EntitySelector(
                        selector.EntitySelectorConfig(
                            domain=sorted(ALLOWED_SERVICES), multiple=True
                        )
                    )
                }
            ),
        )

    def _field_key(self, entity_id: str) -> str:
        state = self.hass.states.get(entity_id)
        return f"{state.name if state else entity_id} ({entity_id})"

    async def async_step_names(
        self, user_input: dict[str, Any] | None = None
    ) -> ConfigFlowResult:
        all_names = {
            uid: dict(n) for uid, n in self.config_entry.options.get(CONF_NAMES, {}).items()
        }
        current = all_names.get(self._user_id, {})
        if user_input is not None:
            names = {}
            for entity_id in self._entities:
                value = (user_input.get(self._field_key(entity_id)) or "").strip()
                if value:
                    names[entity_id] = value
            all_names[self._user_id] = names
            return self.async_create_entry(
                data={CONF_ASSIGNMENTS: self._assignments, CONF_NAMES: all_names}
            )
        if not self._entities:
            return await self.async_step_names({})
        schema = {
            vol.Optional(
                self._field_key(e),
                description={"suggested_value": current.get(e, "")},
            ): str
            for e in self._entities
        }
        return self.async_show_form(step_id="names", data_schema=vol.Schema(schema))
