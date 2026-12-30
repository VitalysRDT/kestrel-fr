#!/usr/bin/env python3
"""File durable des pushs de Kestrel FR. Pas de serveur entrant ni de runner public."""
import argparse
import datetime
import fcntl
import hashlib
import json
import os
import plistlib
import zipfile
from pathlib import Path
import re
import shutil
import sqlite3
import subprocess
import sys
import tempfile
import time
from concurrent.futures import ThreadPoolExecutor

REPO = "VitalysRDT/kestrel-fr"
REMOTE = "https://github.com/" + REPO + ".git"
OWNER = 36591060
MAIN = "refs/heads/main"
HOME = Path.home()
STATE = HOME / "Library/Application Support/Altorbe/Kestrel-Releases"
CACHE = HOME / "Library/Caches/fr.altorbe.kestrel.releases"
SRC = CACHE / "source"
LOG = HOME / "Library/Logs/Kestrel-Releases"
HERE = Path(__file__).resolve().parent
CERT = "5037db4e868be01482cedd296ab1aa63e5032ffe3e32aa5b126e6b1e7dceb6bf"
EVENTS = {"push", "force_push", "branch_creation", "pr_merge", "merge_queue_merge"}
APPLE = ["Kestrel-FR-Mac.dmg", "Kestrel-FR-iOS.ipa", "Kestrel-FR-iOS-VPN.ipa"]

def log(text):
    print(datetime.datetime.now().astimezone().isoformat(timespec="seconds"), text, flush=True)

def command(*args, cwd=None, timeout=120, env=None, output=None):
    # Pas de shell. Ne jamais mettre un jeton ou un mot de passe dans argv.
    proc = subprocess.run([str(a) for a in args], cwd=cwd, env=env, timeout=timeout,
                          stdin=subprocess.DEVNULL, stdout=output or subprocess.PIPE,
                          stderr=subprocess.STDOUT, text=True)
    if proc.returncode:
        reason = "" if output or args[0] == "security" else (proc.stdout or "")[-450:]
        raise RuntimeError(f"{Path(args[0]).name} ({proc.returncode}) {reason}")
    return (proc.stdout or "").strip()

def api(path):
    return json.loads(command("gh", "api", "repos/" + REPO + "/" + path))

def pages(path):
    # Les curseurs de pagination sont fournis par GitHub, pas des numéros de page.
    data = command("gh", "api", "--paginate", "--slurp",
                   f"repos/{REPO}/{path}?per_page=100", timeout=240)
    return [item for batch in json.loads(data) for item in batch]

def sha_ok(sha):
    return bool(re.fullmatch("[0-9a-f]{40}", sha or "") and sha != "0"*40)

def database(path):
    db = sqlite3.connect(path, timeout=10)
    db.row_factory = sqlite3.Row
    db.executescript("""
        CREATE TABLE IF NOT EXISTS metadata(k TEXT PRIMARY KEY,v TEXT NOT NULL);
        CREATE TABLE IF NOT EXISTS jobs(
            num INTEGER PRIMARY KEY,event TEXT UNIQUE NOT NULL,ref TEXT NOT NULL,
            sha TEXT NOT NULL,status TEXT DEFAULT 'pending',attempt INTEGER DEFAULT 0,
            next REAL DEFAULT 0, url TEXT);
        CREATE TABLE IF NOT EXISTS trusted(sha TEXT PRIMARY KEY);
    """)
    return db

def meta(db, key, fallback=""):
    row = db.execute("SELECT v FROM metadata WHERE k=?",(key,)).fetchone()
    return row[0] if row else fallback

def put(db,key,value):
    db.execute("INSERT OR REPLACE INTO metadata VALUES (?,?)",(key,str(value)))

def queue(db,event,ref,sha):
    if not sha_ok(sha) or db.execute("SELECT 1 FROM jobs WHERE event=?",(event,)).fetchone():
        return
    num = int(meta(db,"number"))+1
    db.execute("INSERT INTO jobs(num,event,ref,sha) VALUES(?,?,?,?)",(num,event,ref,sha))
    put(db,"number",num)
    log(f"#{num} en attente · {ref} · {sha[:10]}")

def observe(db,activities,tags,bootstrap=None):
    """Un identifiant d’activité par push, même si le SHA a déjà été publié."""
    with db:
        initial = not meta(db,"initialized")
        if initial and bootstrap is None:
            raise RuntimeError("Initialisation nécessaire")
        if initial:
            put(db,"number",bootstrap)
        for a in sorted(activities,key=lambda x:int(x["id"])):
            aid,ref,sha = int(a["id"]),a.get("ref",""),a.get("after","")
            event = "activity:"+str(aid)
            if db.execute("SELECT 1 FROM metadata WHERE k=?",(event,)).fetchone():
                continue
            put(db,event,1)
            if a["activity_type"] not in EVENTS or not ref.startswith("refs/heads/") or not sha_ok(sha):
                continue
            if (a.get("actor") or {}).get("id") != OWNER:
                if not initial: log("Push écarté : auteur non autorisé, activité "+str(aid))
                continue
            db.execute("INSERT OR IGNORE INTO trusted VALUES (?)",(sha,))
            if not initial: queue(db,event,ref,sha)
        previous = json.loads(meta(db,"tags","{}"))
        # Aucune exécution de code provenant d'un tag seul ou d'une PR non fusionnée.
        seen = {}
        for ref,sha in sorted(tags.items()):
            if not ref.startswith("refs/tags/") or ref.startswith("refs/tags/build-") or not sha_ok(sha):
                continue
            if not db.execute("SELECT 1 FROM trusted WHERE sha=?",(sha,)).fetchone():
                continue
            seen[ref]=sha
            if not initial and previous.get(ref)!=sha:
                queue(db,"tag:"+str(int(meta(db,"number"))+1)+":"+ref,ref,sha)
        put(db,"tags",json.dumps(seen))
        put(db,"initialized",1)
        put(db,"last_poll",int(time.time()))

def get_tags():
    out=command("git","ls-remote","--tags",REMOTE)
    tags={}
    for row in out.splitlines():
        sha,ref=row.split("\t")
        if ref.endswith("^{}"): tags[ref[:-3]]=sha
        else: tags.setdefault(ref,sha)
    return tags

def poll(db,init=False):
    if not meta(db,"initialized") and not init:
        raise RuntimeError("Exécutez install.sh avant de démarrer")
    # Relire une page de recouvrement pour absorber le délai d'indexation.
    activities=api("activity?per_page=100")
    if len(activities)==100 and not meta(db,"activity:"+str(activities[-1]["id"])):
        activities=pages("activity")
    start=None
    if not meta(db,"initialized"):
        if int(command("gh","api","user","--jq",".id"))!=OWNER:
            raise RuntimeError("Mauvais compte GitHub")
        existing=pages("releases")
        start=max([3]+[int(m[1]) for r in existing
                       if (m:=re.match(r"build-(\d+)-",r["tag_name"]))])
        tip=api("commits/main")["sha"]
        if not any(a.get("after")==tip for a in activities):
            raise RuntimeError("GitHub n’a pas encore indexé main")
    observe(db,activities,get_tags(),start)

def setup_source(sha):
    if not SRC.exists():
        command("git","clone","--no-tags","--no-checkout",REMOTE,SRC,timeout=300)
    if SRC.is_symlink() or command("git","remote","get-url","origin",cwd=SRC)!=REMOTE:
        raise RuntimeError("Dossier de compilation inattendu")
    command("git","fetch","--no-tags","origin",sha,cwd=SRC,timeout=300)
    command("git","checkout","--force","--detach",sha,cwd=SRC)
    command("git","clean","-ffd",cwd=SRC)
    if command("git","rev-parse","HEAD",cwd=SRC)!=sha:
        raise RuntimeError("Mauvais commit")
    for name in ("build","Mac/.build","Mac/build","Android/app/build","build/packages"):
        if (SRC/name).is_symlink(): raise RuntimeError("Lien de compilation refusé")
    # Le build 4 et les versions antérieures partageaient le même DerivedData.
    # Le nettoyage vise uniquement notre copie de compilation, jamais une app installée.
    for variant in ("ipa","ipa-full"):
        product=SRC/f"build/{variant}/Build/Products/Release-iphoneos/MobileDive.app"
        if product.is_dir():
            if product.resolve()!=SRC.resolve()/product.relative_to(SRC):
                raise RuntimeError("Produit Xcode hors du cache")
            shutil.rmtree(product)
    out=SRC/"build/packages"
    if out.exists(): shutil.rmtree(out)
    out.mkdir(parents=True)
    return out

def environment(n,main):
    env={k:os.environ[k] for k in ("HOME","PATH","TMPDIR","USER","LOGNAME","LANG","JAVA_HOME","ANDROID_HOME","DEVELOPER_DIR") if k in os.environ}
    env.update(KESTREL_BUILD=str(n+1),KESTREL_VERSION="0.1."+str(n),
               KESTREL_PREVIEW="false" if main else "true",
               FLIGHT_FETCH_LOCKED="1",JOBS="4",GIT_TERMINAL_PROMPT="0")
    return env

def verify_ios(file,n,full):
    expected={"DiveControls.appex"}
    if full: expected.add("MobileDiveRoute.appex")
    with zipfile.ZipFile(file) as z:
        names=z.namelist()
        apps={path.split("/")[3] for path in names
              if path.startswith("Payload/Kestrel.app/PlugIns/") and path.count("/")>=4}
        if apps!=expected or z.testzip() is not None:
            raise RuntimeError(f"Extensions iOS incorrectes dans {file.name}")
        for name in names:
            if name.endswith((".mobileprovision",".p12",".p8",".mobiledevicepairing")):
                raise RuntimeError("Contenu privé refusé")
        for sub in [""]+["PlugIns/"+part+"/" for part in expected]:
            info=plistlib.loads(z.read("Payload/Kestrel.app/"+sub+"Info.plist"))
            if str(info["CFBundleVersion"])!=str(n+58):
                raise RuntimeError("Numéro iOS incorrect")

def build(job,folder):
    n,sha,main=job["num"],job["sha"],job["ref"]==MAIN
    if shutil.disk_usage(CACHE).free < 3*1024**3:
        raise RuntimeError("Moins de 3 Gio disponibles sur le Mac")
    out=setup_source(sha)
    env=environment(n,main)
    project=SRC/"iOS/project.yml"
    text,count=re.subn(r"(?m)^(    CURRENT_PROJECT_VERSION: )\d+$",
                       lambda m:m[1]+str(n+58),project.read_text())
    if count!=1: raise RuntimeError("Numéro de build Apple introuvable")
    project.write_text(text)
    def run(label,*args):
        log(f"#{n} {label}")
        with (LOG/f"{n}-{label}.log").open("w") as stream:
            command(*args,env=env,cwd=SRC,timeout=4200,output=stream)
    run("tests","make","test")
    with ThreadPoolExecutor(3) as pool:
        tasks=[pool.submit(run,kind,"bash","Tools/package-fr.sh",kind) for kind in ("mac","ios")]
        tasks.append(pool.submit(run,"android","Android/gradlew","-p","Android","--no-daemon","testDebugUnitTest","assembleRelease"))
        for task in tasks: task.result()
    verify_ios(out/APPLE[1],n,False)
    verify_ios(out/APPLE[2],n,True)
    unsigned=SRC/"Android/app/build/outputs/apk/release/app-release-unsigned.apk"
    if not unsigned.is_file() or unsigned.is_symlink(): raise RuntimeError("APK manquant")
    package="fr.altorbe.kestrel" if main else "fr.altorbe.kestrel.preview"
    badging=command("aapt","dump","badging",unsigned)
    if not badging.startswith(f"package: name='{package}' versionCode='{n+1}'"):
        raise RuntimeError("Identité ou numéro de l’APK incorrect")
    with tempfile.TemporaryDirectory(dir=STATE) as tmp:
        tmp=Path(tmp)
        for name in APPLE:
            if not (out/name).is_file() or (out/name).is_symlink(): raise RuntimeError(name)
            shutil.copyfile(out/name,tmp/name)
        apk=tmp/("Kestrel-FR-Android.apk" if main else "Kestrel-FR-Android-preview.apk")
        sign_env=env.copy()
        if main:
            key=STATE.parent/"Kestrel-Android/release.p12"
            sign_env["KS_PASS"]=command("security","find-generic-password","-a","Kestrel","-s","fr.altorbe.kestrel.android.signing","-w",timeout=30)
        else:
            key=tmp/"preview.p12"
            sign_env["KS_PASS"]=os.urandom(32).hex()
            command("keytool","-genkeypair","-alias","kestrel","-keystore",key,"-storetype","PKCS12",
                    "-storepass:env","KS_PASS","-keypass:env","KS_PASS","-keyalg","RSA","-keysize","3072",
                    "-validity","3650","-dname","CN=Kestrel FR Preview",env=sign_env)
        command("apksigner","sign","--ks",key,"--ks-key-alias","kestrel","--ks-pass","env:KS_PASS",
                "--v4-signing-enabled","false","--out",apk,unsigned,env=sign_env)
        del sign_env["KS_PASS"]
        cert=command("apksigner","verify","--print-certs",apk,env=env)
        if main and CERT not in cert: raise RuntimeError("Certificat Android inattendu")
        if not main: key.unlink()
        files=[apk.name]+APPLE
        sums="".join(f"{digest(tmp/name)}  {name}\n" for name in files)
        (tmp/"SHA256SUMS.txt").write_text(sums)
        tmp.rename(folder)

def digest(file):
    return hashlib.sha256(file.read_bytes()).hexdigest()

def tag_for(job):
    return f"build-{job['num']}-{job['sha'][:10]}"

def release(tag):
    # Inclut les brouillons de l’utilisateur connecté, même après une coupure réseau.
    return next((r for r in pages("releases") if r["tag_name"]==tag),None)

def wait_for_draft(tag):
    # GitHub can briefly serve the pre-creation list to an authenticated caller.
    for seconds in (1, 2, 4, 8, 15):
        time.sleep(seconds)
        draft = release(tag)
        if draft is not None:
            return draft
    raise RuntimeError("Brouillon GitHub pas encore visible")

def publish(job,folder):
    tag,sha=tag_for(job),job["sha"]
    main=job["ref"]==MAIN
    apk="Kestrel-FR-Android.apk" if main else "Kestrel-FR-Android-preview.apk"
    files=[apk]+APPLE
    checks="".join(f"{digest(folder/name)}  {name}\n" for name in files)
    if (folder/"SHA256SUMS.txt").read_text()!=checks:
        raise RuntimeError("Paquets locaux modifiés")
    files.append("SHA256SUMS.txt")
    hashes={f:"sha256:"+digest(folder/f) for f in files}
    def gh(*args):
        return command("gh","release",*args,"--repo",REPO,cwd=folder,timeout=900)
    def same(record):
        if not record or record["target_commitish"]!=sha:
            raise RuntimeError("Cible de release incorrecte")
        return {a["name"]:a.get("digest") for a in record["assets"] if a["state"]=="uploaded"}==hashes
    record=release(tag)
    if not record:
        note=(HERE/"notes.md").read_text().replace("@SHA@",sha).replace("@APK@",apk)
        if not main: note+="\nPréversion Android indépendante, signée avec une clé temporaire.\n"
        gh("create",tag,"--draft","--target",sha,"--title",f"Kestrel FR · build {job['num']}","--notes",note)
        record=wait_for_draft(tag)
    valid=same(record)
    if record["draft"]:
        if not valid:
            # Une tentative interrompue peut déjà avoir téléversé certains fichiers.
            good={a["name"] for a in record["assets"] if a["state"]=="uploaded" and
                  a["name"] in hashes and a.get("digest")==hashes[a["name"]]}
            missing=[name for name in files if name not in good]
            # Avoid competing large uploads on the Mac’s upstream link (HTTP 408).
            for name in missing: gh("upload",tag,name,"--clobber")
            for seconds in (0, 2, 4, 8):
                time.sleep(seconds)
                if same(api("releases/"+str(record["id"]))): break
            else: raise RuntimeError("Empreintes distantes incorrectes")
        latest=main and api("commits/main")["sha"]==sha
        flags=["--latest"] if latest else ["--latest=false"]
        if not main: flags.append("--prerelease")
        gh("edit",tag,"--draft=false",*flags)
    final=api("releases/tags/"+tag)
    if final["draft"] or not same(final) or final["prerelease"]==main:
        raise RuntimeError("Vérification de la publication impossible")
    return final["html_url"]

def process(db):
    # Ne jamais perdre un push quand la machine se met en veille en pleine compilation.
    while True:
        job=db.execute("SELECT * FROM jobs WHERE status!='done' AND next<=? ORDER BY num LIMIT 1",(time.time(),)).fetchone()
        if not job: return
        n=job["num"]
        folder=STATE/tag_for(job)
        with db: db.execute("UPDATE jobs SET status='building',attempt=attempt+1 WHERE num=?",(n,))
        try:
            if not folder.exists(): build(job,folder)
            with db: db.execute("UPDATE jobs SET status='publishing' WHERE num=?",(n,))
            log(f"#{n} publication")
            url=publish(job,folder)
        except Exception as exc:
            delay=min(3600,60*2**min(job["attempt"],6))
            with db: db.execute("UPDATE jobs SET status='retry',next=? WHERE num=?",(time.time()+delay,n))
            log(f"#{n} nouvelle tentative dans {delay}s : {exc}")
            continue
        with db: db.execute("UPDATE jobs SET status='done',url=?,next=0 WHERE num=?",(url,n))
        log(f"#{n} vérifié : {url}")
        shutil.rmtree(folder,ignore_errors=True)
        for path in LOG.glob("*-*.log"):
            if path.name.split("-")[0].isdigit() and path.stat().st_mtime<time.time()-30*86400:
                path.unlink(missing_ok=True)

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("operation",choices=["init","run","status","retry"])
    args=parser.parse_args()
    os.umask(0o077)
    for p in (STATE,CACHE,LOG):p.mkdir(parents=True,exist_ok=True)
    db=database(STATE/"queue.sqlite")
    if args.operation=="status":
        print("Dernier relevé :",datetime.datetime.fromtimestamp(float(meta(db,"last_poll","0"))))
        for row in db.execute("SELECT num,status,ref,substr(sha,1,10),attempt,url FROM jobs ORDER BY num DESC LIMIT 15"):
            print(*row)
        return
    with (STATE/"lock").open("a") as lock:
        try: fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
        except BlockingIOError: return
        if args.operation=="init":
            poll(db,True)
            log("Surveillance initialisée, dernier numéro : "+meta(db,"number"))
            return
        if args.operation=="retry":
            with db: db.execute("UPDATE jobs SET next=0 WHERE status='retry'")
        poll(db)
        process(db)

if __name__=="__main__":
    try: main()
    except Exception as e:
        log(f"Erreur de surveillance : {e}")
        sys.exit(1)
