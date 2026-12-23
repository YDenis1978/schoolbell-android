#!/usr/bin/env python3
"""Build personalized APKs using the permanent signing identity. No publication."""
import hashlib,json,os,pathlib,re,shutil,subprocess,tempfile
root=pathlib.Path(__file__).resolve().parent
schools=json.loads((root/'schools.json').read_text())
out=root/'release-files';out.mkdir(exist_ok=True)
for p in out.iterdir():
    if p.is_file(): p.unlink()
cert='853305385a945e2344eab6ea9998fc58277a0a0b4fbb898c440709b070725704'
tools=pathlib.Path(os.environ.get('ANDROID_BUILD_TOOLS',os.environ['ANDROID_HOME']+'/build-tools/35.0.1'))
for s in schools:
    sid=s['id'];assert re.fullmatch(r'[0-9]+',sid) and s['host']==f'bell{sid}.yunin.pro'
    pkg='pro.yunin.schoolbell'+('' if sid=='10' else '.s'+sid)
    with tempfile.TemporaryDirectory(prefix='schoolbell-') as d:
        stage=pathlib.Path(d)
        shutil.copytree(root/'app',stage/'app',ignore=shutil.ignore_patterns('build'))
        shutil.copyfile(root/'build-local.sh',stage/'build-local.sh')
        prof=stage/'app/src/main/java/pro/yunin/schoolbell/SchoolProfile.java'
        prof.write_text(prof.read_text().replace('ID = "10"',f'ID = "{sid}"').replace('ZONE = "Asia/Irkutsk"',f'ZONE = "{s["timezone"]}"'))
        manifest=stage/'app/src/main/AndroidManifest.xml'
        m=manifest.read_text()
        version=re.search(r'versionName="([^"]+)"',m)[1]
        m=m.replace('package="pro.yunin.schoolbell"',f'package="{pkg}"').replace('android:name=".', 'android:name="pro.yunin.schoolbell.').replace('pro.yunin.schoolbell.updates',pkg+'.updates')
        if sid!='10': m=m.replace('android:label="Школьный звонок','android:label="Школьный звонок №'+sid)
        manifest.write_text(m)
        gradle=stage/'app/build.gradle';gradle.write_text(gradle.read_text().replace("applicationId 'pro.yunin.schoolbell'",f"applicationId '{pkg}'"))
        subprocess.run(['sh','build-local.sh'],cwd=stage,check=True)
        apk=stage/f'deliver/SchoolBell_Android_v{version}.apk'
        report=subprocess.check_output([str(tools/'apksigner'),'verify','--print-certs',str(apk)],text=True)
        assert f'certificate SHA-256 digest: {cert}' in report, 'Signing certificate differs from permanent release key!'
        badging=subprocess.check_output([str(tools/'aapt2'),'dump','badging',str(apk)],text=True)
        assert f"package: name='{pkg}'" in badging and f"versionName='{version}'" in badging,badging
        name=f'SchoolBell_Android_v{version}.apk' if sid=='10' else f'SchoolBell_{sid}_v{version}.apk'
        shutil.copyfile(apk,out/name);shutil.copyfile(apk,out/f'SchoolBell_{sid}.apk')
        print('VERIFIED',sid,pkg,cert,flush=True)
(out/'SchoolBell_Android_SHA256SUMS.txt').write_text(''.join(f'{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.name}\n' for p in sorted(out.glob('*.apk'))))
