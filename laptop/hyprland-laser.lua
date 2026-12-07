-- Pocket Presenter laser: paste into ~/.config/hypr/hyprland.lua.
-- The phone holds Scroll Lock (keycode 78) while LASER is held; these binds tell
-- pocket-laser.py to show the dot on press and hide it on release.
hl.bind("code:78", hl.dsp.exec_cmd("sh -c 'kill -USR1 $(cat $XDG_RUNTIME_DIR/pocket-laser.pid)'"))
hl.bind("code:78", hl.dsp.exec_cmd("sh -c 'kill -USR2 $(cat $XDG_RUNTIME_DIR/pocket-laser.pid)'"), { release = true })
-- And inside hl.on("hyprland.start", function() ... end):
--   hl.exec_cmd("$HOME/Projects/pocket-presenter/laptop/pocket-laser.py")
