"""Prepare signed Play and GitHub artifacts locally. Never upload or provision keys."""

import hashlib
import json
import os
import shutil
import subprocess
import tempfile
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BUILD = ROOT / "build"
RELEASE = BUILD / "android-release"
KEYS = Path.home() / ".aywabayan/android"
OUTPUTS = ROOT / "apps/android/build/outputs"


def digest(path: Path) -> str:
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def stage_pack(target: Path) -> set[str]:
    # Local downloads can sit beside the pack. Include only the manifest's assets and page images.
    source = BUILD / "quran-pack/quran-data"
    manifest = json.loads((source / "manifest.json").read_text())
    files = manifest["files"]
    if not {"quran-core.db", "quran-study.db"} <= files.keys():
        raise ValueError("Missing Quran databases")
    for name, entry in files.items():
        if ".." in Path(name).parts or Path(name).is_absolute() or digest(source / name) != entry["sha256"]:
            raise ValueError(f"Invalid pack entry: {name}")
    lines = list(source.glob("lines/*/*.png"))
    stats = manifest["directories"]["lines"]
    if (
        {p.parent.name for p in lines} != {str(page) for page in range(1, 605)}
        or len(lines) != stats["files"]
        or sum(p.stat().st_size for p in lines) != stats["bytes"]
    ):
        raise ValueError("Incomplete mushaf images")
    names = {"manifest.json", *files, *(str(p.relative_to(source)) for p in lines)}
    for name in names:
        dest = target / "quran-data" / name
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source / name, dest)
    return names


def run(*args: str | Path, role: str | None = None) -> None:
    # Only the signing process receives the password. Gradle and command lines never see it.
    env = os.environ.copy()
    if role:
        env["SIGNING_PASSWORD"] = subprocess.check_output(
            [
                "/usr/bin/security",
                "find-generic-password",
                "-s",
                "com.haithamassoli.aywabayan.android",
                "-a",
                role,
                "-w",
            ],
            text=True,
        ).strip()
    subprocess.run(args, cwd=ROOT, check=True, env=env)


def executable(name: str) -> str:
    path = shutil.which(name)
    if not path:
        raise FileNotFoundError(name)
    return path


def verify_pack(archive: Path, names: set[str]) -> None:
    prefix = "base/assets/" if archive.suffix == ".aab" else "assets/"
    with zipfile.ZipFile(archive) as bundle:
        entries = bundle.namelist()
        actual = {p.removeprefix(prefix + "quran-data/") for p in entries if p.startswith(prefix + "quran-data/")}
        if actual != names or any(p.startswith(prefix + "downloadable-tafsirs/") for p in entries):
            raise ValueError(f"Unexpected packaged assets in {archive}")
        if bad := bundle.testzip():
            raise ValueError(f"Corrupt entry: {bad}")


def prepare(work: Path) -> None:
    sdk = Path(os.environ["ANDROID_HOME"]) / "build-tools"
    tools = max(
        (p for p in sdk.iterdir() if p.name.replace(".", "").isdigit()),
        key=lambda p: tuple(map(int, p.name.split("."))),
    )
    signer = tools / "apksigner"
    jarsigner = executable("jarsigner")
    for role in ("app", "upload"):
        key = KEYS / f"{role}.p12"
        if not key.is_file() or key.stat().st_mode & 0o077:
            raise ValueError(f"Missing or insufficiently protected: {key}")

    pack = work / "pack"
    names = stage_pack(pack)
    run(ROOT / "gradlew", ":apps:android:assembleRelease", ":apps:android:bundleRelease", f"-Paywabayan.packDir={pack}")
    apk_dir = OUTPUTS / "apk/release"
    metadata = json.loads((apk_dir / "output-metadata.json").read_text())
    (variant,) = metadata["elements"]
    if (
        metadata["applicationId"] != "com.haithamassoli.aywabayan"
        or variant["outputFile"] != "android-release-unsigned.apk"
    ):
        raise ValueError("Unexpected package or signing configuration")
    version = f"{variant['versionName']}-{variant['versionCode']}"
    output = work / "signed"
    github = output / "github"
    github.mkdir(parents=True)
    apk = github / f"AyWaBayan-{version}.apk"
    aab = output / f"AyWaBayan-{version}.aab"
    run(
        signer,
        "sign",
        "--ks",
        KEYS / "app.p12",
        "--ks-key-alias",
        "app",
        "--ks-pass",
        "env:SIGNING_PASSWORD",
        "--v4-signing-enabled",
        "false",
        "--out",
        apk,
        apk_dir / variant["outputFile"],
        role="app",
    )
    run(signer, "verify", "--verbose", "--print-certs", apk)
    run(tools / "zipalign", "-c", "-P", "16", "4", apk)
    upload = ("-keystore", KEYS / "upload.p12", "-storepass:env", "SIGNING_PASSWORD")
    run(jarsigner, *upload, "-signedjar", aab, OUTPUTS / "bundle/release/android-release.aab", "upload", role="upload")
    run(jarsigner, "-verify", "-strict", *upload, aab, "upload", role="upload")
    for artifact in (apk, aab):
        verify_pack(artifact, names)
    (github / "SHA256SUMS.txt").write_text(f"{digest(apk)}  {apk.name}\n")
    shutil.copyfile(OUTPUTS / "mapping/release/mapping.txt", output / "mapping.txt")
    destination = RELEASE / version
    output.rename(destination)
    print(f"Verified release: {destination}")


if __name__ == "__main__":
    RELEASE.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=RELEASE) as temp:
        prepare(Path(temp))
