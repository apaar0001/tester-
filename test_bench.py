import sys
sys.path.append('e:/LLM_chat_results')
import test_code
from pathlib import Path
import glob

test_code._CURRENT_DS_TYPE = 'set'
model = 'Gemini'
ds = 'HashTable'

passed = 0
total = 0

for sample_file in glob.glob(f'e:/LLM_chat_results/generated_codes/{model}/{ds}/sample*.txt'):
    total += 1
    print(f"Testing {sample_file}")
    with open(sample_file, 'r', encoding='utf-8') as f:
        text = f.read()

    code = test_code._extract_java_code(text)
    code = test_code._sanitize_code(code, "conc")
    test_code._write_code(code, 'conc')

    c = test_code._compile(timeout_seconds=60)
    if c.returncode == 0:
        b = test_code._run_bench('conc', timeout_seconds=15)
        out = (b.stdout or '') + (b.stderr or '')
        if b.returncode == 0 and "Sanity Test Passed" in out:
            print(f"  [PASS] {sample_file}")
            passed += 1
        else:
            print(f"  [FAIL] {sample_file} - RC: {b.returncode}")
            if "Timeout" not in out:
                 lines = out.strip().split('\n')
                 print("    " + lines[-1] if lines else out)
    else:
        print(f"  [COMPILE FAIL] {sample_file}")

print(f"Total: {total}, Passed: {passed}")
