-- Pocket Presenter laser pointer: paste into ~/.config/hypr/hyprland.lua.
-- The phone holds Scroll Lock (keycode 78) while LASER is held; the cursor becomes a
-- red dot until release. Run make-laser-cursor.py once to install the theme.
-- Replace "default 24" with your normal cursor theme and size.
hl.bind("code:78", hl.dsp.exec_cmd("hyprctl setcursor pocket-laser 64"))
hl.bind("code:78", hl.dsp.exec_cmd("hyprctl setcursor default 24"), { release = true })
