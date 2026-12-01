"""Publish only the JAR that has passed build, tests and the real Fabric bootstrap."""
import base64
import hashlib
import json
import os
import pathlib
import shutil
import subprocess
import tempfile
import urllib.parse

repo = os.environ["GITHUB_REPOSITORY"]
version = os.environ["RELEASE_VERSION"]
tag = f"v{version}"
destination = pathlib.Path("build/release")
destination.mkdir(parents=True, exist_ok=True)
asset = destination / f"unsortierer-{version}+26.3.jar"
shutil.copy2(f"build/libs/unsortierer-{version}.jar", asset)
notes = destination / "notes.txt"
notes.write_text(
    f"Unsortierer {version} für Minecraft Java 26.3 / Fabric.\n\n"
    "Automatisch gebaut und geprüft. Ersetzt ältere Unsortierer-JARs im mods-Ordner.\n"
    "Benötigt Fabric API 0.166.2+26.3 oder passend neuer und Java 25.\n\n"
    "Bereits mit dem Updater ausgerüstete Clients: xqomenx schreibt .update; "
    "die neue Datei wird nach dem Beenden von Minecraft installiert.\n",
    encoding="utf-8",
)

def gh_api(endpoint, payload=None, allow_missing=False):
    command = ["gh", "api", endpoint]
    with tempfile.NamedTemporaryFile(mode="w", suffix=".json", delete=False) as handle:
        filename = handle.name
        if payload is not None:
            json.dump(payload, handle)
    if payload is not None:
        command += ["--method", "POST", "--input", filename]
    try:
        result = subprocess.run(command, capture_output=True, text=True)
        if result.returncode:
            if allow_missing and "404" in result.stderr:
                return None
            raise RuntimeError(result.stderr)
        return json.loads(result.stdout)
    finally:
        pathlib.Path(filename).unlink(missing_ok=True)

exists = subprocess.run(["gh", "release", "view", tag, "--repo", repo], capture_output=True).returncode == 0
if not exists:
    subprocess.run(["gh", "release", "create", tag, "--repo", repo, "--target", os.environ["GITHUB_SHA"],
                    "--title", f"Unsortierer {version} (Fabric 26.3)", "--notes-file", str(notes)], check=True)
subprocess.run(["gh", "release", "upload", tag, str(asset), "--repo", repo, "--clobber"], check=True)

manifest = {
    "schemaVersion": 1,
    "modId": "unsortierer",
    "minecraft": "26.3",
    "version": version,
    "url": f"https://github.com/{repo}/releases/download/{tag}/{urllib.parse.quote(asset.name, safe='')}",
    "sha256": hashlib.sha256(asset.read_bytes()).hexdigest(),
    "size": asset.stat().st_size,
}
manifest_bytes = (json.dumps(manifest, indent=2) + "\n").encode()
ref = gh_api(f"repos/{repo}/git/ref/heads/updates", allow_missing=True)
if ref is None:
    gh_api(f"repos/{repo}/git/refs", {"ref": "refs/heads/updates", "sha": os.environ["GITHUB_SHA"]})
existing = gh_api(f"repos/{repo}/contents/latest.json?ref=updates", allow_missing=True)
payload = {
    "message": f"Publish update channel {version}",
    "branch": "updates",
    "content": base64.b64encode(manifest_bytes).decode(),
}
if existing is not None:
    payload["sha"] = existing["sha"]
with tempfile.NamedTemporaryFile(mode="w", suffix=".json") as handle:
    json.dump(payload, handle)
    handle.flush()
    subprocess.run(["gh", "api", "--method", "PUT", f"repos/{repo}/contents/latest.json",
                    "--input", handle.name], check=True, stdout=subprocess.DEVNULL)
print(f"Published {version}; update channel points to the verified release asset.")
