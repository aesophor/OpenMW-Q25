<div align="center">

# OpenMW-Q25

**Morrowind on the Zinwa Q25: OpenMW 0.51 for Android, tuned for a 720×720 screen, a keyboard and a trackpad**

[Download the latest APK](https://github.com/aesophor/OpenMW-Q25/releases/latest)

<img width="600" alt="Caldera on the Q25" src="images/q25-gameplay.png" />

</div>

A fork of [Andiweli/OpenMW-Android](https://github.com/Andiweli/OpenMW-Android), currently based on 0.51.0-24. It has everything upstream has, plus the changes below.

## What's different

**Keyboard and trackpad**
- Swipe the trackpad to look around.
- Use the arrow keys and Enter in all controller menus, including dialogue and inventory.
- Press X to delete a save in the load dialog.

**Small-screen UI**
- Barter, container and companion menus show one full-screen window at a time; L2/R2 switches.
- Dialogs stay clear of the button hints, and effect icons wrap instead of covering the stat bars.
- Book and scroll text can be enlarged up to 200%.

**Launcher**
- Redesigned for the square screen.
- Finds mods in a `Mods` folder next to `Data Files`.

**Engine**
- Fixes a crash and missing NPCs when loading a save from a running game.
- New Lua calls for mods: `self:enableHeadTracking(bool)` and `animation.setHolsteredShieldOffset(self, vector3)`.

| Launcher | Settings |
|---|---|
| <img width="360" alt="Launcher home screen" src="images/q25-launcher.png" /> | <img width="360" alt="Controls settings" src="images/q25-controls.png" /> |

## Install

You need your own copy of Morrowind; no game files are included.

1. Install the APK from [Releases](https://github.com/aesophor/OpenMW-Q25/releases/latest). It can sit next to the upstream app.
2. Copy your Morrowind folder (the one containing `Data Files`) to the device.
3. Open OpenMW, tap **Choose folder**, select it, then tap **Play**.

Mods go in `Morrowind/Mods/<mod name>/`. Turn them on in the launcher.

## Credits

Built on the work of [Andiweli](https://github.com/Andiweli/OpenMW-Android), [CaveBros](https://gitlab.com/cavebros/openmw-android), [OpenMW](https://github.com/OpenMW/openmw) and [OMWFX Shaders](https://gitlab.com/vtastek/omwfx-shaders). To support the Android port, [donate to Andiweli](https://paypal.me/andiweli).

Licensed under [GPLv3](LICENSE). Not affiliated with Bethesda Softworks.
