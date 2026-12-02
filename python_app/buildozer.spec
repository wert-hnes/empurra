[app]
title = EMPURRA
package.name = empurra
package.domain = com.empurra
source.dir = .
source.include_exts = py,kv,png,jpg,jpeg,json,emp
version = 0.1.0
requirements = python3==3.12.10,hostpython3==3.12.10,kivy==2.3.2,plyer
orientation = portrait
fullscreen = 0
presplash.color = #090A0E
icon.filename =
android.api = 35
android.minapi = 24
android.ndk = 25b
android.archs = arm64-v8a
android.accept_sdk_license = True
android.private_storage = True
android.allow_backup = False
android.release_artifact = apk
p4a.bootstrap = sdl2
p4a.branch = master

[buildozer]
log_level = 2
warn_on_root = 1
