#!/usr/bin/env python3
"""Unit & shell-integration tests for KiteLink decoupled terminal proxy."""

from __future__ import annotations

import importlib.machinery
import importlib.util
import json
import os
import subprocess
import tempfile
import unittest
from pathlib import Path

CTL_PATH = Path(__file__).resolve().parents[1] / "bin" / "kitelink-ctl"


def load_ctl_module():
    loader = importlib.machinery.SourceFileLoader("kitelink_ctl", str(CTL_PATH))
    spec = importlib.util.spec_from_loader(loader.name, loader)
    assert spec is not None
    mod = importlib.util.module_from_spec(spec)
    loader.exec_module(mod)
    return mod


ctl = load_ctl_module()


class TerminalProxyTests(unittest.TestCase):
    def test_should_enable_matrix(self) -> None:
        self.assertFalse(ctl.should_enable_terminal_proxy({"terminalProxyMode": "off", "systemProxy": True}, True))
        self.assertTrue(ctl.should_enable_terminal_proxy({"terminalProxyMode": "follow", "systemProxy": True}, True))
        self.assertFalse(ctl.should_enable_terminal_proxy({"terminalProxyMode": "follow", "systemProxy": False}, True))
        self.assertFalse(ctl.should_enable_terminal_proxy({"terminalProxyMode": "follow", "systemProxy": True}, False))
        self.assertTrue(ctl.should_enable_terminal_proxy({"terminalProxyMode": "on", "systemProxy": False}, True))
        self.assertFalse(ctl.should_enable_terminal_proxy({"terminalProxyMode": "on", "systemProxy": True}, False))
        self.assertFalse(ctl.should_enable_terminal_proxy({"terminalProxyMode": "invalid", "systemProxy": True}, True))

    def test_bypass_merge_and_sanitization(self) -> None:
        merged = ctl.merged_terminal_bypass(
            "127.0.0.1, localhost, <local>, bad\"inject;rm",
            "registry.npmjs.org, localhost, $(whoami)",
        )
        self.assertEqual(merged, "127.0.0.1,localhost,rm,registry.npmjs.org,::1")
        self.assertNotIn('"', merged)
        self.assertNotIn("$(", merged)

    def test_render_proxy_env_all_proxy_default_off(self) -> None:
        txt = ctl.render_proxy_env(
            enabled=True,
            port=7890,
            bypass="127.0.0.1,localhost",
            terminal_bypass="registry.npmjs.org",
            export_all_proxy=False,
            mode="follow",
        )
        self.assertIn('export http_proxy="http://127.0.0.1:7890"', txt)
        self.assertIn("unset all_proxy ALL_PROXY", txt)
        self.assertNotIn("export all_proxy=", txt)
        self.assertIn("registry.npmjs.org", txt)

    def test_render_proxy_env_all_proxy_uses_socks5h(self) -> None:
        txt = ctl.render_proxy_env(
            enabled=True,
            port=7891,
            bypass="127.0.0.1",
            export_all_proxy=True,
            mode="on",
        )
        self.assertIn('export all_proxy="socks5h://127.0.0.1:7891"', txt)
        self.assertIn('export ALL_PROXY="socks5h://127.0.0.1:7891"', txt)

    def test_bash_hook_lifecycle_and_overrides(self) -> None:
        with tempfile.TemporaryDirectory(prefix="kitelink-test space-") as tmp:
            store = ctl.Store(Path(tmp))
            settings = ctl.default_settings()
            settings["systemProxy"] = True
            settings["terminalProxyMode"] = "off"
            settings["terminalBypass"] = "registry.npmjs.org"
            ctl.reconcile_terminal_proxy(store, settings, core_running=True)

            hook = store.shell_hook_file
            self.assertTrue(hook.exists())
            self.assertTrue(store.proxy_env_file.exists())

            # 1) Global OFF -> shell auto stays direct, withproxy injects proxy without polluting shell
            script1 = f"""
set -euo pipefail
source "{hook}"
test -z "${{http_proxy:-}}"
out=$(withproxy env | grep '^http_proxy=' || true)
test "$out" = "http_proxy=http://127.0.0.1:7890"
out_all=$(withproxy env | grep '^all_proxy=' || true)
test -z "$out_all"
out_np=$(withproxy env | grep '^no_proxy=' || true)
echo "$out_np" | grep -q "registry.npmjs.org"
# Current shell remains clean
test -z "${{http_proxy:-}}"

# 2) kp on locks shell ON even though global mode is off
kp on >/dev/null
test "$http_proxy" = "http://127.0.0.1:7890"
__kitelink_sync_proxy
test "$http_proxy" = "http://127.0.0.1:7890"

# 3) noproxy runs single command direct without clearing locked shell
out_direct=$(noproxy env | grep -i '^http_proxy=' || true)
test -z "$out_direct"
test "$http_proxy" = "http://127.0.0.1:7890"

# 4) kp auto returns to global OFF
kp auto >/dev/null
test -z "${{http_proxy:-}}"
"""
            clean_env = {k: v for k, v in os.environ.items() if "proxy" not in k.lower()}
            res = subprocess.run(["bash", "-c", script1], env=clean_env, capture_output=True, text=True)
            self.assertEqual(res.returncode, 0, msg=res.stderr)

            # 5) Now flip global mode to follow -> active ON, verify kp off survives __kitelink_sync_proxy
            settings["terminalProxyMode"] = "follow"
            ctl.reconcile_terminal_proxy(store, settings, core_running=True)
            script2 = f"""
set -euo pipefail
source "{hook}"
test "$http_proxy" = "http://127.0.0.1:7890"
kp off >/dev/null
test -z "${{http_proxy:-}}"
__kitelink_sync_proxy
test -z "${{http_proxy:-}}"
kp status | grep -q "Shell override : off"
"""
            res2 = subprocess.run(["bash", "-c", script2], env=clean_env, capture_output=True, text=True)
            self.assertEqual(res2.returncode, 0, msg=res2.stderr)

    def test_cli_terminal_proxy_and_run_subcommands(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            env = {k: v for k, v in os.environ.items() if "proxy" not in k.lower()}
            env["KITELINK_HOME"] = tmp

            r_set = subprocess.run(
                ["python3", str(CTL_PATH), "terminal-proxy", "on"],
                env=env,
                capture_output=True,
                text=True,
                check=True,
            )
            data = json.loads(r_set.stdout)
            self.assertEqual(data["mode"], "on")

            r_proxy = subprocess.run(
                ["python3", str(CTL_PATH), "run", "--proxy", "--", "sh", "-c", "printf '%s' \"$http_proxy\""],
                env=env,
                capture_output=True,
                text=True,
                check=True,
            )
            self.assertEqual(r_proxy.stdout, "http://127.0.0.1:7890")

            env_with_proxy = dict(env, http_proxy="http://127.0.0.1:7890", HTTPS_PROXY="http://127.0.0.1:7890")
            r_direct = subprocess.run(
                ["python3", str(CTL_PATH), "run", "--direct", "--", "sh", "-c", "printf '%s' \"${http_proxy:-EMPTY}\""],
                env=env_with_proxy,
                capture_output=True,
                text=True,
                check=True,
            )
            self.assertEqual(r_direct.stdout, "EMPTY")


if __name__ == "__main__":
    unittest.main()
