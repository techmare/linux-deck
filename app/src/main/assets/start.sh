#!/data/data/com.termux/files/usr/bin/bash
# Linux Deck - start desktop. Usage: start.sh <gpu: turnip|virgl|software> <desktop: xfce|lxqt>
GPU="${1:-turnip}"
DESKTOP="${2:-$(cat "$HOME/.linuxdeck/desktop" 2>/dev/null || echo xfce)}"
LD_DIR="$HOME/.linuxdeck"
LOG="$LD_DIR/desktop.log"
mkdir -p "$LD_DIR"
exec > "$LOG" 2>&1
echo "Starting $DESKTOP with GPU mode: $GPU ($(date))"

# Clean up any previous session
pkill -f 'com.termux.x11' 2>/dev/null
pkill -f virgl_test_server 2>/dev/null
pkill -f xfce4-session 2>/dev/null
pkill -f lxqt-session 2>/dev/null
sleep 0.5

termux-wake-lock 2>/dev/null
pulseaudio --start --exit-idle-time=-1 --load="module-native-protocol-tcp auth-ip-acl=127.0.0.1 auth-anonymous=1" 2>/dev/null

X_ARGS=(":0" "-ac")
[ "$GPU" = "turnip" ] && X_ARGS+=("-legacy-drawing")
termux-x11 "${X_ARGS[@]}" &
sleep 2

export DISPLAY=:0
export PULSE_SERVER=127.0.0.1
export XDG_RUNTIME_DIR="${TMPDIR:-$PREFIX/tmp}"

case "$GPU" in
  turnip)
    export MESA_LOADER_DRIVER_OVERRIDE=zink
    export GALLIUM_DRIVER=zink
    export VK_ICD_FILENAMES="$PREFIX/share/vulkan/icd.d/freedreno_icd.aarch64.json"
    export TU_DEBUG=noconform
    export ZINK_DESCRIPTORS=lazy
    export MESA_VK_WSI_PRESENT_MODE=immediate
    ;;
  virgl)
    virgl_test_server_android &
    sleep 1
    export GALLIUM_DRIVER=virpipe
    export MESA_GL_VERSION_OVERRIDE=4.0
    ;;
  *)
    export GALLIUM_DRIVER=llvmpipe
    ;;
esac

# Debian apps (proot) talk to the GPU through VirGL, so keep that server up too.
if [ -f "$LD_DIR/debian" ] && [ "$GPU" != "virgl" ]; then
  virgl_test_server_android &
fi

# Save env so the Debian shell / terminals can reuse it
env | grep -E '^(DISPLAY|PULSE_SERVER|MESA_|GALLIUM_|VK_ICD|TU_DEBUG|ZINK_)' | sed 's/^/export /' > "$LD_DIR/env.sh"

if [ "$DESKTOP" = "lxqt" ]; then
  dbus-launch --exit-with-session startlxqt
else
  dbus-launch --exit-with-session startxfce4
fi
