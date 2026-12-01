import os
import pathlib
import subprocess

properties = {}
for line in pathlib.Path("gradle.properties").read_text().splitlines():
    if "=" in line and not line.startswith("#"):
        key, value = line.split("=", 1)
        properties[key] = value
major, minor, _ = properties["version"].split(".")
version = f"{major}.{minor}.{1000 + int(os.environ['GITHUB_RUN_NUMBER'])}"
subprocess.run(["./gradlew", "build", f"-Pversion={version}", "--console=plain"], check=True)
with open(os.environ["GITHUB_ENV"], "a") as output:
    output.write(f"RELEASE_VERSION={version}\n")
