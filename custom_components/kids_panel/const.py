"""Constants for Kids Panel."""

DOMAIN = "kids_panel"
CONF_ASSIGNMENTS = "assignments"  # {user_id: [entity_id, ...]}
CONF_NAMES = "names"  # {user_id: {entity_id: custom name}}

# Only these services may be called from the app, per domain.
ALLOWED_SERVICES: dict[str, set[str]] = {
    "light": {"turn_on", "turn_off", "toggle"},
    "switch": {"turn_on", "turn_off", "toggle"},
    "fan": {"turn_on", "turn_off", "toggle"},
    "input_boolean": {"turn_on", "turn_off", "toggle"},
    "cover": {"open_cover", "close_cover", "stop_cover", "set_cover_position", "toggle"},
    "scene": {"turn_on"},
    "script": {"turn_on"},
    "button": {"press"},
    "media_player": {
        "media_play",
        "media_pause",
        "media_play_pause",
        "volume_up",
        "volume_down",
        "turn_on",
        "turn_off",
    },
}

# Service data keys the app may pass through.
ALLOWED_DATA_KEYS = {"brightness_pct", "rgb_color", "color_temp_kelvin", "position"}
