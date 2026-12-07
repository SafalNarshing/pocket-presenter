#!/usr/bin/env python3
"""Pocket Presenter laser overlay for Hyprland.

Draws a red laser dot that the phone moves, independent of the real cursor:

* Takes exclusive hold (EVIOCGRAB) of the phone's Bluetooth mouse device, so its
  gyro movement never reaches the system cursor; the touchpad stays yours.
* Shows the dot on SIGUSR1 and hides it on SIGUSR2. Hyprland sends these (via the pid in
  $XDG_RUNTIME_DIR/pocket-laser.pid) when the
  phone presses and releases Scroll Lock (the app holds it while LASER is held).
* The dot appears in the centre of the focused monitor (the presentation screen)
  and is click-through, so it never blocks anything.

When this program is not running, the phone behaves as a normal mouse, which is
what other laptops get.

Needs read access to the phone's mouse: see 70-pocket-presenter.rules.
Usage: pocket-laser.py [device-name]   (default: any input device ending in "Mouse"
whose name starts with POCKET_PHONE, default "Redmi Note 9 Pro Max")
"""
import fcntl, glob, json, os, signal, struct, subprocess, sys

# gtk4-layer-shell must load before libwayland, which Python can't arrange by
# import order, so re-exec once with it preloaded.
_LS = "/usr/lib/libgtk4-layer-shell.so"
if _LS not in os.environ.get("LD_PRELOAD", ""):
    os.environ["LD_PRELOAD"] = (_LS + " " + os.environ.get("LD_PRELOAD", "")).strip()
    os.execv(sys.executable, [sys.executable, *sys.argv])

import gi
gi.require_version("Gdk", "4.0")
gi.require_version("Gtk", "4.0")
gi.require_version("Gtk4LayerShell", "1.0")
from gi.repository import Gdk, GLib, Gtk, Gtk4LayerShell as Layer  # noqa: E402
import cairo  # noqa: E402

PHONE = sys.argv[1] if len(sys.argv) > 1 else os.environ.get("POCKET_PHONE", "Redmi Note 9 Pro Max")
EVIOCGRAB = 0x40044590
EVENT = struct.Struct("llHHi")  # struct input_event on 64-bit
EV_REL, REL_X, REL_Y = 2, 0, 1
PIDFILE = os.path.join(os.environ.get("XDG_RUNTIME_DIR", "/tmp"), "pocket-laser.pid")
DOT = 14          # core radius, px
GLOW = 44         # glow radius, px


def log(*a):
    print("pocket-laser:", *a, flush=True)


class Laser:
    def __init__(self, app):
        self.app = app
        self.fd = None
        self.watch = None
        self.warned = None
        self.x = self.y = 0.0
        self.w = self.h = 1
        self.win = None
        self.area = None

    # ---------------------------------------------------------------- device

    def find_device(self):
        for d in glob.glob("/sys/class/input/event*"):
            try:
                name = open(f"{d}/device/name").read().strip()
            except OSError:
                continue
            if name.startswith(PHONE) and name.endswith("Mouse"):
                return "/dev/input/" + os.path.basename(d), name
        return None, None

    def poll_device(self):
        if self.fd is None:
            path, name = self.find_device()
            if path:
                try:
                    fd = os.open(path, os.O_RDONLY | os.O_NONBLOCK)
                    fcntl.ioctl(fd, EVIOCGRAB, 1)
                except OSError as e:
                    if self.warned != path:
                        log(f"cannot grab {name} ({path}): {e}. Is the udev rule installed?")
                        self.warned = path
                    return True
                self.fd = fd
                self.watch = GLib.unix_fd_add_full(GLib.PRIORITY_HIGH, fd, GLib.IOCondition.IN | GLib.IOCondition.HUP | GLib.IOCondition.ERR, self.on_input)
                log(f"holding {name} ({path}); phone movement now drives the laser only")
        return True  # keep polling: the phone comes and goes

    def drop_device(self):
        if self.watch:
            GLib.source_remove(self.watch)
        if self.fd is not None:
            os.close(self.fd)
        self.fd = self.watch = None
        log("phone disconnected; waiting for it")

    def on_input(self, fd, cond):
        try:
            data = os.read(fd, EVENT.size * 64)
        except BlockingIOError:
            return True
        except OSError:
            self.drop_device()
            return False
        if not data:
            self.drop_device()
            return False
        moved = False
        for off in range(0, len(data) - EVENT.size + 1, EVENT.size):
            _, _, typ, code, val = EVENT.unpack_from(data, off)
            if typ == EV_REL and code == REL_X:
                self.x = min(max(self.x + val, 0), self.w); moved = True
            elif typ == EV_REL and code == REL_Y:
                self.y = min(max(self.y + val, 0), self.h); moved = True
        if moved and self.area and self.win.get_visible():
            self.area.queue_draw()
        return True

    # ---------------------------------------------------------------- overlay

    def focused_monitor(self):
        try:
            mons = json.loads(subprocess.run(["hyprctl", "-j", "monitors"], capture_output=True, text=True).stdout)
            name = next(m["name"] for m in mons if m.get("focused"))
        except Exception:
            name = None
        display = Gdk.Display.get_default()
        monitors = display.get_monitors()
        chosen = None
        for i in range(monitors.get_n_items()):
            m = monitors.get_item(i)
            if chosen is None or m.get_connector() == name:
                chosen = m
        return chosen

    def build(self):
        win = Gtk.Window(application=self.app, decorated=False)
        Layer.init_for_window(win)
        Layer.set_layer(win, Layer.Layer.OVERLAY)
        Layer.set_namespace(win, "pocket-laser")
        Layer.set_keyboard_mode(win, Layer.KeyboardMode.NONE)
        Layer.set_exclusive_zone(win, -1)
        for edge in (Layer.Edge.TOP, Layer.Edge.BOTTOM, Layer.Edge.LEFT, Layer.Edge.RIGHT):
            Layer.set_anchor(win, edge, True)

        css = Gtk.CssProvider()
        css.load_from_string("window, window * { background: transparent; }")
        Gtk.StyleContext.add_provider_for_display(Gdk.Display.get_default(), css, Gtk.STYLE_PROVIDER_PRIORITY_APPLICATION)

        area = Gtk.DrawingArea()
        area.set_draw_func(self.draw)
        win.set_child(area)
        # Click-through: an empty input region means every click goes to the app underneath.
        win.connect("realize", lambda w: w.get_surface().set_input_region(cairo.Region()))
        self.win, self.area = win, area

    def draw(self, area, cr, w, h):
        cr.set_operator(cairo.OPERATOR_SOURCE)
        cr.set_source_rgba(0, 0, 0, 0)
        cr.paint()
        cr.set_operator(cairo.OPERATOR_OVER)
        x, y = self.x, self.y
        glow = cairo.RadialGradient(x, y, DOT * 0.6, x, y, GLOW)
        glow.add_color_stop_rgba(0, 1, 0.16, 0.12, 0.55)
        glow.add_color_stop_rgba(1, 1, 0.16, 0.12, 0)
        cr.set_source(glow); cr.arc(x, y, GLOW, 0, 6.2832); cr.fill()
        core = cairo.RadialGradient(x, y, 0, x, y, DOT)
        core.add_color_stop_rgba(0, 1, 0.85, 0.8, 1)
        core.add_color_stop_rgba(0.45, 1, 0.2, 0.15, 1)
        core.add_color_stop_rgba(1, 0.9, 0.05, 0.05, 1)
        cr.set_source(core); cr.arc(x, y, DOT, 0, 6.2832); cr.fill()

    def show(self):
        mon = self.focused_monitor()
        if mon is None:
            return True
        geo = mon.get_geometry()
        self.w, self.h = geo.width, geo.height
        self.x, self.y = self.w / 2, self.h / 2
        if self.win.get_visible():
            self.win.set_visible(False)
        Layer.set_monitor(self.win, mon)
        self.win.set_visible(True)
        self.area.queue_draw()
        return True

    def hide(self):
        self.win.set_visible(False)
        return True


def main():
    app = Gtk.Application(application_id="dev.pocketpresenter.laser")
    laser = Laser(app)

    def activate(_app):
        app.hold()  # stay alive with no visible window
        laser.build()
        try:
            gi.require_version("GLibUnix", "2.0")
            from gi.repository import GLibUnix
            add_signal = GLibUnix.signal_add
        except (ValueError, ImportError):
            add_signal = GLib.unix_signal_add
        add_signal(GLib.PRIORITY_HIGH, signal.SIGUSR1, laser.show)
        add_signal(GLib.PRIORITY_HIGH, signal.SIGUSR2, laser.hide)
        laser.poll_device()
        GLib.timeout_add_seconds(2, laser.poll_device)
        with open(PIDFILE, "w") as f:
            f.write(str(os.getpid()))
        log(f"ready (pid {os.getpid()}); looking for '{PHONE} … Mouse'")

    app.connect("activate", activate)
    app.run([])


if __name__ == "__main__":
    main()
