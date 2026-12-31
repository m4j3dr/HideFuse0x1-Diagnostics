import os, pathlib, subprocess, tempfile
base=pathlib.Path("app/res/raw/diagnostic.sh").read_text()
shell=os.environ.get("ROOTCHECK_TEST_SHELL","/bin/sh")
assert base.count("# RC2_READ_ONLY_EXTENSIONS\n")==1
assert "${result#*|}" not in base and "${result%%|*}" not in base
with tempfile.TemporaryDirectory() as tmp:
    w=pathlib.Path(tmp)
    def write(t,v):
        d=w/t;d.parent.mkdir(parents=True,exist_ok=True);d.write_text(v)
    fake=(base.replace('/system/bin/id -u','printf 0').replace('/proc/self/status','status').replace('/sys/fs/selinux/enforce','enforce')
        .replace('/system/bin/getenforce','printf Enforcing').replace('/system/bin/getprop sys.boot_completed','printf 1')
        .replace('/system/bin/getprop sys.boot.reason','printf reboot').replace('/system/bin/getprop ro.boot.bootreason','printf normal')
        .replace('/system/bin/getprop ro.boot.warranty_bit','printf 0x1').replace('/system/bin/getprop ro.warranty_bit','printf 1')
        .replace('/proc/bootconfig','bootcfg').replace('/proc/cmdline','params')
        .replace('/system/bin/grep','/usr/bin/grep').replace('/system/bin/tr','/usr/bin/tr')
        .replace('/system/bin/head','/usr/bin/head').replace('/proc/mounts','mounts').replace('/data/adb','./testdata'))
    write("status","Name: sh\nUid:\t0 0 0 0\n")
    write("enforce","1")
    write("bootcfg",'androidboot.serialno = "SECRET"\nandroidboot.warranty_bit = "0x01"\n')
    write("params","androidboot.warranty_bit=1 other=SECRET\n")
    write("mounts","tmpfs /tmp tmpfs rw 0 0\ndisk /data ext4 rw,nosuid,nodev 0 0\n")
    def run(basic=False):
        script=fake.split("# RC2_READ_ONLY_EXTENSIONS\n")[0]+"exit 0\n" if basic else fake
        t=subprocess.run([shell],input=script,cwd=tmp,timeout=40,check=True,text=True,capture_output=True)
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
    basic=run(True)
    assert result.startswith(basic+"RC/2\n") and result.endswith("complete\n")
    assert basic.endswith("end\n") and "knoxA=" not in basic and "owner=" not in basic
    assert "owner=GoodMod\ndeclared=GoodMod\nscope=ok\n" in result
    assert "owner=OfflineMod" not in result and "owner=OldMod" not in result
    pathlib.Path("work/basic").write_text(basic)
    for check in ["uid=0","euid=0","policy=1","ready=1","data=rw","staged=1","inventory=partial","GoodMod|0|0|ok","OfflineMod|1|0|ok","OldMod|0|1|ok","BadVersion|0|0|version","BadID|0|0|mismatch","DosMod|0|0|lines","Big|0|0|unreadable","Blank|0|0|empty","NoDef|0|0|missing"]:
        assert check in result, (check,result)
    print(result)
    pathlib.Path('work/data').write_text(result)
    assert "knoxA=0x1\nknoxB=1\nknoxC=0x01\nknoxD=1\n" in result
    module("AudioOne");module("AudioTwo");module("NoMount");module("Skin");module("SkinOld")
    write("testdata/modules/AudioOne/system.prop","demo.tone=a\nsame.value=x\nwithin=b\nwithin=c\n")
    write("testdata/modules/AudioTwo/system.prop","demo.tone=b\nsame.value=x\n")
    write("testdata/modules/AudioOne/system/vendor/etc/audio.xml","one")
    write("testdata/modules/AudioTwo/vendor/etc/audio.xml","two")
    write("testdata/modules/AudioOne/initrc/sound.rc","service demo.sound /system/bin/SECRET\n")
    write("testdata/modules/AudioTwo/system/etc/init/mix.rc","service demo.sound /vendor/bin/SECRET\n")
    write("testdata/modules/NoMount/skip_mount","")
    write("testdata/modules/NoMount/system/vendor/etc/audio.xml","ignored")
    write("testdata/modules/NoMount/system.prop","same.value=x\n")
    write("testdata/modules/OfflineMod/system.prop","hidden=SECRET\n")
    write("testdata/modules/OldMod/system.prop","hidden=SECRET\n")
    write("testdata/modules/Skin/system/fonts/.replace","")
    write("testdata/modules/SkinOld/system/fonts/Header.ttf","old")
    write("testdata/modules/Skin/system/etc/theme","x")
    write("testdata/modules/SkinOld/system/etc/theme/night.xml","night")
    write("testdata/modules/SkinOld/module.prop","id=Skin\nname=SECRET\nversionCode=5\n")
    write("testdata/modules/Skin/service.sh","echo not_a_command; touch SHOULD_NOT_EXIST\n")
    write("testdata/modules/GoodMod/system.prop","demo.inert=$(touch SHOULD_NOT_EXIST)\n")
    (w/"testdata/modules/Blank/system.prop").symlink_to(w/"testdata/modules/OldMod/system.prop")
    (w/"testdata/modules/Skin/system/redirect").symlink_to(w/"testdata/modules/AudioOne/system")
    detail=run()
    assert not (w/"SHOULD_NOT_EXIST").exists()
    assert detail.count("svc=demo.sound\n")==2
    assert detail.count("audio.xml\n")==2
    assert detail.count("cfg=same.value=x\n")==3
    assert detail.count("declared=Skin\n")==2
    assert "replace=/system/fonts\n" in detail and "target=/system/fonts/Header.ttf\n" in detail
    pathlib.Path('work/conflicts').write_text(detail)
    write("testdata/modules/GoodMod/system.prop","x=y\n"*650)
    overflow=run()
    assert overflow.count("cfg=x=y\n")==640 and "scope=partial\n" in overflow
    write("testdata/modules/GoodMod/system.prop","")
    assert "SHOULD_NOT_EXIST" not in run()
    print("Passed module comparison, skip flags, inert text, normalized paths, Knox filtering and record caps")
    for x in range(150):module("Module"+str(x))
    assert run().count("mod=")==128
    write("status","Name: sh\nUid:\t0 10388 0 0\n")
    assert run()=="RC/1\nuid=0\neuid=10388\nend\n"
    write("status","Name: sh\n")
    assert "verified=1\n" in run() and "euid=" not in run()
    fake=fake.replace("uid=$(printf 0)","uid=$(printf 1033)")
    assert run()=="RC/1\nuid=1033\nend\n"
    print("Shell fixtures passed, including non-root stop, malformed metadata, privacy, symlinks and 128-module cap")

    # One disabled, thirteen active. Run both modes against the same simulated tree.
    fake=fake.replace("uid=$(printf 1033)","uid=$(printf 0)").replace("./testdata","./fourteen")
    write("status","Name: sh\nUid:\t0 0 0 0\n")
    for n in range(1,15):
        write(f"fourteen/modules/Unit{n}/module.prop",f"id=Unit{n}\nname=SECRET\nversionCode=7\n")
    write("fourteen/modules/Unit9/disable","")
    full=run()
    assert full.count("mod=")==14 and full.count("owner=")==13 and full.count("scope=ok\n")==13
    assert "mod=Unit9|1|0|ok\n" in full and "owner=Unit9\n" not in full
    assert full==run(True)+ "RC/2\n"+full.split("RC/2\n")[1]
    pathlib.Path("work/fourteen").write_text(full)
    print("Verified 14 installed, 13 enabled, one disabled in both modes using",shell)
