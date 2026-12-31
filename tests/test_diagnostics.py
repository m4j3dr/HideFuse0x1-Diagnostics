"""Host-side tests. No Android phone or elevated permissions are needed."""
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parent.parent
MODULE = {"module.prop", "customize.sh", "action.sh", "LICENSE", "skip_mount"}
PROPS = {
    "ro.build.version.release": "16",
    "ro.build.version.security_patch": "2026-11-05",
    "ro.boot.warranty_bit": "0x1",
    "ro.boot.verifiedbootstate": "orange",
    "ro.boot.vbmeta.device_state": "unlocked",
    "ro.boot.flash.locked": "0",
}
SH = shutil.which("sh")


class Report(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.base = Path(self.temp.name)
        self.bin = self.base / "bin"
        self.bin.mkdir()
        self.log = self.base / "calls"
        self.log.touch()
        self.prop = self.bin / "getprop"
        self.prop.write_text("""#!/bin/sh
printf '%s\\n' "$*" >> "$CALLS"
[ "$#" = 1 ] || exit 2
case "$1" in
    persist.sys.locale) printf '%s' "$LOCALE" ;;
    ro.product.locale) printf '%s' "$FALLBACK" ;;
    ro.boot.warranty_bit) printf '%s' "$BIT" ;;
    ro.boot.vbmeta.device_state) [ -z "$DENIED" ] || exit 1
        printf '%s' unlocked ;;
    ro.boot.verifiedbootstate) printf '%s' orange ;;
    ro.boot.flash.locked) printf '%s' 0 ;;
    ro.build.version.release) printf '%s' 16 ;;
    ro.build.version.security_patch) printf '%s' 2026-11-05 ;;
    *) exit 2 ;;
esac
""")
        self.prop.chmod(0o755)
        self.se = self.bin / "getenforce"
        self.se.write_text("#!/bin/sh\nprintf '%s' Enforcing\n")
        self.se.chmod(0o755)

    def report(self, *args, code=0, **extra):
        env = dict(PATH=str(self.bin), CALLS=str(self.log), BIT="0x1", LOCALE="ar-SA")
        env.update(extra)
        out = subprocess.run([SH, str(ROOT / "action.sh"), *args], cwd=self.base,
                             capture_output=True, text=True, timeout=5, env=env)
        self.assertEqual(out.returncode, code, out)
        self.assertEqual(set(self.base.iterdir()), {self.bin, self.log})
        return out.stdout + out.stderr

    def test_exact_fields_and_no_verdict(self):
        out = self.report("--en")
        self.assertCountEqual(self.log.read_text().splitlines(), list(PROPS))
        for v in [*PROPS.values(), "Enforcing", "7/7", "eFuse"]:
            self.assertIn(v, out)
        self.assertNotIn("PASS", out)
        self.assertNotIn("FAIL", out)

    def test_auto_arabic_and_locale_fallback(self):
        for kwargs in ({}, {"LOCALE": "", "FALLBACK": "ar_EG"}):
            self.assertIn("حالة الإقلاع", self.report(**kwargs))
        self.assertIn("Boot status", self.report(LOCALE="en-GB"))

    def test_language_override(self):
        self.assertIn("حالة الإقلاع", self.report("--ar", LOCALE="en-US"))
        self.assertIn("Boot status", self.report("--en"))

    def test_empty_denied_and_absent(self):
        self.se.unlink()
        out = self.report("--en", BIT="", DENIED="1")
        self.assertEqual(out.count("Unavailable"), 3)
        self.assertIn("4/7", out)
        self.assertIn("غير متاح", self.report("--ar", BIT=""))

    def test_zero_is_available(self):
        out = self.report("--en", BIT="0")
        self.assertIn("7/7", out)
        self.assertIn("Knox Warranty Bit", out)

    def test_no_terminal_control_or_multiline_injection(self):
        for bad in ["1\nFORGED", "\033[31mFORGED", "FORGED" * 100]:
            out = self.report("--en", BIT=bad)
            self.assertNotIn("FORGED", out)
            self.assertIn("6/7", out)

    def test_non_android_host(self):
        self.prop.unlink()
        self.assertIn("getprop", self.report("--ar", code=1))

    def test_help_and_invalid_inputs_do_not_query_phone(self):
        self.assertIn("--ar", self.report("--help"))
        self.report("--invalid", code=2)
        self.report("--ar", "--en", code=2)
        self.assertEqual(self.log.read_text(), "")


class Distribution(unittest.TestCase):
    def test_module_package(self):
        # Rebuild in a directory with spaces, away from the tracked package.
        with tempfile.TemporaryDirectory(prefix="module test ") as pwd:
            d = Path(pwd)
            for name in MODULE | {"build.sh"}:
                shutil.copy(ROOT / name, d / name)
            for tz in ("UTC0", "UTC-7"):
                subprocess.run([SH, "build.sh"], cwd=d, env=dict(os.environ, TZ=tz),
                               capture_output=True, check=True, timeout=10)
                name = "HideFuse0x1-Diagnostics-v1.0.0.zip"
                artifact = d / "dist" / name
                self.assertEqual(artifact.read_bytes(), (ROOT / "dist" / name).read_bytes())
                checksum = hashlib.sha256(artifact.read_bytes()).hexdigest()
                self.assertIn(checksum, (ROOT / "README.md").read_text())
                with ZipFile(artifact) as z:
                    self.assertIsNone(z.testzip())
                    self.assertCountEqual(z.namelist(), MODULE)
                    for path in MODULE:
                        self.assertEqual(z.read(path), (ROOT / path).read_bytes())
                    self.assertTrue(z.getinfo("action.sh").external_attr >> 16 & 0o111)

    def test_metadata_and_syntax(self):
        metadata = dict(line.split("=", 1) for line in
                        (ROOT / "module.prop").read_text().splitlines())
        self.assertEqual(metadata["id"], "hidefuse0x1_diagnostics")
        self.assertEqual(metadata["author"], "m4j3dr")
        self.assertEqual(metadata["version"], "v1.0.0")
        self.assertTrue(metadata["versionCode"].isdigit())
        for f in ["action.sh", "customize.sh", "build.sh"]:
            subprocess.run([SH, "-n", str(ROOT / f)], check=True)


if __name__ == "__main__":
    unittest.main()
