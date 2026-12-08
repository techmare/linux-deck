#!/data/data/com.termux/files/usr/bin/bash
# Linux Deck - GPU test. Prints which renderer each mode gets (headless, no X needed).
echo "== Vulkan devices =="
VK_ICD_FILENAMES="$PREFIX/share/vulkan/icd.d/freedreno_icd.aarch64.json" \
  timeout 15 vulkaninfo --summary 2>&1 | grep -E 'deviceName|driverName|apiVersion' | head -6 \
  || echo "vulkaninfo failed"

echo
echo "== Turnip + Zink (OpenGL) =="
MESA_LOADER_DRIVER_OVERRIDE=zink GALLIUM_DRIVER=zink TU_DEBUG=noconform \
VK_ICD_FILENAMES="$PREFIX/share/vulkan/icd.d/freedreno_icd.aarch64.json" \
EGL_PLATFORM=surfaceless timeout 15 eglinfo -B 2>&1 | grep -iE 'renderer|version string' | head -4 \
  || echo "Zink failed"

echo
echo "== Software =="
GALLIUM_DRIVER=llvmpipe EGL_PLATFORM=surfaceless timeout 15 eglinfo -B 2>&1 | grep -iE 'renderer' | head -2

echo
if [ -f "$HOME/.linuxdeck/failed-packages" ]; then
  echo "== Skipped packages =="; cat "$HOME/.linuxdeck/failed-packages"
fi
