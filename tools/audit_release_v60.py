"""Read-only local source audit. Does not call Firebase or touch the phone."""
import argparse, json, re, shutil, subprocess, sys, zipfile, io, csv
from pathlib import Path
from datetime import datetime
ROOT=Path(__file__).resolve().parents[1]

def execute(args):
    try:
        p=subprocess.run(args,cwd=ROOT,capture_output=True,text=True,encoding='utf-8',errors='replace')
        return p.returncode,p.stdout+'\n'+p.stderr
    except OSError as e:
        return None,str(e)

def tap_stats(out):
    result={}
    for label in ('tests','pass','fail','cancelled','skipped','todo'):
        matches=re.findall(r'^# '+label+r' (\d+)\s*$',out,re.M)
        result[label]=int(matches[-1]) if matches else None
    result['failed_checks']=[re.sub(r'^not ok \d+ - ','',x) for x in out.splitlines() if x.startswith('not ok ')]
    return result

def read_integration(path):
    expected={'StartupNavigation','PhotoCache','DirectoryNetworkOffline','ListScrollSearch','BackgroundRecovery','MemoryCpu','AdaptivePrefetch'}
    with zipfile.ZipFile(path) as z:
        if z.testzip() is not None: raise ValueError('Corrupt integration ZIP')
        stages=list(csv.DictReader(io.StringIO(z.read('stage-results.csv').decode('utf-8-sig'))))
        if len(stages)!=7 or {r['Stage'] for r in stages}!=expected: raise ValueError('Unexpected stage set')
        for r in stages:
            name=r['Archive']
            if not name: continue
            if name not in z.namelist(): raise ValueError('Missing child archive')
            with zipfile.ZipFile(io.BytesIO(z.read(name))) as child:
                if child.testzip() is not None or 'SUMMARY.txt' not in child.namelist(): raise ValueError('Invalid child archive')
        return {'archive':Path(path).name,'stages':stages,'all_stages_completed':all(r['Status']=='COMPLETED_REVIEW_REQUIRED' and r['ExitCode']=='0' for r in stages),'note':'Execution evidence only. Existing report is not a new device test or proof of release readiness.'}

def main():
    p=argparse.ArgumentParser();p.add_argument('--out',required=True);p.add_argument('--integration-report');a=p.parse_args()
    dest=Path(a.out);dest.mkdir(parents=True,exist_ok=True)
    tests=sorted(str(x.relative_to(ROOT)) for x in (ROOT/'tools').glob('*.test.cjs'))
    rc,out=execute(['node','--test',*tests]); source={'exit_code':rc,**tap_stats(out)}
    rc,room=execute([sys.executable,str(ROOT/'tools/v59_room_migration_test.py')]); migration={'exit_code':rc,'tests':re.findall(r'Ran (\d+) tests?',room),'status':'PASSED' if rc==0 else 'FAILED_OR_UNAVAILABLE'}
    backend=[]; errors=[]
    for f in sorted((ROOT/'functions').glob('*.js')):
        code,_=execute(['node','--check',str(f)]);backend.append(code)
        if code!=0:errors.append(f.name)
    ar,raw=execute(['node','-e','console.log(JSON.stringify(require("./tools/audit_client_firestore_access.cjs").runAudit()))'])
    try: access=json.loads(raw.strip()) if ar==0 else None
    except ValueError:access=None
    report={'version':'V60','source_tests':source,'sqlite_migration':migration,'backend_syntax':{'checked':len(backend),'failed_or_unavailable':errors},'client_firestore_source_scan':None if access is None else {'blockers':access['blockers'],'review_count':len(access['review'])},'integration':None,'certification':'NOT_CERTIFIED','unverified':['Android release build/signing and production App Check','full functional and security runtime regression','real large-directory and bilingual Android workloads','cold offline session','battery/thermal and endurance','production backend capacity']}
    if a.integration_report:
        try:report['integration']=read_integration(a.integration_report)
        except Exception as e:report['integration']={'error':type(e).__name__+': '+str(e)}
    (dest/'host-audit.json').write_text(json.dumps(report,indent=2,ensure_ascii=False),encoding='utf-8')
    print('V60 source tests:',source['pass'],'passed,',source['fail'],'failed; SQLite:',migration['status'],'; JS syntax failures:',len(errors))
    print('Certification: NOT_CERTIFIED. Review host-audit.json and the audit document.')
    # Do not conflate audit completion with release readiness; preserve nonzero for missing tools or failed checks.
    return 0 if source['exit_code']==0 and rc==0 and not errors and access is not None and not access['blockers'] else 2
if __name__=='__main__':sys.exit(main())
