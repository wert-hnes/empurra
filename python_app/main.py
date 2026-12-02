import json
import os
import uuid
from datetime import datetime

from kivy.app import App
from kivy.clock import Clock
from kivy.core.window import Window
from kivy.metrics import dp, sp
from kivy.uix.boxlayout import BoxLayout
from kivy.uix.button import Button
from kivy.uix.label import Label
from kivy.uix.popup import Popup
from kivy.uix.scrollview import ScrollView
from kivy.uix.slider import Slider
from kivy.uix.textinput import TextInput
from kivy.uix.widget import Widget
from kivy.graphics import Color, RoundedRectangle, Line

try:
    from plyer import filechooser
except Exception:
    filechooser = None

BG = (0.035, 0.039, 0.055, 1)
PANEL = (0.075, 0.082, 0.11, 1)
PANEL_2 = (0.105, 0.115, 0.15, 1)
ACCENT = (0.68, 0.48, 1.0, 1)
ACCENT_2 = (0.34, 0.78, 0.76, 1)
TEXT = (0.94, 0.94, 0.98, 1)
MUTED = (0.52, 0.55, 0.64, 1)
TRACK_COLORS = {
    "VIDEO": (0.34, 0.40, 0.65, 1),
    "IMAGE": (0.49, 0.31, 0.68, 1),
    "TEXT": (0.58, 0.31, 0.72, 1),
    "AUDIO": (0.20, 0.49, 0.47, 1),
    "EFFECT": (0.65, 0.40, 0.25, 1),
}


def make_label(text, size=12, color=TEXT, bold=False, **kwargs):
    kwargs.setdefault("halign", "left")
    kwargs.setdefault("valign", "middle")
    return Label(
        text=text, font_size=sp(size), color=color,
        bold=bold, **kwargs
    )


class Surface(BoxLayout):
    def __init__(self, color=PANEL, radius=14, **kwargs):
        super().__init__(**kwargs)
        self._surface_color = color
        self._radius = radius
        with self.canvas.before:
            Color(*color)
            self._rect = RoundedRectangle(pos=self.pos, size=self.size, radius=[dp(radius)])
        self.bind(pos=self._sync, size=self._sync)

    def _sync(self, *_):
        self._rect.pos = self.pos
        self._rect.size = self.size


class ActionButton(Button):
    def __init__(self, text, accent=False, **kwargs):
        super().__init__(text=text, **kwargs)
        self.background_normal = ""
        self.background_down = ""
        self.background_color = ACCENT if accent else PANEL_2
        self.color = (0.06, 0.05, 0.08, 1) if accent else TEXT
        self.bold = True
        self.font_size = sp(11)
        self.size_hint_y = None
        self.height = dp(42)


class ClipBlock(Surface):
    def __init__(self, clip, selected, on_select, **kwargs):
        super().__init__(orientation="vertical", padding=(dp(8), dp(4)), size_hint_y=None,
                         height=dp(43), color=TRACK_COLORS.get(clip["type"], PANEL_2), radius=7, **kwargs)
        self.opacity = 1 if selected else 0.78
        title = os.path.basename(clip.get("name", "Untitled"))
        if len(title) > 22:
            title = title[:19] + "..."
        self.add_widget(make_label(title, 10, TEXT, True))
        self.add_widget(make_label(f'{clip.get("duration", 5):.1f}s  •  {clip.get("speed", 1):.2f}x', 8, (1, 1, 1, .72)))
        self.bind(on_touch_down=lambda obj, touch: on_select() if obj.collide_point(*touch.pos) else None)


class EmpurraApp(App):
    title = "EMPURRA"

    def build(self):
        Window.clearcolor = BG
        self.project = {
            "format": "empurra-project",
            "version": 1,
            "name": "Untitled Project",
            "fps": 30,
            "duration": 30.0,
            "playhead": 0.0,
            "tracks": [
                {"id": str(uuid.uuid4()), "name": "Video 1", "type": "VIDEO", "clips": [], "muted": False, "visible": True},
                {"id": str(uuid.uuid4()), "name": "Audio 1", "type": "AUDIO", "clips": [], "muted": False, "visible": True},
            ],
        }
        self.selected_track = 0
        self.selected_clip = None
        self.playing = False
        self.root_box = BoxLayout(orientation="vertical", padding=dp(12), spacing=dp(9))
        self._build_ui()
        self._refresh_timeline()
        return self.root_box

    def _build_ui(self):
        header = BoxLayout(size_hint_y=None, height=dp(48), spacing=dp(8))
        brand = BoxLayout(orientation="vertical")
        brand.add_widget(make_label("EMPURRA", 21, TEXT, True))
        brand.add_widget(make_label("MOTION STUDIO  /  PYTHON EDITION", 8, MUTED, True))
        header.add_widget(brand)
        header.add_widget(ActionButton("SAVE", on_release=lambda *_: self.save_project(), size_hint_x=None, width=dp(66)))
        header.add_widget(ActionButton("⋯", on_release=lambda *_: self.project_menu(), size_hint_x=None, width=dp(42)))
        self.root_box.add_widget(header)

        self.preview = Surface(orientation="vertical", size_hint_y=0.36, padding=dp(14), spacing=dp(6), color=(0.018, 0.02, 0.03, 1))
        self.preview.add_widget(Widget())
        self.preview_title = make_label("EMPURRA", 26, (0.28, 0.29, 0.36, 1), True, halign="center")
        self.preview.add_widget(self.preview_title)
        self.preview_subtitle = make_label("MOTION • DESIGN • STORY", 9, MUTED, True, halign="center")
        self.preview.add_widget(self.preview_subtitle)
        self.preview.add_widget(Widget())
        self.preview_time = make_label("00:00:00:00", 10, TEXT, True, halign="right")
        self.preview.add_widget(self.preview_time)
        self.root_box.add_widget(self.preview)

        transport = BoxLayout(size_hint_y=None, height=dp(44), spacing=dp(7))
        transport.add_widget(ActionButton("＋ MEDIA", accent=True, on_release=lambda *_: self.import_media()))
        transport.add_widget(ActionButton("＋ TRACK", on_release=lambda *_: self.add_track()))
        self.play_button = ActionButton("▶", on_release=lambda *_: self.toggle_play(), size_hint_x=None, width=dp(48))
        transport.add_widget(self.play_button)
        transport.add_widget(ActionButton("⟲", on_release=lambda *_: self.set_playhead(0), size_hint_x=None, width=dp(46)))
        self.root_box.add_widget(transport)

        ruler = BoxLayout(size_hint_y=None, height=dp(24))
        ruler.add_widget(make_label("TIMELINE", 10, TEXT, True))
        self.time_label = make_label("00:00.00 / 00:30.00", 9, MUTED, True, halign="right")
        ruler.add_widget(self.time_label)
        self.root_box.add_widget(ruler)

        self.seek = Slider(min=0, max=30, value=0, size_hint_y=None, height=dp(22))
        self.seek.bind(value=self._seek_changed)
        self.root_box.add_widget(self.seek)

        self.timeline_scroll = ScrollView(size_hint_y=0.38, do_scroll_x=False)
        self.timeline_content = BoxLayout(orientation="vertical", spacing=dp(7), size_hint_y=None, padding=(0, dp(3)))
        self.timeline_content.bind(minimum_height=self.timeline_content.setter("height"))
        self.timeline_scroll.add_widget(self.timeline_content)
        self.root_box.add_widget(self.timeline_scroll)

        tools = BoxLayout(size_hint_y=None, height=dp(48), spacing=dp(6))
        for label, callback in [
            ("◇ KEYFRAME", self.add_keyframe),
            ("CURVE", self.curve_menu),
            ("SPEED", self.speed_menu),
            ("FX", self.effects_menu),
        ]:
            tools.add_widget(ActionButton(label, on_release=lambda _btn, cb=callback: cb()))
        self.root_box.add_widget(tools)

        footer = BoxLayout(size_hint_y=None, height=dp(24))
        footer.add_widget(make_label("30 FPS  •  PROJECT V1", 8, MUTED, True))
        footer.add_widget(make_label("EXPORT ENGINE IN DEVELOPMENT", 8, ACCENT, True, halign="right"))
        self.root_box.add_widget(footer)

    def _refresh_timeline(self):
        self.timeline_content.clear_widgets()
        for index, track in enumerate(self.project["tracks"]):
            row = Surface(orientation="horizontal", size_hint_y=None, height=dp(66), padding=dp(6), spacing=dp(6),
                          color=PANEL if index == self.selected_track else (0.06, 0.067, 0.09, 1), radius=10)
            info = BoxLayout(orientation="vertical", size_hint_x=None, width=dp(76))
            info.add_widget(make_label(track["name"], 9, ACCENT if index == self.selected_track else TEXT, True))
            info.add_widget(make_label(track["type"], 8, MUTED, True))
            row.add_widget(info)
            clips_box = BoxLayout(orientation="vertical", spacing=dp(3))
            if track["clips"]:
                for clip in track["clips"]:
                    clips_box.add_widget(ClipBlock(
                        clip, clip.get("id") == self.selected_clip,
                        lambda t=index, c=clip["id"]: self.select_clip(t, c)
                    ))
            else:
                empty = Surface(color=PANEL_2, radius=7, padding=dp(5))
                empty.add_widget(make_label("＋  Add media to this track", 9, MUTED))
                clips_box.add_widget(empty)
            row.add_widget(clips_box)
            row.bind(on_touch_down=lambda obj, touch, i=index: self._select_track_touch(obj, touch, i))
            self.timeline_content.add_widget(row)

    def _select_track_touch(self, widget, touch, index):
        if widget.collide_point(*touch.pos):
            self.selected_track = index
            self._refresh_timeline()

    def select_clip(self, track_index, clip_id):
        self.selected_track = track_index
        self.selected_clip = clip_id
        self._refresh_timeline()
        clip = self._get_selected_clip()
        if clip:
            self.preview_title.text = clip.get("name", "Selected media")
            self.preview_subtitle.text = f'{clip["type"]}  •  {clip.get("speed", 1):.2f}x'

    def _get_selected_clip(self):
        for track in self.project["tracks"]:
            for clip in track["clips"]:
                if clip["id"] == self.selected_clip:
                    return clip
        return None

    def add_track(self):
        box = BoxLayout(orientation="vertical", spacing=dp(8), padding=dp(12))
        popup = Popup(title="ADD TRACK", content=box, size_hint=(.86, .48))
        for kind in ("VIDEO", "IMAGE", "TEXT", "AUDIO", "EFFECT"):
            box.add_widget(ActionButton("+  " + kind, on_release=lambda _b, k=kind: self._finish_add_track(popup, k)))
        popup.open()

    def _finish_add_track(self, popup, kind):
        count = sum(1 for t in self.project["tracks"] if t["type"] == kind) + 1
        self.project["tracks"].append({
            "id": str(uuid.uuid4()), "name": f"{kind.title()} {count}", "type": kind,
            "clips": [], "muted": False, "visible": True
        })
        self.selected_track = len(self.project["tracks"]) - 1
        popup.dismiss()
        self._refresh_timeline()

    def import_media(self):
        if filechooser is None:
            self._message("Media picker unavailable", "The Android file picker dependency is not available in this build.")
            return
        try:
            filechooser.open_file(on_selection=self._media_selected, filters=["*.mp4", "*.mov", "*.mkv", "*.webm", "*.jpg", "*.jpeg", "*.png", "*.mp3", "*.wav", "*.m4a"])
        except Exception as exc:
            self._message("Cannot open media picker", str(exc))

    def _media_selected(self, selection):
        if not selection:
            return
        path = selection[0]
        ext = os.path.splitext(path)[1].lower()
        kind = "AUDIO" if ext in (".mp3", ".wav", ".m4a", ".aac", ".ogg") else ("IMAGE" if ext in (".jpg", ".jpeg", ".png", ".webp") else "VIDEO")
        track = self.project["tracks"][self.selected_track]
        if track["type"] not in (kind, "VIDEO") or (kind == "AUDIO" and track["type"] != "AUDIO"):
            self._finish_add_track_no_popup(kind)
            track = self.project["tracks"][self.selected_track]
        clip = {
            "id": str(uuid.uuid4()), "name": os.path.basename(path), "path": path,
            "type": kind, "start": 0.0, "duration": 5.0, "speed": 1.0,
            "keyframes": [], "effects": [], "curve": "BEZIER"
        }
        track["clips"].append(clip)
        self.selected_clip = clip["id"]
        self.preview_title.text = clip["name"]
        self.preview_subtitle.text = f"{kind}  •  imported"
        self._refresh_timeline()

    def _finish_add_track_no_popup(self, kind):
        self.project["tracks"].append({
            "id": str(uuid.uuid4()), "name": f"{kind.title()} {len(self.project['tracks']) + 1}",
            "type": kind, "clips": [], "muted": False, "visible": True
        })
        self.selected_track = len(self.project["tracks"]) - 1

    def add_keyframe(self):
        clip = self._get_selected_clip()
        if not clip:
            self._message("Select a clip", "Choose a clip on the timeline before adding a keyframe.")
            return
        clip["keyframes"].append({"time": round(float(self.seek.value), 3), "value": 1.0, "property": "scale"})
        clip["keyframes"].sort(key=lambda item: item["time"])
        self._refresh_timeline()
        self._message("Keyframe added", f'Scale keyframe created at {self.seek.value:.2f} seconds.')

    def curve_menu(self):
        clip = self._get_selected_clip()
        if not clip:
            self._message("Select a clip", "Choose a clip before changing its interpolation.")
            return
        box = BoxLayout(orientation="vertical", spacing=dp(8), padding=dp(12))
        popup = Popup(title="INTERPOLATION", content=box, size_hint=(.82, .42))
        for curve in ("LINEAR", "EASE IN", "EASE OUT", "EASE IN OUT", "BEZIER"):
            box.add_widget(ActionButton(curve, on_release=lambda _b, c=curve: self._set_curve(popup, c)))
        popup.open()

    def _set_curve(self, popup, curve):
        clip = self._get_selected_clip()
        if clip:
            clip["curve"] = curve
            self._refresh_timeline()
        popup.dismiss()

    def speed_menu(self):
        clip = self._get_selected_clip()
        if not clip:
            self._message("Select a clip", "Choose a clip before changing its speed.")
            return
        content = BoxLayout(orientation="vertical", spacing=dp(10), padding=dp(14))
        value_label = make_label(f'SPEED  {clip.get("speed", 1):.2f}x', 14, ACCENT, True)
        content.add_widget(value_label)
        slider = Slider(min=0.25, max=4, value=clip.get("speed", 1))
        slider.bind(value=lambda _s, value: setattr(value_label, "text", f"SPEED  {value:.2f}x"))
        content.add_widget(slider)
        popup = Popup(title="TIME REMAP • SPEED", content=content, size_hint=(.86, .32))
        content.add_widget(ActionButton("APPLY", accent=True, on_release=lambda *_: self._apply_speed(popup, slider.value)))
        popup.open()

    def _apply_speed(self, popup, speed):
        clip = self._get_selected_clip()
        if clip:
            clip["speed"] = round(float(speed), 2)
            self._refresh_timeline()
        popup.dismiss()

    def effects_menu(self):
        clip = self._get_selected_clip()
        if not clip:
            self._message("Select a clip", "Choose a clip before adding an effect.")
            return
        box = BoxLayout(orientation="vertical", spacing=dp(8), padding=dp(12))
        popup = Popup(title="EFFECT LIBRARY", content=box, size_hint=(.86, .55))
        for effect in ("Glow", "Gaussian Blur", "Color Grade", "Vignette", "Sharpen", "RGB Split", "Time Slice"):
            box.add_widget(ActionButton("+  " + effect, on_release=lambda _b, e=effect: self._add_effect(popup, e)))
        popup.open()

    def _add_effect(self, popup, effect):
        clip = self._get_selected_clip()
        if clip:
            clip["effects"].append({"name": effect, "enabled": True, "intensity": 1.0})
            self._refresh_timeline()
        popup.dismiss()
        self._message("Effect added to stack", f"{effect} is saved in this project's effect stack. GPU rendering is part of a later engine milestone.")

    def toggle_play(self):
        self.playing = not self.playing
        self.play_button.text = "Ⅱ" if self.playing else "▶"
        if self.playing:
            Clock.schedule_interval(self._tick, 1 / 30)
        else:
            Clock.unschedule(self._tick)

    def _tick(self, dt):
        if not self.playing:
            return False
        value = self.seek.value + dt
        if value >= self.project["duration"]:
            value = 0
        self.seek.value = value
        return True

    def _seek_changed(self, _slider, value):
        self.project["playhead"] = float(value)
        self.preview_time.text = self._timecode(value)
        self.time_label.text = f"{value:05.2f}s / {self.project['duration']:05.2f}s"

    def set_playhead(self, value):
        self.seek.value = value

    def _timecode(self, seconds):
        total_frames = int(seconds * self.project["fps"])
        frames = total_frames % self.project["fps"]
        total_seconds = total_frames // self.project["fps"]
        return f"{total_seconds // 3600:02}:{(total_seconds // 60) % 60:02}:{total_seconds % 60:02}:{frames:02}"

    def save_project(self):
        name_box = BoxLayout(orientation="vertical", spacing=dp(8), padding=dp(12))
        name_input = TextInput(text=self.project["name"], multiline=False, size_hint_y=None, height=dp(42))
        name_box.add_widget(name_input)
        popup = Popup(title="SAVE EMPURRA PROJECT", content=name_box, size_hint=(.88, .3))
        name_box.add_widget(ActionButton("SAVE PROJECT", accent=True, on_release=lambda *_: self._save_named_project(popup, name_input.text)))
        popup.open()

    def _save_named_project(self, popup, name):
        self.project["name"] = name.strip() or "Untitled Project"
        self.project["saved_at"] = datetime.utcnow().isoformat() + "Z"
        path = os.path.join(self.user_data_dir, "project.emp")
        try:
            with open(path, "w", encoding="utf-8") as handle:
                json.dump(self.project, handle, ensure_ascii=False, indent=2)
            popup.dismiss()
            self._message("Project saved", f"Saved locally as project.emp\n{path}")
        except Exception as exc:
            self._message("Save failed", str(exc))

    def project_menu(self):
        box = BoxLayout(orientation="vertical", spacing=dp(8), padding=dp(12))
        popup = Popup(title="PROJECT", content=box, size_hint=(.86, .38))
        box.add_widget(ActionButton("SAVE PROJECT", on_release=lambda *_: (popup.dismiss(), self.save_project())))
        box.add_widget(ActionButton("PROJECT INFO", on_release=lambda *_: self._project_info()))
        box.add_widget(ActionButton("CLOSE", on_release=lambda *_: popup.dismiss()))
        popup.open()

    def _project_info(self):
        clips = sum(len(track["clips"]) for track in self.project["tracks"])
        self._message("Project info", f'{self.project["name"]}\n{len(self.project["tracks"])} tracks • {clips} clips • {self.project["fps"]} FPS')

    def _message(self, title, message):
        box = BoxLayout(orientation="vertical", padding=dp(14), spacing=dp(12))
        box.add_widget(make_label(message, 11, TEXT))
        popup = Popup(title=title.upper(), content=box, size_hint=(.88, .34))
        box.add_widget(ActionButton("OK", accent=True, on_release=lambda *_: popup.dismiss()))
        popup.open()


if __name__ == "__main__":
    EmpurraApp().run()
