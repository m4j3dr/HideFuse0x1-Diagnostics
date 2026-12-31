"""Prepare pinned host-only dependencies for the optional Robolectric tests."""
import argparse
import hashlib
from pathlib import Path
import shutil
import tempfile
from urllib.request import urlopen
from zipfile import ZipFile

HERE = Path(__file__).resolve().parent
CACHE = HERE / ".deps"
CENTRAL = "https://repo.maven.apache.org/maven2"
GOOGLE = "https://dl.google.com/dl/android/maven2"


def digest(path):
    h = hashlib.sha256()
    with path.open("rb") as f:
        for block in iter(lambda: f.read(1024 * 1024), b""):
            h.update(block)
    return h.hexdigest()


def obtain(spec, expected, offline):
    group, name, version, kind = spec.split(":")
    filename = f"{name}-{version}.{kind}"
    target = CACHE / filename
    if not target.is_file() or digest(target) != expected:
        repo = GOOGLE if group.startswith("androidx.") else CENTRAL
        url = f"{repo}/{group.replace('.', '/')}/{name}/{version}/{filename}"
        print("Checking", filename, flush=True)
        with tempfile.TemporaryDirectory(dir=CACHE) as folder:
            tmp = Path(folder) / filename
            if offline:
                shutil.copyfile(offline / filename, tmp)
            else:
                with urlopen(url, timeout=120) as src, tmp.open("wb") as out:
                    shutil.copyfileobj(src, out)
            if digest(tmp) != expected:
                raise SystemExit(f"Checksum mismatch for {filename}")
            tmp.replace(target)
    if kind == "aar":
        with ZipFile(target) as archive:
            jar = CACHE / f"{name}.jar"
            jar.write_bytes(archive.read("classes.jar"))
            return jar
    return target


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--offline", type=Path, help="Use already downloaded JAR/AAR files")
    args = parser.parse_args()
    CACHE.mkdir(exist_ok=True)
    locked = (HERE / "ui-deps.lock").read_text().splitlines()
    jars = []
    for line in locked:
        sha, dependency = line.split()
        jars.append(obtain(dependency, sha, args.offline))
    extra = set(CACHE.glob("*.jar")) - set(jars)
    if extra:
        raise SystemExit(f"Unexpected JARs in {CACHE}. Use a clean cache.")
    print(f"Verified {len(jars)} UI test dependencies")
