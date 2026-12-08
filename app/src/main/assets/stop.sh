#!/data/data/com.termux/files/usr/bin/bash
# Linux Deck - stop everything
pkill -f xfce4-session
pkill -f lxqt-session
pkill -f virgl_test_server
pkill -f 'com.termux.x11'
pulseaudio --kill 2>/dev/null
termux-wake-unlock 2>/dev/null
echo stopped
