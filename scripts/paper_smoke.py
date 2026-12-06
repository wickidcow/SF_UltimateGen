#!/usr/bin/env python3
"""Boot a disposable, localhost-bound Paper-family server twice and retain evidence."""
import argparse
import hashlib
import json
import pathlib
import re
import shutil
import subprocess
import time
import urllib.request
import zipfile

USER_AGENT = "UltimateGenerators-CI/0.1 (https://github.com/wickidcow/SF_UltimateGen)"
CORE_SHA256 = "1be90c31dd69f42c3508e81b5575d38c57cdc12a9aa03923cf4d6774d1dc5f73"
EXPECTED_REGISTRATION = "Catalogue registration: 48/48 registered; 48/48 enabled"


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def fetch(url):
    if not url.startswith("https://"):
        raise RuntimeError("Refusing a non-HTTPS runtime download")
    return urllib.request.urlopen(
        urllib.request.Request(url, headers={"User-Agent": USER_AGENT}), timeout=120
    )


def choose_build(payload, pin=None):
    if not isinstance(payload, list):
        raise RuntimeError("Paper build manifest is not a list")
    stable = [row for row in payload if row.get("channel") == "STABLE"]
    if pin is not None:
        stable = [row for row in stable if int(row["id"]) == pin]
    if not stable:
        raise RuntimeError("No matching stable Paper server build")
    return max(stable, key=lambda row: int(row["id"]))


def download_paper(directory, version, pin):
    with fetch(f"https://fill.papermc.io/v3/projects/paper/versions/{version}/builds") as response:
        build = choose_build(json.load(response), pin)
    artifact = build["downloads"]["server:default"]
    expected = artifact["checksums"]["sha256"].lower()
    if re.fullmatch(r"[0-9a-f]{64}", expected) is None:
        raise RuntimeError("Missing or malformed official Paper SHA-256")
    target = directory / "paper.jar"
    with fetch(artifact["url"]) as source, target.open("wb") as output:
        shutil.copyfileobj(source, output)
    actual = digest(target)
    if actual != expected or not zipfile.is_zipfile(target):
        raise RuntimeError("Paper download checksum or JAR validation failed")
    return {"software": "paper", "minecraft": version, "server_build": build["id"],
            "upstream_checksum_algorithm": "sha256", "upstream_checksum": expected,
            "server_sha256": actual, "server_url": artifact["url"], "channel": "stable"}


def purpur_checksum(metadata, version, pin):
    # Purpur's official version/build endpoint publishes a build-specific MD5.
    # Prefer a published SHA-256 if available; record both the upstream checksum
    # and our own SHA-256 receipt. Never silently accept an unpinned latest build.
    if not isinstance(metadata, dict) or str(metadata.get("build")) != str(pin):
        raise RuntimeError("Purpur metadata does not identify the pinned build")
    if str(metadata.get("version")) != version:
        raise RuntimeError("Purpur metadata does not identify the requested version")
    if str(metadata.get("result", "")).upper() != "SUCCESS":
        raise RuntimeError("Purpur pinned build is not reported successful")
    sha256 = metadata.get("sha256")
    if sha256 is not None:
        if not isinstance(sha256, str) or re.fullmatch(r"[0-9a-fA-F]{64}", sha256) is None:
            raise RuntimeError("Invalid official Purpur SHA-256")
        return "sha256", sha256.lower()
    md5 = metadata.get("md5")
    if not isinstance(md5, str) or re.fullmatch(r"[0-9a-fA-F]{32}", md5) is None:
        raise RuntimeError("Missing or malformed official Purpur checksum")
    return "md5", md5.lower()


def download_purpur(directory, version, pin):
    if version != "26.3" or pin is None or pin <= 0:
        raise RuntimeError("Purpur runtime requires an explicit reviewed 26.3 build pin")
    base = f"https://api.purpurmc.org/v2/purpur/{version}/{pin}"
    with fetch(base) as response:
        metadata = json.load(response)
    algorithm, expected = purpur_checksum(metadata, version, pin)
    target = directory / "paper.jar"
    with fetch(base + "/download") as source, target.open("wb") as output:
        shutil.copyfileobj(source, output)
    with target.open("rb") as stream:
        actual = hashlib.file_digest(stream, algorithm).hexdigest()
    if actual != expected or not zipfile.is_zipfile(target):
        raise RuntimeError("Purpur official checksum or JAR validation failed")
    return {"software": "purpur", "minecraft": version, "server_build": pin,
            "upstream_checksum_algorithm": algorithm, "upstream_checksum": expected,
            "server_sha256": digest(target), "server_url": base + "/download",
            "channel": "pinned-experimental"}


def read_log(path):
    return path.read_text(encoding="utf-8", errors="replace")


def validate_log(log, phase=None, software=None):
    for expected in ("Done (", "Enabling Slimefun v4.1.83", "Enabling UltimateGenerators v",
                     EXPECTED_REGISTRATION, "Creative Endless Generator production: disabled",
                     "Disabling UltimateGenerators v", "Disabling Slimefun v"):
        if expected not in log:
            raise RuntimeError("Missing runtime marker: " + expected)
    if phase is not None and f"SFUG_NATIVE_PROBE {phase} PASS" not in log:
        raise RuntimeError("Missing native gameplay result: " + phase)
    if phase == "first" and "SFUG_NETWORK_PROBE PASS" not in log:
        raise RuntimeError("Missing native network conservation result")
    if phase is not None and software is not None and f"SFUG_PLATFORM_PROBE {software} PASS" not in log:
        raise RuntimeError("Missing expected runtime platform result: " + software)
    forbidden = (
        r"Error occurred while enabling (?:Slimefun|UltimateGenerators)",
        r"Could not load .*?(?:Slimefun|UltimateGenerators)",
        r"\[UltimateGenerators\].*?(?:Registering .* has failed|Missing or foreign item registration)",
        r"/ERROR\].*?\[UltimateGenerators\]",
        r"Exception in server tick loop",
        r"SFUG_NATIVE_PROBE (?:first|restart) FAIL",
    )
    for pattern in forbidden:
        if re.search(pattern, log):
            raise RuntimeError("Runtime failure marker: " + pattern)


def boot(directory, label, software):
    log = directory / f"{label}.console.log"
    with log.open("wb") as stream:
        process = subprocess.Popen(
            ["java", "-Dsfug.runtime.probe=true", f"-Dsfug.runtime.platform={software}", "-Xms512M", "-Xmx2G", "-jar", "paper.jar", "--nogui"],
            cwd=directory, stdin=subprocess.PIPE, stdout=stream, stderr=subprocess.STDOUT,
        )
        try:
            deadline = time.monotonic() + 360
            while True:
                content = read_log(log)
                if "Done (" in content:
                    break
                if process.poll() is not None or time.monotonic() >= deadline:
                    raise RuntimeError(f"{label}: server did not reach Done")
                if re.search(r"Error occurred while enabling (?:Slimefun|UltimateGenerators)", content):
                    raise RuntimeError(f"{label}: plugin enable failure")
                time.sleep(2)
            process.stdin.write(f"sfugprobe {label}\n".encode("ascii"))
            process.stdin.flush()
            probe_deadline = time.monotonic() + 120
            while True:
                content = read_log(log)
                if f"SFUG_NATIVE_PROBE {label} FAIL" in content:
                    raise RuntimeError(f"{label}: native gameplay probe failed")
                if f"SFUG_NATIVE_PROBE {label} PASS" in content:
                    break
                if process.poll() is not None or time.monotonic() >= probe_deadline:
                    raise RuntimeError(f"{label}: native gameplay result missing")
                time.sleep(1)
            process.stdin.write(b"stop\n")
            process.stdin.flush()
            if process.wait(timeout=90) != 0:
                raise RuntimeError(f"{label}: nonzero process exit")
        finally:
            if process.poll() is None:
                process.terminate()
                try:
                    process.wait(timeout=10)
                except subprocess.TimeoutExpired:
                    process.kill()
                    process.wait()
            process.stdin.close()
    validate_log(read_log(log), label, software)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--minecraft", required=True, choices=("1.21.11", "26.3"))
    parser.add_argument("--software", choices=("paper", "purpur"), default="paper")
    parser.add_argument("--server-build", "--paper-build", dest="server_build", type=int)
    parser.add_argument("--core", type=pathlib.Path, required=True)
    parser.add_argument("--addon", type=pathlib.Path, required=True)
    parser.add_argument("--probe", type=pathlib.Path, required=True)
    parser.add_argument("--work", type=pathlib.Path, required=True)
    args = parser.parse_args()
    if args.work.exists():
        raise RuntimeError("Smoke work directory must be new; refusing to reuse or delete server data")
    if (digest(args.core) != CORE_SHA256 or not zipfile.is_zipfile(args.addon)
            or not zipfile.is_zipfile(args.probe)):
        raise RuntimeError("Unexpected core digest or invalid addon JAR")
    directory = args.work.resolve()
    directory.mkdir(parents=True)
    plugins = directory / "plugins"
    plugins.mkdir()
    shutil.copyfile(args.core, plugins / "Slimefun-Legacy.jar")
    shutil.copyfile(args.addon, plugins / "UltimateGenerators.jar")
    shutil.copyfile(args.probe, plugins / "UltimateGeneratorsRuntimeProbe.jar")
    (plugins / "bStats").mkdir()
    (plugins / "bStats" / "config.yml").write_text("enabled: false\n", encoding="utf-8")
    (directory / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (directory / "server.properties").write_text(
        "server-ip=127.0.0.1\nserver-port=25565\nonline-mode=false\n"
        "level-name=smoke-world\nlevel-type=minecraft:flat\ngenerate-structures=false\n"
        "max-players=1\nspawn-protection=0\nview-distance=2\nsimulation-distance=2\n"
        "pause-when-empty-seconds=-1\nenable-query=false\nenable-rcon=false\n", encoding="utf-8")
    receipt = (download_paper(directory, args.minecraft, args.server_build) if args.software == "paper"
               else download_purpur(directory, args.minecraft, args.server_build))
    receipt.update(core_sha256=digest(args.core), addon_sha256=digest(args.addon),
                   probe_sha256=digest(args.probe))
    (directory / "runtime-receipt.json").write_text(json.dumps(receipt, indent=2) + "\n", encoding="utf-8")
    boot(directory, "first", args.software)
    boot(directory, "restart", args.software)
    (directory / "smoke-result.txt").write_text(
        f"PASS: two {args.software} boots, catalogue registration, native gameplay probes, and clean exit.\n"
        "Scope: registered provider/ticker operations, actual native energy/cargo network routing and clean-restart conservation.\n"
        "Not tested: player placement/crafting, third-party cargo/protection, in-flight persistence, historical migration.\n", encoding="utf-8")
    print((directory / "smoke-result.txt").read_text(), end="")


if __name__ == "__main__":
    main()
