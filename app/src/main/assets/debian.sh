#!/data/data/com.termux/files/usr/bin/bash
# Linux Deck - open a Debian shell that can show apps on the running desktop
if ! command -v proot-distro >/dev/null; then
  echo "Debian is not installed. Reinstall from Linux Deck with 'Debian' turned on."; exec bash
fi
echo "Debian shell. GUI apps show on the desktop (GPU via VirGL)."
exec proot-distro login debian --shared-tmp -- env DISPLAY=:0 PULSE_SERVER=127.0.0.1 \
  GALLIUM_DRIVER=virpipe MESA_GL_VERSION_OVERRIDE=4.0 bash -l
