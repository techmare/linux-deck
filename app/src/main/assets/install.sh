#!/data/data/com.termux/files/usr/bin/bash
# Linux Deck - installer. Runs inside Termux.
# Usage: install.sh <desktop: xfce|lxqt> <debian: 0|1>
DESKTOP="${1:-xfce}"
DEBIAN="${2:-0}"
LD_DIR="$HOME/.linuxdeck"
mkdir -p "$LD_DIR"

say() { printf '\n\033[1;36m==> %s\033[0m\n' "$*"; }
warn() { printf '\033[1;33m[!] %s\033[0m\n' "$*"; }
APT_OPTS=(-y -o Dpkg::Options::=--force-confnew -o Dpkg::Options::=--force-confdef)

# Install packages one by one so one missing package doesn't stop everything.
try_install() {
  for p in "$@"; do
    if ! pkg install "${APT_OPTS[@]}" "$p"; then
      warn "Could not install $p (skipped)"
      echo "$p" >> "$LD_DIR/failed-packages"
    fi
  done
}

rm -f "$LD_DIR/failed-packages" "$LD_DIR/installed"

say "Updating Termux packages"
yes | pkg update "${APT_OPTS[@]}"
yes | pkg upgrade "${APT_OPTS[@]}"

say "Adding X11 and TUR repositories"
pkg install "${APT_OPTS[@]}" x11-repo tur-repo
pkg update "${APT_OPTS[@]}"

say "Installing display server and basics"
try_install termux-x11-nightly dbus pulseaudio xorg-xrandr which procps

say "Installing desktop: $DESKTOP"
if [ "$DESKTOP" = "lxqt" ]; then
  try_install lxqt qterminal
else
  try_install xfce4 xfce4-terminal xfce4-whiskermenu-plugin
fi

say "Installing GPU drivers (Mesa, Turnip, Zink, VirGL)"
try_install mesa mesa-demos vulkan-tools mesa-vulkan-icd-freedreno virglrenderer-android

say "Installing a few apps"
try_install firefox

if [ "$DEBIAN" = "1" ]; then
  say "Installing Debian (proot)"
  try_install proot-distro
  if ! proot-distro list 2>/dev/null | grep -qi 'debian.*installed'; then
    proot-distro install debian || warn "Debian install failed"
  fi
  proot-distro login debian -- bash -c "apt update && DEBIAN_FRONTEND=noninteractive apt install -y mesa-utils sudo" || true
  echo 1 > "$LD_DIR/debian"
fi

echo "$DESKTOP" > "$LD_DIR/desktop"
date > "$LD_DIR/installed"

say "Done!"
if [ -s "$LD_DIR/failed-packages" ]; then
  warn "Some packages were skipped:"; cat "$LD_DIR/failed-packages"
fi
echo "Go back to Linux Deck and tap Start desktop."
