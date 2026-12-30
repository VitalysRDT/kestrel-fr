"""Tests locaux de la file, du filtrage et de la reprise, sans connexion réseau."""
import tempfile
import unittest
import zipfile
import plistlib
from pathlib import Path
from unittest.mock import patch

import agent


def push(i, sha=None, ref=agent.MAIN, actor=agent.OWNER, kind="push"):
    return {"id":i, "after":sha or ("%040x" % i), "actor":{"id":actor},
            "ref":ref, "activity_type":kind}


class LocalRelease(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root=Path(self.temp.name)
        self.dbpath=self.root/"queue"
        self.db=agent.database(self.dbpath)
        self.addCleanup(lambda:self.db.close())
        self.initial=push(1)
        agent.observe(self.db,[self.initial],{"refs/tags/v1":self.initial["after"]},3)

    def jobs(self):
        return list(self.db.execute("SELECT * FROM jobs ORDER BY num"))

    def test_sleep_restart_order_and_dedup(self):
        self.assertEqual([],self.jobs())
        updates=[push(4),push(3),push(2),self.initial]
        agent.observe(self.db,updates,{})
        self.db.close()
        self.db=agent.database(self.dbpath)
        agent.observe(self.db,updates,{})
        self.assertEqual([4,5,6],[job["num"] for job in self.jobs()])
        self.assertEqual([push(i)["after"] for i in (2,3,4)],[j["sha"] for j in self.jobs()])

    def test_distinct_ipa_variants(self):
        for full in (False,True):
            name=self.root/("full.ipa" if full else "standard.ipa")
            with zipfile.ZipFile(name,"w") as z:
                for part in ["","PlugIns/DiveControls.appex/"]+(["PlugIns/MobileDiveRoute.appex/"] if full else []):
                    z.writestr("Payload/Kestrel.app/"+part+"Info.plist",plistlib.dumps({"CFBundleVersion":"62"}))
            agent.verify_ios(name,4,full)
            with self.assertRaises(RuntimeError): agent.verify_ios(name,4,not full)
            with self.assertRaises(RuntimeError): agent.verify_ios(name,5,full)

    def test_ignore_untrusted_triggers(self):
        agent.observe(self.db,[push(2,actor=-1),push(3,ref="refs/pull/3/head"),push(4,kind="branch_deletion"),
                              push(5,sha="0"*40),push(6,sha="bad")],
                      {"refs/tags/build-1-x":self.initial["after"],"refs/tags/test":push(2)["after"]})
        self.assertEqual([],self.jobs())

    def test_force_push_and_branches(self):
        sha=self.initial["after"]
        agent.observe(self.db,[push(2,sha,kind="force_push"),push(3,sha,ref="refs/heads/new",kind="branch_creation"),
                               push(4,sha,kind="pr_merge")],{})
        self.assertEqual([agent.MAIN,"refs/heads/new",agent.MAIN],[j["ref"] for j in self.jobs()])
        self.assertEqual("true",agent.environment(5,False)["KESTREL_PREVIEW"])
        self.assertEqual("false",agent.environment(4,True)["KESTREL_PREVIEW"])

    def test_tags_and_automatic_release_loop(self):
        tags={"refs/tags/build-4-abc":self.initial["after"],"refs/tags/v2":self.initial["after"]}
        for _ in range(3): agent.observe(self.db,[],tags)
        self.assertEqual(["refs/tags/v2"],[j["ref"] for j in self.jobs()])

    def test_retry_publish_without_rebuild(self):
        agent.observe(self.db,[push(2)],{})
        with patch.object(agent,"STATE",self.root),patch.object(agent,"LOG",self.root), \
             patch.object(agent,"build",side_effect=lambda job,d:d.mkdir()) as build, \
             patch.object(agent,"publish",side_effect=[OSError("offline"),"public"]) as pub:
            agent.process(self.db)
            self.assertEqual("retry", self.jobs()[0]["status"])
            agent.process(self.db)
            self.assertEqual(1, pub.call_count)
            self.db.execute("UPDATE jobs SET next=0")
            agent.process(self.db)
            self.assertEqual(1,build.call_count)
            self.assertEqual("public",self.jobs()[0]["url"])
            self.assertEqual("done",self.jobs()[0]["status"])

    def test_delayed_draft(self):
        draft={"id":17,"draft":True}
        with patch.object(agent,"release",side_effect=[None,None,draft]), patch.object(agent.time,"sleep"):
            self.assertEqual(draft,agent.wait_for_draft("build-4-test"))

    @patch.object(agent.time,"sleep")
    def test_never_publish_incomplete_upload(self,sleep):
        agent.observe(self.db,[push(2)],{})
        job=self.jobs()[0]
        for file in agent.APPLE+["Kestrel-FR-Android.apk"]:
            (self.root/file).write_bytes(b"fixture")
        (self.root/"SHA256SUMS.txt").write_text("".join(
            f"{agent.digest(self.root/file)}  {file}\n"
            for file in ["Kestrel-FR-Android.apk"]+agent.APPLE))
        draft={"id":11,"target_commitish":job["sha"],"draft":True,"assets":[]}
        with patch.object(agent,"release",return_value=draft),patch.object(agent,"api",return_value=draft), \
             patch.object(agent,"command") as gh:
            with self.assertRaises(RuntimeError):
                agent.publish(job,self.root)
            expected=["Kestrel-FR-Android.apk"]+agent.APPLE+["SHA256SUMS.txt"]
            self.assertEqual([("upload",agent.tag_for(job),name,"--clobber") for name in expected],
                             [c.args[2:6] for c in gh.call_args_list])


if __name__=="__main__": unittest.main()
