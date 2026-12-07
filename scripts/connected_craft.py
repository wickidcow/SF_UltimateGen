#!/usr/bin/env python3
"""Native handler and guide qualification with a real loopback wire client."""
import argparse
import json
import pathlib
import re
import shutil
import socket
import subprocess
import time
import zipfile

from paper_smoke import CORE_SHA256, CORE_VERSION, EXPECTED_REGISTRATION, digest, download_paper, validate_log

HERE = pathlib.Path(__file__).resolve().parent
SERVER_BUILD = 132
SERVER_SHA = "5ffef465eeeb5f2a3c23a24419d97c51afd7dbb4923ff42df9a3f58bba1ccfba"
RECIPES = {"SFUG_BIOFUEL_PELLET": 1, "SFUG_GLASS_ELECTRICITY_TRANSMITTER": 4}


def require(condition, message):
    if not condition:
        raise RuntimeError(message)


def validate_connected_logs(server, client):
    validate_log(server, core_version=CORE_VERSION)
    for marker in ("SFUG_CONNECTED_CRAFT PASS", "SFUG_CONNECTED_CRYSTAL PASS",
                   "SFUG_CONNECTED_REACTOR_MENU PASS", "SFUG_CONNECTED_JOIN ", "SFUG_CONNECTED_QUIT "):
        require(server.count(marker) == 1, "Missing or duplicate player result: " + marker)
    for item, amount in RECIPES.items():
        for marker in (f"SFUG_CONNECTED_GUIDE {item} PASS", f"SFUG_CONNECTED_RECIPE {item} amount={amount} PASS"):
            require(server.count(marker) == 1, "Missing native player result: " + marker)
    require(client.count("SFUG_WIRE_LOGIN 1.21.11") == 1 and client.count("SFUG_WIRE_QUIT") == 1,
            "Missing real wire lifecycle")
    require(not re.search(r"SFUG_CONNECTED_CRAFT FAIL|Could not pass event|NoSuchMethodError|"
                          r"AbstractMethodError|NoClassDefFoundError|generated an exception", server)
            and "SFUG_WIRE_FAIL" not in client, "Connected player runtime error")


def verify_connected_receipt(root, source, addon_sha, probe_sha):
    result = json.loads((root / "connected-receipt.json").read_text())
    expected = {"status": "PASS", "source_commit": source, "addon_sha256": addon_sha,
                "probe_sha256": probe_sha, "core_sha256": CORE_SHA256, "server_sha256": SERVER_SHA,
                "server_build": SERVER_BUILD, "recipes": RECIPES, "wire": "1.21.11",
                "client_version": "1.68.0", "crystal_listener_verified": True,
                "reactor_menu_verified": True}
    for key, value in expected.items():
        require(result.get(key) == value, "Connected receipt mismatch: " + key)
    require(result.get("client_lock_sha256") == digest(HERE / "connected-client" / "package-lock.json"),
            "Client lock mismatch")
    for name in ("server", "client"):
        require(result.get(name + "_log_sha256") == digest(root / (name + ".console.log")),
                "Connected console digest mismatch: " + name)
    validate_connected_logs((root / "server.console.log").read_text(errors="replace"),
                            (root / "client.console.log").read_text(errors="replace"))
    return result


def wait_for(process, path, marker, timeout):
    end = time.monotonic() + timeout
    while time.monotonic() < end:
        text = path.read_text(errors="replace") if path.exists() else ""
        require("SFUG_CONNECTED_CRAFT FAIL" not in text and "SFUG_WIRE_FAIL" not in text,
                "Native connected fixture failed")
        if marker in text:
            return
        require(process.poll() is None, "Process exited before " + marker)
        time.sleep(0.5)
    raise RuntimeError("Timed out waiting for " + marker)


def terminate(process):
    if process is None or process.poll() is not None:
        return
    process.terminate()
    try:
        process.wait(timeout=15)
    except subprocess.TimeoutExpired:
        process.kill()
        process.wait()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ("core", "addon", "probe", "work"):
        parser.add_argument("--" + key, required=True, type=pathlib.Path)
    parser.add_argument("--source", required=True)
    parser.add_argument("--addon-sha", required=True)
    args = parser.parse_args()
    require(re.fullmatch(r"[0-9a-f]{40}", args.source), "Invalid source SHA")
    require(digest(args.core) == CORE_SHA256 and digest(args.addon) == args.addon_sha,
            "Unexpected core or addon digest")
    require(not args.work.exists(), "Refusing to reuse server state")
    require(all(zipfile.is_zipfile(p) for p in (args.core, args.addon, args.probe)), "Invalid input JAR")
    directory = args.work.resolve()
    plugins = directory / "plugins"
    plugins.mkdir(parents=True)
    for src, name in ((args.core, "Slimefun-Legacy.jar"), (args.addon, "UltimateGenerators.jar"),
                      (args.probe, "UltimateGeneratorsRuntimeProbe.jar")):
        shutil.copyfile(src, plugins / name)
    (plugins / "bStats").mkdir()
    (plugins / "bStats" / "config.yml").write_text("enabled: false\n")
    (directory / "eula.txt").write_text("eula=true\n")
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    (directory / "server.properties").write_text(
        f"server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\n"
        "enforce-secure-profile=false\nlevel-name=smoke-world\nlevel-type=minecraft:flat\n"
        "generate-structures=false\nmax-players=1\nspawn-protection=0\nview-distance=2\n"
        "simulation-distance=2\npause-when-empty-seconds=-1\nenable-query=false\nenable-rcon=false\n")
    server_identity = download_paper(directory, "1.21.11", SERVER_BUILD)
    require(server_identity["server_sha256"] == SERVER_SHA, "Reviewed baseline server digest mismatch")
    server_log = directory / "server.console.log"
    client_log = directory / "client.console.log"
    server = client = None
    with server_log.open("wb") as sout, client_log.open("wb") as cout:
        try:
            server = subprocess.Popen(["java", "-Dsfug.connected.craft.probe=true", "-Xms512M",
                "-Xmx2G", "-jar", "paper.jar", "--nogui"], cwd=directory,
                stdin=subprocess.PIPE, stdout=sout, stderr=subprocess.STDOUT)
            wait_for(server, server_log, "Done (", 360)
            client = subprocess.Popen(["node", str(HERE / "connected-client" / "client.js"), str(port)],
                cwd=HERE / "connected-client", stdin=subprocess.PIPE, stdout=cout, stderr=subprocess.STDOUT)
            wait_for(client, client_log, "SFUG_WIRE_LOGIN 1.21.11", 60)
            wait_for(server, server_log, "SFUG_CONNECTED_CRAFT PASS", 90)
            client.stdin.write(b"quit\n")
            client.stdin.flush()
            require(client.wait(timeout=30) == 0, "Wire client failed")
            wait_for(server, server_log, "SFUG_CONNECTED_QUIT ", 30)
            server.stdin.write(b"stop\n")
            server.stdin.flush()
            require(server.wait(timeout=90) == 0, "Native server did not stop cleanly")
        finally:
            terminate(client)
            terminate(server)
            for process in (client, server):
                if process is not None and process.stdin is not None:
                    process.stdin.close()
    validate_connected_logs(server_log.read_text(errors="replace"), client_log.read_text(errors="replace"))
    require((directory / "data-storage" / "Slimefun" / ".clean-shutdown").read_text() ==
            "Slimefun Legacy clean shutdown\n", "Connected fixture storage shutdown unclean")
    for src, name in ((args.core, "Slimefun-Legacy.jar"), (args.addon, "UltimateGenerators.jar"),
                      (args.probe, "UltimateGeneratorsRuntimeProbe.jar")):
        require(digest(src) == digest(plugins / name), "Installed input changed: " + name)
    result = {"status": "PASS", "source_commit": args.source, "addon_sha256": args.addon_sha,
              "probe_sha256": digest(args.probe), "core_sha256": CORE_SHA256, "server_sha256": SERVER_SHA,
              "server_build": SERVER_BUILD, "recipes": RECIPES, "wire": "1.21.11",
              "client_version": "1.68.0", "crystal_listener_verified": True,
              "reactor_menu_verified": True,
              "client_lock_sha256": digest(HERE / "connected-client" / "package-lock.json"),
              "server_log_sha256": digest(server_log), "client_log_sha256": digest(client_log),
              "scope": "Connected player, native server-invoked recipe display and craft events, synthetic crystal interaction events through the actual addon listener, and server-invoked reactor menu handlers with real permission controls; no packet-level click or third-party protection certification."}
    (directory / "connected-receipt.json").write_text(json.dumps(result, indent=2) + "\n")
    verify_connected_receipt(directory, args.source, args.addon_sha, digest(args.probe))
    print("PASS: real connected-player guide and native crafting")


if __name__ == "__main__":
    main()
