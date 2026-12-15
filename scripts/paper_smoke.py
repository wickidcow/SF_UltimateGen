#!/usr/bin/env python3
"""Boot a disposable, localhost-bound Paper-family server twice and retain evidence."""
import argparse
import copy
import hashlib
import json
import pathlib
import re
import shutil
import subprocess
import time
import urllib.error
import urllib.request
import zipfile

from storage_audit import audit_stopped_server, capture_failed_boot

USER_AGENT = "UltimateGenerators-CI/3.0 (https://github.com/wickidcow/SF_UltimateGen)"
CORE_SHA256 = "1be90c31dd69f42c3508e81b5575d38c57cdc12a9aa03923cf4d6774d1dc5f73"
CORE_VERSION = "4.1.83"
LEAF_PIN = 137
LEAF_URL = "https://dl-data.leafmc.one/leaf/26.2/137/leaf-26.2-137.jar"
LEAF_SHA256 = "c8ba76e595a9ae79032bb43d9d08a574940e7f9ef01db93fe3055e205e96e1b1"
FOLIA_PIN = 3
FOLIA_SHA256 = "0c4cc7dd82c40bd1effa8a9c4cacfad55d41b7dc38377900957c961c2952c022"
FOLIA_URL = f"https://fill-data.papermc.io/v1/objects/{FOLIA_SHA256}/folia-26.3-3.jar"
EXPECTED_REGISTRATION = "Catalogue registration: 48/48 registered; 48/48 enabled"


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def fetch(url):
    if not url.startswith("https://"):
        raise RuntimeError("Refusing a non-HTTPS runtime download")
    # Retry transient upstream transport failures; do not retry integrity failures
    # or switch to a different build. HTTPS validation remains enabled.
    for attempt in range(4):
        try:
            return urllib.request.urlopen(
                urllib.request.Request(url, headers={"User-Agent": USER_AGENT}), timeout=120
            )
        except urllib.error.HTTPError as error:
            if error.code not in (408, 429, 500, 502, 503, 504, 520, 521, 522, 523, 524, 530) or attempt == 3:
                raise
            error.close()
            print(f"Transient HTTP {error.code}; retrying verified download endpoint")
        except (urllib.error.URLError, TimeoutError):
            if attempt == 3:
                raise
        time.sleep(2 ** (attempt + 1))
    raise AssertionError("Unreachable fetch retry state")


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


def validate_reviewed_paper(pin):
    # Only the exact independently reviewed integration-candidate launcher.
    # Do not extend choose_build's STABLE selection to arbitrary ALPHA builds.
    expected = "0836f9303b8a4e5b251c6029965f81447105d6123247a9e53ed9c212a47a6bea"
    url = f"https://fill-data.papermc.io/v1/objects/{expected}/paper-26.4-64.jar"
    if not isinstance(pin, dict) or pin != {
        "software": "paper", "minecraft": "26.4", "build": 64,
        "sha256": expected, "size": 55684716, "channel": "ALPHA", "url": url,
        "pin_source": "https://github.com/wickidcow/Slimefun-Legacy/blob/"
                      "d292651344294a522132d04d666e18ca5acb7d5d/"
                      "compatibility/paper-26.4-final-build64.json",
    }:
        raise RuntimeError("Unreviewed experimental Paper launcher pin")


def download_reviewed_paper(directory, pin):
    validate_reviewed_paper(pin)
    target = directory / "paper.jar"
    # Bounded read of the exact launcher: no fallback or unbounded artifact.
    remaining = pin["size"]
    with fetch(pin["url"]) as source, target.open("xb") as output:
        while remaining:
            block = source.read(min(remaining, 1024 * 1024))
            if not block:
                raise RuntimeError("Truncated experimental Paper launcher")
            output.write(block)
            remaining -= len(block)
        if source.read(1):
            raise RuntimeError("Oversized experimental Paper launcher")
    if digest(target) != pin["sha256"] or not zipfile.is_zipfile(target):
        raise RuntimeError("Experimental Paper launcher checksum or JAR validation failed")
    return {"software": "paper", "minecraft": "26.4", "server_build": pin["build"],
            "server_sha256": pin["sha256"], "server_url": pin["url"],
            "upstream_checksum_algorithm": "sha256", "upstream_checksum": pin["sha256"],
            "channel": "ALPHA", "pin_source": pin["pin_source"]}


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


def download_folia(directory, version, pin):
    if version != "26.3" or pin != FOLIA_PIN:
        raise RuntimeError("Folia requires the reviewed 26.3 build 3 pin")
    target = directory / "paper.jar"
    with fetch(FOLIA_URL) as source, target.open("wb") as output:
        shutil.copyfileobj(source, output)
    if digest(target) != FOLIA_SHA256 or not zipfile.is_zipfile(target):
        raise RuntimeError("Pinned Folia SHA-256 or JAR validation failed")
    return {"software": "folia", "minecraft": version, "server_build": pin,
            "server_sha256": FOLIA_SHA256, "server_url": FOLIA_URL,
            "upstream_checksum_algorithm": "sha256", "upstream_checksum": FOLIA_SHA256,
            "channel": "pinned-experimental"}


def choose_leaf_build(payload, version, pin=None):
    if version != "26.2":
        raise RuntimeError("Leaf runtime lane is scoped to 26.2")
    if not isinstance(payload, list) or not payload or any(
            not isinstance(row, dict) or type(row.get("id")) is not int or row["id"] <= 0
            for row in payload):
        raise RuntimeError("Leaf v3 returned an invalid build list")
    ids = [row["id"] for row in payload]
    if len(set(ids)) != len(ids):
        raise RuntimeError("Leaf v3 returned duplicate build IDs")
    candidates = [row for row in payload if pin is None or row["id"] == pin]
    if not candidates:
        raise RuntimeError("Requested Leaf build is unavailable")
    build = max(candidates, key=lambda row: row["id"])
    build_id = build["id"]
    channel = build.get("channel")
    if channel not in ("ALPHA", "BETA", "STABLE", "RECOMMENDED"):
        raise RuntimeError("Leaf v3 returned an unknown channel")
    downloads = build.get("downloads")
    artifact = downloads.get("server:default") if isinstance(downloads, dict) else None
    filename = f"leaf-{version}-{build_id}.jar"
    url = f"https://dl-data.leafmc.one/leaf/{version}/{build_id}/{filename}"
    if not isinstance(artifact, dict) or artifact.get("name") != filename or artifact.get("url") != url:
        raise RuntimeError("Leaf v3 returned an untrusted default server download")
    checksums = artifact.get("checksums")
    expected = checksums.get("sha256") if isinstance(checksums, dict) else None
    if not isinstance(expected, str) or re.fullmatch(r"[0-9a-fA-F]{64}", expected) is None:
        raise RuntimeError("Leaf v3 omitted a valid SHA-256")
    return build_id, channel, url, expected.lower()


def download_leaf(directory, version, pin):
    if version != "26.2" or pin != LEAF_PIN:
        raise RuntimeError("Leaf runtime requires reviewed 26.2 build 137")
    # Exact official binary URL, channel and digest retained from verified
    # runtime receipt 15964286003 (run 47594154524). A transient metadata API
    # outage cannot change the reviewed artifact or force an unnecessary query.
    target = directory / "paper.jar"
    with fetch(LEAF_URL) as source, target.open("wb") as output:
        shutil.copyfileobj(source, output)
    actual = digest(target)
    if actual != LEAF_SHA256 or not zipfile.is_zipfile(target):
        raise RuntimeError("Leaf pinned SHA-256 or JAR validation failed")
    return {"software": "leaf", "minecraft": version, "server_build": LEAF_PIN,
            "server_sha256": actual, "server_url": LEAF_URL, "channel": "ALPHA",
            "upstream_checksum_algorithm": "sha256", "upstream_checksum": LEAF_SHA256,
            "pin_evidence": "47594154524/15964286003"}


def prepare_folia_fixture(source, target):
    # Modify only an isolated install copy, never the distributable artifact.
    # No server override, no disabled protection check, no extra class edits.
    with zipfile.ZipFile(source) as original:
        names = original.namelist()
        if (len(names) != len(set(names)) or original.testzip() is not None
                or any(name.startswith("META-INF/") and name.upper().endswith((".SF", ".RSA", ".DSA", ".EC"))
                       for name in names)):
            raise RuntimeError("Invalid, duplicate or signed source JAR")
        descriptor = original.read("plugin.yml")
        if re.search(rb"(?m)^\s*folia-supported\s*:", descriptor):
            raise RuntimeError("Production artifact unexpectedly declares Folia support")
        revised = descriptor.rstrip(b"\r\n") + b"\nfolia-supported: true\n"
        with zipfile.ZipFile(target, "x") as fixture:
            for info in original.infolist():
                # writestr mutates ZipInfo offsets, CRC and sizes. Never hand it
                # the source archive's live central-directory record.
                payload = revised if info.filename == "plugin.yml" else original.read(info.filename)
                fixture.writestr(copy.copy(info), payload)
        with zipfile.ZipFile(target) as fixture:
            if fixture.namelist() != names or fixture.read("plugin.yml") != revised:
                raise RuntimeError("Folia fixture descriptor or archive layout mismatch")
            if any(original.read(name) != fixture.read(name) for name in names if name != "plugin.yml"):
                raise RuntimeError("Folia fixture changed production payload")
    return digest(target)


def read_log(path):
    return path.read_text(encoding="utf-8", errors="replace")


RUNTIME_PHASES = ("first", "restart", "creative-enabled", "creative-disabled")


def validate_log(log, phase=None, software=None, *, core_version=CORE_VERSION):
    if not isinstance(core_version, str) or re.fullmatch(r"4\.1\.[0-9]+(?:[-+][A-Za-z0-9.-]+)?", core_version) is None:
        raise RuntimeError("Invalid reviewed Legacy descriptor version")
    # Compare the whole logged version, not a substring: 4.1.83 is not 4.1.830.
    for action in ("Enabling", "Disabling"):
        observed = re.findall(r"\b" + action + r" Slimefun v([^\s]+)", log)
        if observed != [core_version]:
            raise RuntimeError(f"Unexpected {action.lower()} core version(s): {observed}; expected {core_version}")
    creative = phase in ("creative-enabled", "creative-disabled")
    creative_state = "enabled" if phase == "creative-enabled" else "disabled"
    for expected in ("Done (", "Enabling UltimateGenerators v",
                     EXPECTED_REGISTRATION, f"Creative Endless Generator production: {creative_state}",
                     "Disabling UltimateGenerators v"):
        if expected not in log:
            raise RuntimeError("Missing runtime marker: " + expected)
    if phase is not None and f"SFUG_NATIVE_PROBE {phase} PASS" not in log:
        raise RuntimeError("Missing native gameplay result: " + phase)
    if creative:
        labels = ("west", "east") if software == "folia" else ("single",)
        for label in labels:
            if f"SFUG_CREATIVE {phase} {label} PASS" not in log:
                raise RuntimeError(f"Missing creative runtime result: {phase}/{label}")
    if phase in ("first", "restart") and software != "folia":
        for category in ("FUEL_CHAIN", "SOLAR_STORAGE", "EXPANDED_FUEL", "MODULAR_CYCLE", "REFINERY_RESTART", "IDLE_FUEL", "EXPANDED_CARGO", "REPLACEMENT"):
            if f"SFUG_{category} {phase} PASS" not in log:
                raise RuntimeError(f"Missing native result: {category}/{phase}")
    if phase == "first" and software != "folia":
        for marker in ("SFUG_NETWORK_PROBE PASS", "SFUG_THERMAL_PROBE PASS"):
            if marker not in log:
                raise RuntimeError("Missing native gameplay result: " + marker)
    if phase is not None and software is not None and f"SFUG_PLATFORM_PROBE {software} PASS" not in log:
        raise RuntimeError("Missing expected runtime platform result: " + software)
    if phase is not None and not creative and software == "folia":
        for island in ("west", "east"):
            for category in ("REGION", "NETWORK", "RAINBOW", "THERMAL_PAUSED", "FUEL_CHAIN", "SOLAR_STORAGE", "EXPANDED_FUEL", "MODULAR_CYCLE", "REFINERY_RESTART", "IDLE_FUEL", "EXPANDED_CARGO", "REPLACEMENT"):
                if f"SFUG_FOLIA_{category} {phase} {island} PASS" not in log:
                    raise RuntimeError(f"Missing independent region result: {category}/{island}")
    forbidden = (
        r"Error occurred while enabling (?:Slimefun|UltimateGenerators)",
        r"Could not load .*?(?:Slimefun|UltimateGenerators)",
        r"\[UltimateGenerators\].*?(?:Registering .* has failed|Missing or foreign item registration)",
        r"/ERROR\].*?\[UltimateGenerators\]",
        r"Exception in server tick loop",
        r"SFUG_NATIVE_PROBE (?:first|restart|creative-enabled|creative-disabled) FAIL",
        r"Cannot (?:read|write|access|modify).*?(?:region|thread)",
        r"Thread failed main thread check",
        r"TickThread.*?ensureTickThread",
        # Storage failures invalidate the run even if the gameplay probe passed
        # and the process exited normally. Do not wait for a subsequent timeout.
        r"Exception thrown while executing write task",
        r"Failed to persist Slimefun (?:block|universal) inventory",
        r"SQLITE_CONSTRAINT(?:_[A-Z_]+)?",
        r"database write tasks failed",
        r"shutdown is not clean",
        r"did not complete a clean database shutdown",
    )
    for pattern in forbidden:
        if re.search(pattern, log):
            raise RuntimeError("Runtime failure marker: " + pattern)


def is_leaf_bootstrap(directory, label, software, permitted, exit_code, log):
    if software != "leaf" or label != "first" or not permitted or exit_code != 0:
        return False
    config = directory / "config" / "leaf-loader.yml"
    if not config.is_file() or config.is_symlink() or config.stat().st_size == 0:
        return False
    return ("[QuantumLeaper]" in log
            and "leaf-loader.yml with the default settings." in log
            and "Check it first, then start the server again." in log
            and re.search(r"Exception|NoClassDefFoundError|Error occurred|Could not load|"
                          r"Done \(|Enabling Slimefun|Enabling UltimateGenerators|\bERROR\b", log) is None)


def boot(directory, label, software, *, core_version=CORE_VERSION):
    try:
        return boot_with_leaf_bootstrap(directory, label, software, core_version=core_version)
    except Exception as failure:
        # boot_once has already terminated/waited for the child in its finally.
        # Preserve the original error even if secondary evidence cannot be read.
        try:
            capture_failed_boot(directory, label, software, failure)
        except Exception as diagnostic_error:
            print(f"Could not capture failed storage audit: {diagnostic_error}")
        raise


def boot_with_leaf_bootstrap(directory, label, software, *, core_version=CORE_VERSION):
    # Leaf's loader may perform one successful config-only bootstrap before
    # the first actual server cycle. Do not count this as gameplay or retry a
    # generic failure. Preserve the original console as separate evidence.
    config = directory / "config" / "leaf-loader.yml"
    permitted = software == "leaf" and label == "first" and not config.exists()
    if not boot_once(directory, label, software, permitted, core_version=core_version):
        bootstrap_log = directory / "leaf-loader.bootstrap.console.log"
        (directory / "first.console.log").rename(bootstrap_log)
        print("Leaf generated its default loader config; starting full first cycle.")
        if not boot_once(directory, label, software, False, core_version=core_version):
            raise RuntimeError("Unexpected repeated Leaf bootstrap")
        return digest(bootstrap_log)
    return None


def boot_once(directory, label, software, permit_leaf_bootstrap, *, core_version=CORE_VERSION):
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
                status = process.poll()
                if status is not None:
                    if is_leaf_bootstrap(directory, label, software, permit_leaf_bootstrap, status, content):
                        return False
                    raise RuntimeError(f"{label}: server exited with {status} before Done")
                if time.monotonic() >= deadline:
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
                # Kill within the observed regulator interval, before another debit can start.
                time.sleep(0.025 if label == "crash-cut" else 1)
            if label == "crash-cut":
                if directory.name != "guard-interruption" or software != "paper":
                    raise RuntimeError("Interruption is restricted to the disposable Paper clone")
                if "SFUG_CRASH crash-cut dragon=90 bottles=1 lava=0 bio=0 star=384" not in content:
                    raise RuntimeError("Unexpected interruption boundary")
                process.kill()
                if process.wait(timeout=30) != -9:
                    raise RuntimeError("Expected abrupt child exit")
                return True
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
    validate_log(read_log(log), label, software, core_version=core_version)
    return True


def main(argv=None, *, core_candidate=None, reviewed_paper=None, checkpoint_audit=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--minecraft", required=True, choices=("1.21.11", "26.2", "26.3", "26.4"))
    parser.add_argument("--software", choices=("paper", "purpur", "folia", "leaf"), default="paper")
    parser.add_argument("--server-build", "--paper-build", dest="server_build", type=int)
    parser.add_argument("--core", type=pathlib.Path, required=True)
    parser.add_argument("--addon", type=pathlib.Path, required=True)
    parser.add_argument("--probe", type=pathlib.Path, required=True)
    parser.add_argument("--work", type=pathlib.Path, required=True)
    parser.add_argument("--source", required=True)
    args = parser.parse_args(argv)
    if args.minecraft == "26.4":
        if (core_candidate is None or core_candidate.get("descriptor_version") != "4.1.84"
                or args.software != "paper" or reviewed_paper is None
                or args.server_build != reviewed_paper.get("build")):
            raise RuntimeError("26.4 is admitted only to the reviewed unpublished v84 Paper diagnostic")
        validate_reviewed_paper(reviewed_paper)
    elif reviewed_paper is not None:
        raise RuntimeError("Experimental Paper pin cannot replace an existing stable lane")
    expected_core_sha = CORE_SHA256 if core_candidate is None else core_candidate['sha256']
    core_version = CORE_VERSION if core_candidate is None else core_candidate['descriptor_version']
    if re.fullmatch(r"[0-9a-f]{64}", expected_core_sha) is None:
        raise RuntimeError("Invalid reviewed core digest")
    if core_candidate is not None and expected_core_sha == CORE_SHA256:
        raise RuntimeError("Published core cannot be relabeled as an unpublished candidate")
    if re.fullmatch(r"[0-9a-f]{40}", args.source) is None:
        raise RuntimeError("Expected the exact checked-out source commit")
    if args.work.exists():
        raise RuntimeError("Smoke work directory must be new; refusing to reuse or delete server data")
    if (digest(args.core) != expected_core_sha or not zipfile.is_zipfile(args.addon)
            or not zipfile.is_zipfile(args.probe)):
        raise RuntimeError("Unexpected core digest or invalid addon JAR")
    # Validate the actual descriptor before staging any server or loading a plugin.
    # The version comes from the reviewed pin, not from a user-provided CLI override.
    with zipfile.ZipFile(args.core) as jar:
        descriptor = jar.read("plugin.yml").decode("utf-8")
        names = re.findall(r"(?m)^name:[ \t]*([^\r\n]+)$", descriptor)
        versions = re.findall(r"(?m)^version:[ \t]*([^\r\n]+)$", descriptor)
        if ([x.strip().strip("'\"") for x in names] != ["Slimefun"]
                or [x.strip().strip("'\"") for x in versions] != [core_version]):
            raise RuntimeError("Reviewed core descriptor identity mismatch")
    directory = args.work.resolve()
    directory.mkdir(parents=True)
    plugins = directory / "plugins"
    plugins.mkdir()
    shutil.copyfile(args.core, plugins / "Slimefun-Legacy.jar")
    installed_addon = plugins / "UltimateGenerators.jar"
    if args.software == "folia":
        installed_sha = prepare_folia_fixture(args.addon, installed_addon)
    else:
        shutil.copyfile(args.addon, installed_addon)
        installed_sha = digest(installed_addon)
    shutil.copyfile(args.probe, plugins / "UltimateGeneratorsRuntimeProbe.jar")
    (plugins / "bStats").mkdir()
    (plugins / "bStats" / "config.yml").write_text("enabled: false\n", encoding="utf-8")
    (directory / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (directory / "server.properties").write_text(
        "server-ip=127.0.0.1\nserver-port=25565\nonline-mode=false\n"
        "level-name=smoke-world\nlevel-type=minecraft:flat\ngenerate-structures=false\n"
        'generator-settings={"biome":"minecraft:plains","layers":[{"block":"minecraft:bedrock","height":1},'
        '{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}]}\n'
        "max-players=1\nspawn-protection=0\nview-distance=2\nsimulation-distance=2\n"
        "pause-when-empty-seconds=-1\nenable-query=false\nenable-rcon=false\n", encoding="utf-8")
    downloader = {"paper": download_paper, "purpur": download_purpur, "folia": download_folia, "leaf": download_leaf}[args.software]
    receipt = (download_reviewed_paper(directory, reviewed_paper) if reviewed_paper is not None
               else downloader(directory, args.minecraft, args.server_build))
    receipt.update(source_commit=args.source, distribution_name=args.addon.name,
                   core_sha256=digest(args.core), addon_sha256=digest(args.addon),
                   probe_sha256=digest(args.probe), installed_addon_sha256=installed_sha,
                   test_only_folia_descriptor=args.software == "folia",
                   core_scope="published-v4.1.83" if core_candidate is None else "unpublished-candidate",
                   core_descriptor_version=core_version)
    if core_candidate is not None:
        receipt["core_candidate"] = core_candidate
    (directory / "runtime-receipt.json").write_text(json.dumps(receipt, indent=2) + "\n", encoding="utf-8")
    bootstrap_sha = boot(directory, "first", args.software, core_version=core_version)
    receipt["first_storage_sha256"] = audit_stopped_server(directory, "first", args.software)
    if checkpoint_audit is not None:
        receipt["controller_first_sha256"] = checkpoint_audit(directory, "first")
    (directory / "runtime-receipt.json").write_text(json.dumps(receipt, indent=2) + "\n", encoding="utf-8")
    if checkpoint_audit is not None and args.software == "paper":
        import crash_audit
        receipt["interruption_sha256"] = crash_audit.run(directory, core_version, boot_once, digest)
    boot(directory, "restart", args.software, core_version=core_version)
    receipt["restart_storage_sha256"] = audit_stopped_server(directory, "restart", args.software)
    if checkpoint_audit is not None:
        receipt["controller_restart_sha256"] = checkpoint_audit(directory, "restart")
    receipt["leaf_bootstrap_sha256"] = bootstrap_sha
    # Enable only in this isolated fixture, never in the distributed JAR.
    config = plugins / "UltimateGenerators" / "config.yml"
    if not config.is_file() or config.is_symlink():
        raise RuntimeError("Missing default creative configuration")
    default_config = config.read_bytes()
    if re.search(rb"(?m)^creative-endless-generator:\s*false\s*$", default_config) is None:
        raise RuntimeError("Creative mode is not default-off")
    enabled_config = re.sub(rb"(?m)^(creative-endless-generator:\s*)false(\s*)$",
                            rb"\g<1>true\g<2>", default_config)
    if enabled_config == default_config:
        raise RuntimeError("Creative opt-in did not change configuration")
    config.write_bytes(enabled_config)
    try:
        boot(directory, "creative-enabled", args.software, core_version=core_version)
        if config.read_bytes() != enabled_config:
            raise RuntimeError("Creative opt-in configuration changed unexpectedly")
    finally:
        config.write_bytes(default_config)
    boot(directory, "creative-disabled", args.software, core_version=core_version)
    if config.read_bytes() != default_config:
        raise RuntimeError("Creative default configuration was not restored")
    receipt["creative_config_restored"] = True
    if (digest(installed_addon) != installed_sha or digest(args.addon) != receipt["addon_sha256"]
            or digest(plugins / "Slimefun-Legacy.jar") != expected_core_sha or digest(args.core) != expected_core_sha
            or digest(plugins / "UltimateGeneratorsRuntimeProbe.jar") != receipt["probe_sha256"]
            or digest(directory / "paper.jar") != receipt["server_sha256"]):
        raise RuntimeError("A verified runtime artifact changed during testing")
    for phase in RUNTIME_PHASES:
        receipt[f"{phase}_log_sha256"] = digest(directory / f"{phase}.console.log")
    if checkpoint_audit is not None:
        receipt["controller_final_sha256"] = checkpoint_audit(directory, "final")
    receipt["completed"] = True
    (directory / "runtime-receipt.json").write_text(json.dumps(receipt, indent=2) + "\n", encoding="utf-8")
    scope = ("Two independently owned regions: native fuel, refinery, storage, modular crystal link, "
             "Rainbow enclosure, local native EnergyNet/CargoNet, wrong-region rejection and clean restart; "
             "thermal fuel processing intentionally paused and state retained; not cross-region transport or Folia admission."
             if args.software == "folia" else
             "Registered provider/ticker operations, actual native energy/cargo network routing and clean-restart conservation.")
    (directory / "smoke-result.txt").write_text(
        f"PASS: four {args.software} boots, catalogue registration, native gameplay, creative opt-in/opt-out, and clean exit.\n"
        f"Scope: {scope}\n"
        "Not tested: player placement/crafting, third-party cargo/protection, active generator fuel persistence, historical migration. Refinery inputs retained across ordinary restart; paid progress restarts.\n", encoding="utf-8")
    print((directory / "smoke-result.txt").read_text(), end="")


if __name__ == "__main__":
    main()
