"""Run from the repository root on macOS after assembling the Android APK."""
import tempfile
from pathlib import Path
import subprocess,json,re
s=Path('iOS/App/Planner/SharedMemory.swift').read_text()
s=s[s.index('    nonisolated static let rules'):s.index('    static let off')]
swift='import Foundation\nenum SharedMemory {\n'+s+'}\n'+Path('iOS/App/TypingLayout.swift').read_text()+Path('iOS/App/Planner/PlanPrompt.swift').read_text()+'''
struct PlanStep {var line=""; var told:String?}
enum PlanExecutor { enum Outcome { case did, already, held, unsure; var note:String { "" } } }
print(PlanPrompt.rules(typing:TypingLayout(id: TypingLayout.defaultID,name:"",keys:[:]).instructions),terminator:"")
'''
with tempfile.TemporaryDirectory() as folder:
    file = Path(folder)/'compare.swift'
    file.write_text(swift)
    actual = subprocess.check_output(['swift',str(file)])
j=Path('Android/app/build/generated/source/buildConfig/release/fr/altorbe/kestrel/BuildConfig.java').read_text()
android=json.loads(re.search('IOS_LIVE_RULES = (".*");',j)[1]).encode()
assert actual==android,(len(actual),len(android))
print('Swift / Kotlin identical bytes:',len(actual))
