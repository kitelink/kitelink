#!/usr/bin/env bash
# Installs KiteLink natively on Omarchy 4.0+ (Quickshell plugin + systemd core + CLI + URL handler).
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
export OMARCHY_PATH="${OMARCHY_PATH:-/usr/share/omarchy}"

BIN_DIR="$HOME/.local/bin"
PLUGIN_DIR="$HOME/.config/omarchy/plugins/kitelink"
SYSTEMD_DIR="$HOME/.config/systemd/user"
DESKTOP_DIR="$HOME/.local/share/applications"
DATA_DIR="${KITELINK_HOME:-$HOME/.local/share/kitelink}"

echo "==> Installing kitelink-ctl and browser proxy helpers to $BIN_DIR"
mkdir -p "$BIN_DIR" "$DATA_DIR/profiles" "$DATA_DIR/overrides" "$DATA_DIR/core" "$DATA_DIR/logs"
install -m 755 "$HERE/bin/kitelink-ctl" "$BIN_DIR/kitelink-ctl"
install -m 755 "$HERE/bin/kitelink-browser-proxy" "$BIN_DIR/kitelink-browser-proxy"
install -m 755 "$HERE/bin/kitelink-setup-browser-proxy" "$BIN_DIR/kitelink-setup-browser-proxy"

echo "==> Installing systemd user units to $SYSTEMD_DIR"
mkdir -p "$SYSTEMD_DIR"
install -m 644 "$HERE/systemd/kitelink-core.service" "$SYSTEMD_DIR/kitelink-core.service"
install -m 644 "$HERE/systemd/kitelink-update.service" "$SYSTEMD_DIR/kitelink-update.service"
install -m 644 "$HERE/systemd/kitelink-update.timer" "$SYSTEMD_DIR/kitelink-update.timer"

echo "==> Installing desktop URL handler (clash://, clashmeta://, kitelink://)"
mkdir -p "$DESKTOP_DIR"
sed "s|@HOME@|$HOME|g" "$HERE/desktop/kitelink.desktop" > "$DESKTOP_DIR/kitelink.desktop"
if command -v xdg-mime >/dev/null 2>&1; then
  xdg-mime default kitelink.desktop x-scheme-handler/clash || true
  xdg-mime default kitelink.desktop x-scheme-handler/clashmeta || true
  xdg-mime default kitelink.desktop x-scheme-handler/kitelink || true
fi
if command -v update-desktop-database >/dev/null 2>&1; then
  update-desktop-database "$DESKTOP_DIR" >/dev/null 2>&1 || true
fi

echo "==> Installing Omarchy 4.0 shell plugin to $PLUGIN_DIR"
rm -rf "$PLUGIN_DIR"
mkdir -p "$PLUGIN_DIR"
# Copy real files (Omarchy plugin validator rejects symlinks)
cp -R "$HERE/plugin/." "$PLUGIN_DIR/"

if command -v omarchy >/dev/null 2>&1; then
  echo "==> Validating Omarchy plugin"
  omarchy plugin validate "$PLUGIN_DIR"
  echo "==> Rescanning, enabling, and reloading Omarchy plugin"
  omarchy-shell shell rescanPlugins >/dev/null 2>&1 || true
  sleep 0.5
  omarchy plugin enable kitelink || true
  omarchy-shell shell reloadPlugins >/dev/null 2>&1 || true
fi

echo "==> Reloading systemd user daemon"
systemctl --user daemon-reload
systemctl --user enable kitelink-update.timer >/dev/null 2>&1 || true
systemctl --user start kitelink-update.timer >/dev/null 2>&1 || true

# If a legacy mihomo.service exists, disable it so kitelink-core.service owns the ports
if systemctl --user list-unit-files mihomo.service >/dev/null 2>&1; then
  echo "==> Transitioning legacy mihomo.service -> kitelink-core.service"
  systemctl --user stop mihomo.service >/dev/null 2>&1 || true
  systemctl --user disable mihomo.service >/dev/null 2>&1 || true
fi

systemctl --user enable kitelink-core.service >/dev/null 2>&1 || true

# Generate shell-hook.sh and reconcile proxy.env with current settings
"$BIN_DIR/kitelink-ctl" shell-init bash >/dev/null 2>&1 || true

# Wire interactive bash/zsh shells to KiteLink's shell hook (kp, noproxy, withproxy)
wire_shell_rc() {
  local rc_file="$1"
  [[ -f "$rc_file" ]] || return 0
  # Migrate legacy inline __kitelink_sync_proxy snippet if present
  if grep -q "# KiteLink automatic terminal proxy sync" "$rc_file"; then
    python3 - "$rc_file" <<'PYEOF'
import pathlib, re, sys
p = pathlib.Path(sys.argv[1])
text = p.read_text(encoding="utf-8")
pattern = re.compile(
    r"\n?# KiteLink automatic terminal proxy sync[^\n]*\n"
    r"__kitelink_sync_proxy\(\) \{.*?\n"
    r"esac\n?",
    re.DOTALL,
)
cleaned = pattern.sub("\n", text)
p.write_text(cleaned.rstrip() + "\n", encoding="utf-8")
PYEOF
  fi
  if ! grep -q "kitelink/shell-hook.sh" "$rc_file"; then
    cat >> "$rc_file" <<'EOF'

# KiteLink terminal proxy integration (kp on|off|auto|status, noproxy, withproxy)
[[ -r "$HOME/.local/share/kitelink/shell-hook.sh" ]] && source "$HOME/.local/share/kitelink/shell-hook.sh"
EOF
  fi
}

wire_shell_rc "$HOME/.bashrc"
wire_shell_rc "$HOME/.zshrc"

echo "==> Done! Start core with: $BIN_DIR/kitelink-ctl core start"
