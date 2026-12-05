import base64, json, sys, uuid

CORNE = {"deviceName": "Corne Keyboard", "deviceBus": 5, "deviceVendor": 0x1D50, "deviceProduct": 0x615E}
# (Android keycode before any remap, Linux scan code). Raw evdev triggers see the Corne's real keys,
# so Cmd (either Meta: home-row mods use the opposite hand's) is distinct from the Alt key.
LMETA, RMETA, LALT, LCTRL, LSHIFT = (117, 125), (118, 126), (57, 56), (113, 29), (59, 42)
RSHIFT = (60, 54)
KEYS = {
    "A": (29, 30), "C": (31, 46), "F": (34, 33), "L": (40, 38), "N": (42, 49), "R": (46, 19), "S": (47, 31),
    "T": (48, 20), "V": (50, 47), "W": (51, 17), "X": (52, 45), "Z": (54, 44), "M": (41, 50),
    "J": (38, 36), "K": (39, 37), "I": (37, 23), "U": (49, 22), "O": (43, 24),
    "Left": (21, 105), "Right": (22, 106), "Up": (19, 103), "Down": (20, 108),
    "Space": (62, 57), "Q": (45, 16), "Grave": (68, 41), "Period": (56, 52), "Tab": (61, 15),
}
CTRL = 0x1000 | 0x2000
ALT = 0x02 | 0x10
HOME, END = 122, 123
USE_ADB = 32
DO_NOT_CONSUME = 1
TERMINALS = {"com.termux": "Termux", "dev.herdr.app": "herdr"}

DESK_SELECT = open(sys.argv[2]).read()
def resize_focused(left, top, right, bottom):
    return ('t=$(dumpsys activity activities 2>/dev/null | sed -n "s/.*topResumedActivity=.* t\\([0-9]*\\)}.*/\\1/p" | head -1); '
            f'[ -n "$t" ] && cmd activity task resize "$t" {left} {top} {right} {bottom}')

FLOAT_CENTERED = resize_focused(592, 231, 2368, 1617)
# Same 14px gutter and 56..1758 usable height (status bar, taskbar) that DeX's own half snaps use.
QUARTERS = {"U": ("top-left", (0, 56, 1473, 900)), "O": ("top-right", (1487, 56, 2960, 900)),
            "M": ("bottom-left", (0, 914, 1473, 1758)), "Period": ("bottom-right", (1487, 914, 2960, 1758))}

def evkey(code, flags=0):
    key_code, scan_code = code
    return {"keyCode": key_code, "scanCode": scan_code, **CORNE, "clickType": 0, "flags": flags, "uid": str(uuid.uuid4())}

def key_event(code, meta=0):
    return {"type": "KEY_EVENT", "data": str(code), "flags": 0, "uid": str(uuid.uuid4()),
            "extras": [{"id": "extra_meta_state", "data": str(meta)}] if meta else []}

def shell(command, description):
    # Runs through Expert mode. `input` injects via InputManager, so Android's Meta→Alt remap can't rewrite it.
    return {"type": "SHELL_COMMAND", "data": base64.b64encode(command.encode()).decode(), "flags": USE_ADB,
            "uid": str(uuid.uuid4()),
            "extras": [{"id": "extra_shell_command_description", "data": description},
                       {"id": "extra_shell_command_timeout", "data": "5000"}]}

def app_constraint(pkg, label, is_not):
    return {"type": "constraint_app_foreground", "isNot": is_not, "uid": str(uuid.uuid4()),
            "extras": [{"id": "extra_package_name", "data": pkg}, {"id": "extra_app_name", "data": label}]}

def keymap(name, modifiers, key, action, exclude_terminals, only_in=None):
    if only_in:
        constraints = [app_constraint(*only_in, False)]
    elif exclude_terminals:
        constraints = [app_constraint(pkg, label, True) for pkg, label in TERMINALS.items()]
    else:
        constraints = []
    return {"id": 0, "name": name, "isEnabled": True, "flags": 0, "uid": str(uuid.uuid4()),
            "trigger": {"keys": [evkey(m, DO_NOT_CONSUME) for m in modifiers] + [evkey(KEYS[key])],
                        "extras": [], "mode": 0, "flags": 0},
            "actionList": [action], "constraintList": constraints, "constraintMode": 1, "constraintGroups": []}

def broadcast(action, description):
    # A broadcast, not an app launch: DeX caps a desktop at 5 open apps and would count ReyCast's trampoline.
    return {"type": "INTENT", "flags": 0, "uid": str(uuid.uuid4()),
            "data": f"#Intent;action=dev.victorstein.reycast.{action};component=dev.victorstein.reycast/.ToggleReceiver;end",
            "extras": [{"id": "extra_intent_target", "data": "BROADCAST_RECEIVER"},
                       {"id": "extra_intent_description", "data": description},
                       {"id": "extra_intent_extras", "data": "[]"}]}

maps = []
for side, cmd in (("L", LMETA), ("R", RMETA)):
    for letter in "ACFLNRSTVWXZ":
        maps.append(keymap(f"Cmd{side}+{letter} -> Ctrl+{letter}", [cmd], letter, key_event(KEYS[letter][0], CTRL), True))
    maps += [
        keymap(f"Cmd{side}+Left -> Home", [cmd], "Left", key_event(HOME), True),
        keymap(f"Cmd{side}+Right -> End", [cmd], "Right", key_event(END), True),
        keymap(f"Cmd{side}+Up -> Ctrl+Home", [cmd], "Up", key_event(HOME, CTRL), True),
        keymap(f"Cmd{side}+Down -> Ctrl+End", [cmd], "Down", key_event(END, CTRL), True),
        keymap(f"Cmd{side}+M -> minimize", [cmd], "M", shell("input keycombination 117 69", "Minimize window"), False),
        # DeX still closes the focused window on Alt+F4; unlike force-stop, the app keeps its notifications.
        keymap(f"Cmd{side}+Q -> close window", [cmd], "Q", shell("input keycombination 57 134", "Close window"), False),
        keymap(f"Cmd{side}+Space -> ReyCast", [cmd], "Space", broadcast("TOGGLE", "Toggle ReyCast"), False),
        # ReyCast's own switcher: Samsung's Cmd+Tab switcher stops drawing now and then (One UI 8).
        keymap(f"Cmd{side}+Tab -> ReyCast switcher", [cmd], "Tab", broadcast("SWITCH", "ReyCast switcher"), False),
        # The Corne's home-row Shift is Left Shift on F and Right Shift on J, and either may go down before
        # or after Cmd: Key Mapper matches modifiers in order, so every side and order gets its own map.
        *[keymap(f"Cmd{side}+{shift_name}+Tab -> ReyCast switcher back", modifiers, "Tab",
                 broadcast("SWITCH_BACK", "ReyCast switcher back"), False)
          for shift_name, shift in (("LShift", LSHIFT), ("RShift", RSHIFT))
          for modifiers in ([cmd, shift], [shift, cmd])],
    ]
maps += [
    keymap("Alt+Left -> word left", [LALT], "Left", key_event(21, CTRL), True),
    keymap("Alt+Right -> word right", [LALT], "Right", key_event(22, CTRL), True),
    keymap("Alt+J -> snap left", [LALT], "J", shell("input keycombination 117 71", "Snap window left"), False),
    keymap("Alt+L -> snap right", [LALT], "L", shell("input keycombination 117 72", "Snap window right"), False),
    keymap("Alt+I -> maximize", [LALT], "I", shell("input keycombination 117 70", "Maximize window"), False),
    keymap("Alt+K -> float window centered", [LALT], "K", shell(FLOAT_CENTERED, "Float focused window, centered"), False),
    *[keymap(f"Alt+{key} -> snap {name}", [LALT], key, shell(resize_focused(*bounds), f"Snap window {name}"), False)
      for key, (name, bounds) in QUARTERS.items()],
    # The Corne's NVIM-layer f key: ZMK LA(TILDE) sends Shift, Alt and Grave in one HID report.
    keymap("Alt+Shift+` -> ReyCast hints", [LSHIFT, LALT], "Grave", broadcast("HINTS", "ReyCast hints"), False),
    # The NVIM-layer g key: ZMK LC(TILDE) sends Ctrl, Shift and Grave in one HID report (modifier bits in usage order).
    keymap("Ctrl+Shift+` -> ReyCast scroll", [LCTRL, LSHIFT], "Grave", broadcast("SCROLL", "ReyCast scroll"), False),
]
for letter, direction in (("J", "prev"), ("L", "next")):
    command = f"DIR={direction}\n{DESK_SELECT}[ -n \"$t\" ] && dumpsys activity service SystemUIService WMShell desktopmode activateDesk \"$t\"\n"
    maps.append(keymap(f"Alt+Ctrl+{letter} -> {direction} desktop", [LALT, LCTRL], letter,
                       shell(command, f"Switch to {direction} desktop"), False))

# Termux's new session is Ctrl+Alt+C and its properties can't bind Alt/Cmd keys, so Cmd+N is mapped here.
# A KEY_EVENT's meta state is dropped on the evdev clone (Termux got Alt+C), so inject the combo via InputManager.
for side, cmd in (("L", LMETA), ("R", RMETA)):
    maps.append(keymap(f"Cmd{side}+N -> Termux new session", [cmd], "N",
                       shell("input keycombination 113 57 31", "Termux new session"), False,
                       only_in=("com.termux", "Termux")))

# Termux can't encode Ctrl+. (it sends a bare "."), so send Ctrl+F12, which nvim maps to the same vertical split.
maps.append(keymap("Ctrl+. -> Ctrl+F12 (nvim vertical split)", [LCTRL], "Period",
                   shell("input keycombination 113 142", "Ctrl+F12"), False, only_in=("com.termux", "Termux")))

# Same trigger is fine when the app constraints differ (Cmd+N is Ctrl+N outside terminals, new session in Termux).
triggers = [(tuple(k["scanCode"] for k in m["trigger"]["keys"]),
             tuple((c["isNot"], c["extras"][0]["data"]) for c in m["constraintList"])) for m in maps]
assert len(set(triggers)) == len(triggers), "duplicate trigger"
json.dump({"keymap_db_version": 25, "keymap_list": maps}, open(sys.argv[1], "w"), indent=1)
print(len(maps), "key maps")
