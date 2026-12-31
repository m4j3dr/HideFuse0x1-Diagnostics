import os, pathlib, subprocess, tempfile
base=pathlib.Path("app/res/raw/diagnostic.sh").read_text()
with tempfile.TemporaryDirectory() as tmp:
    w=pathlib.Path(tmp)
    def write(t,v):
        d=w/t;d.parent.mkdir(parents=True,exist_ok=True);d.write_text(v)
    fake=(base.replace('/system/bin/id -u','printf 0').replace('/proc/self/status','status').replace('/sys/fs/selinux/enforce','enforce')
        .replace('/system/bin/getenforce','printf Enforcing').replace('/system/bin/getprop sys.boot_completed','printf 1')
        .replace('/system/bin/getprop sys.boot.reason','printf reboot').replace('/system/bin/getprop ro.boot.bootreason','printf normal')
        .replace('/system/bin/head','/usr/bin/head').replace('/proc/mounts','mounts').replace('/data/adb','./testdata'))
    write("status","Name: sh\nUid:\t0 0 0 0\n")
    write("enforce","1")
    write("mounts","tmpfs /tmp tmpfs rw 0 0\ndisk /data ext4 rw,nosuid,nodev 0 0\n")
    def run():
        t=subprocess.run(['/bin/sh'],input=fake,cwd=tmp,timeout=10,check=True,text=True,capture_output=True)
        assert t.stderr=="", t.stderr
        assert "SECRET" not in t.stdout and "not_a_command" not in t.stdout
        return t.stdout
    assert 'inventory=unknown' in run()
    def module(t,extra=""):
        write("testdata/modules/"+t+"/module.prop",f"id={t}\nname=SECRET\nversionCode=7\n"+extra)
    module("GoodMod",'description=$(not_a_command)\n')
    module("OfflineMod");write("testdata/modules/OfflineMod/disable","")
    module("OldMod");write("testdata/modules/OldMod/remove","")
    write("testdata/modules/BadVersion/module.prop","id=BadVersion\nname=SECRET\nversionCode=invalid\n")
    write("testdata/modules/BadID/module.prop","id=Other\nname=SECRET\nversionCode=1\n")
    write("testdata/modules/NoDef/empty","")
    write("testdata/modules_update/Next/module.prop","")
    write("testdata/modules/DosMod/module.prop","id=DosMod\r\nname=SECRET\r\nversionCode=1\r\n")
    write("testdata/modules/Blank/module.prop","")
    write("testdata/modules/Big/module.prop","Z"*18000)
    (w/"testdata/modules/Link").symlink_to(w/"testdata/modules/OfflineMod",target_is_directory=True)
    result=run()
    for check in ["uid=0","euid=0","policy=1","ready=1","data=rw","staged=1","inventory=partial","GoodMod|0|0|ok","OfflineMod|1|0|ok","OldMod|0|1|ok","BadVersion|0|0|version","BadID|0|0|mismatch","DosMod|0|0|lines","Big|0|0|unreadable","Blank|0|0|empty","NoDef|0|0|missing"]:
        assert check in result, (check,result)
    print(result)
    pathlib.Path('work/data').write_text(result)
    for x in range(150):module("Module"+str(x))
    assert run().count("mod=")==128
    write("status","Name: sh\nUid:\t0 10388 0 0\n")
    assert run()=="RC/1\nuid=0\neuid=10388\nend\n"
    write("status","Name: sh\n")
    assert "verified=1\n" in run() and "euid=" not in run()
    fake=fake.replace("uid=$(printf 0)","uid=$(printf 1033)")
    assert run()=="RC/1\nuid=1033\nend\n"
    print("Shell fixtures passed, including non-root stop, malformed metadata, privacy, symlinks and 128-module cap")
