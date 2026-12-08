#!/data/data/com.termux/files/usr/bin/bash
# Linux Deck - report status as key=value lines
LD_DIR="$HOME/.linuxdeck"
[ -f "$LD_DIR/installed" ] && echo "installed=1" || echo "installed=0"
[ -f "$LD_DIR/debian" ] && echo "debian=1" || echo "debian=0"
echo "desktop=$(cat "$LD_DIR/desktop" 2>/dev/null)"
if pgrep -f 'xfce4-session|lxqt-session' >/dev/null 2>&1; then echo "running=1"; else echo "running=0"; fi
[ -f "$PREFIX/share/vulkan/icd.d/freedreno_icd.aarch64.json" ] && echo "turnip=1" || echo "turnip=0"
command -v virgl_test_server_android >/dev/null 2>&1 && echo "virgl=1" || echo "virgl=0"
