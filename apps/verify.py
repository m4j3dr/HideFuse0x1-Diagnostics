"""Compare a local RootCheck build with the original signed release."""
import hashlib
from pathlib import Path
import sys
from zipfile import ZipFile

HERE = Path(__file__).resolve().parent


def payload(path):
    with ZipFile(path) as archive:
        names = archive.namelist()
        if len(set(names)) != len(names) or archive.testzip() is not None:
            raise SystemExit(f"Duplicate or damaged entries in {path}")
        # Exclude only signing records. Compare every application byte.
        signing = {"META-INF/MANIFEST.MF", "META-INF/LOCAL.SF", "META-INF/LOCAL.RSA"}
        return {k: archive.read(k) for k in names if k not in signing}


def main(folder):
    checksums = (HERE / "SHA256SUMS").read_text(encoding="utf-8").splitlines()
    if len(checksums) != 1:
        raise SystemExit("Expected a single RootCheck checksum")
    expected, filename = checksums[0].split()
    name = "RootCheck"
    if not filename.startswith("RootCheck-") or Path(filename).name != filename:
        raise SystemExit("Unexpected APK name")
    released = folder / filename
    if hashlib.sha256(released.read_bytes()).hexdigest() != expected:
        raise SystemExit(f"SHA-256 mismatch for {filename}")
    official = payload(released)
    local = payload(HERE / name / "out" / f"{name}-unsigned.apk")
    mismatch = sorted(k for k in official.keys() | local.keys()
                      if official.get(k) != local.get(k))
    if mismatch:
        raise SystemExit(f"{filename} payload differs in {mismatch}")
    print(f"{filename} OK. SHA-256 and all {len(local)} application entries match.")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("Usage: python3 apps/verify.py DIRECTORY_WITH_SIGNED_APK")
    main(Path(sys.argv[1]))
