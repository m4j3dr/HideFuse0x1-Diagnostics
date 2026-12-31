"""Compare APKs built from this source with the signed releases listed in SHA256SUMS."""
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
    if len(checksums) != 2:
        raise SystemExit("Expected two release checksums")
    for row in checksums:
        expected, filename = row.split()
        name = filename.split("-")[0]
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
        raise SystemExit("Usage: python3 apps/verify.py DIRECTORY_WITH_SIGNED_APKS")
    main(Path(sys.argv[1]))
