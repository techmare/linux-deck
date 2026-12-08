# Linux Deck

A small personal Android app that sets up and launches a **GPU-accelerated Linux desktop** on the phone — like DroidDeck's Linux side, without the Steam parts.

It drives **Termux** (Linux userland) and **Termux:X11** (display) for you: one tap to install, one tap to start.

## GPU modes
| Mode | What it uses | Best for |
|---|---|---|
| **Turnip** | Mesa Turnip (open Adreno Vulkan) + Zink for OpenGL | Snapdragon / Adreno (OnePlus 13) |
| **VirGL** | Android's own GPU driver through virglrenderer | Any phone (Pixel, Mali, PowerVR) |
| **CPU** | llvmpipe software rendering | Fallback |

**Auto** picks Turnip on Adreno, VirGL on everything else. Use **Test GPU** to see which renderer each mode really gets.

> Adreno 830 support in Termux's Turnip build is still new. If the desktop shows glitches or Test GPU fails for Turnip, switch to VirGL.

## Setup (once)
1. Install **Termux** from GitHub/F-Droid (not Play Store), open it once.
2. Install **Termux:X11** (nightly APK from github.com/termux/termux-x11).
3. Install **LinuxDeck.apk** from the Releases page of this repo.
4. In Linux Deck: tap **Allow**, then **Copy** and paste the command into Termux (this turns on `allow-external-apps`).
5. Tap **Install**, wait for Termux to finish, come back and tap **Start desktop**.

Optional **Debian** (proot) adds full `apt`; open it with **Debian shell** — GUI apps from Debian appear on the same desktop.

## Files
- `app/src/main/assets/*.sh` — the scripts the app runs in Termux (install, start, stop, status, testgpu, debian)
- Runtime files live in `~/.linuxdeck` inside Termux (`desktop.log` has the start log).
