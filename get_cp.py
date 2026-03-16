import subprocess
import os
import sys
from pathlib import Path

# Need to provide the full path to Maven on Windows in subprocess
mvn_paths = [
    os.path.expanduser("~") + "\\apache-maven-3.9.6\\bin\\mvn.cmd",
    "C:\\Program Files\\apache-maven-3.9.4\\bin\\mvn.cmd",
    "mvn.cmd"
]

proj = Path('e:/LLM_chat_results/ConcurrentTesting')

for mvn in mvn_paths:
    try:
        res = subprocess.run([mvn, "dependency:build-classpath"], cwd=str(proj), capture_output=True, text=True)
        if res.returncode == 0:
            lines = res.stdout.split('\n')
            for line in lines:
                if not line.startswith('[') and not line.startswith('Download') and len(line) > 10 and '.jar' in line:
                    with open('cp.txt', 'w', encoding='utf-8') as f:
                        f.write(line.strip())
                    print("Classpath saved.")
                    sys.exit(0)
    except FileNotFoundError:
        pass
print("Failed to get classpath.")
