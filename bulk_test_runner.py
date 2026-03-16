import os
import sys
import csv
from pathlib import Path
from dotenv import load_dotenv

# Load environment variables from .env before importing any module that reads them
load_dotenv(dotenv_path=Path(__file__).parent / ".env", override=True)

# Add project root to path so we can import modules
sys.path.append("e:/LLM_chat_results")
import test_code
from extended_codebleu import evaluate_file

DS_NAME_MAP = {
    "BMinusTree": "b_minus_tree",
    "BinarySearchTree": "binary_search_tree",
    "HashTable": "hash_table",
    "LinkedList": "linked_list",
    "Queue": "queue",
    "SkipList": "skiplist",
    "Stack": "stack"
}

def get_test_code_ds_type(ds_name):
    if ds_name == "queue": return "queue"
    if ds_name == "stack": return "stack"
    return "set"

def process_sample(model_name: str, ds_folder: str, sample_file: Path, results_dir: Path):
    ds_name = DS_NAME_MAP.get(ds_folder, ds_folder.lower())
    test_code_ds_type = get_test_code_ds_type(ds_name)
    test_code._CURRENT_DS_TYPE = test_code_ds_type

    sample_name = sample_file.stem
    sample_id = f"{model_name}_{ds_folder}_{sample_name}"

    try:
        with open(sample_file, "r", encoding="utf-8") as f:
            raw_text = f.read()
    except Exception as e:
        print(f"Failed to read {sample_file}: {e}")
        return None

    java_code = test_code._extract_java_code(raw_text)
    java_code = test_code._sanitize_code(java_code, "conc")
    test_code._write_code(java_code, "conc")

    compilation_status = "fail"
    consistency_status = "none"
    lf_semantic = "none"
    lf_syntax = "unknown"
    pipeline_status = "fail"

    log_file = str(results_dir / "bulk_test_log.txt")

    # Stage 2: Compilation
    c = test_code._compile(timeout_seconds=120)
    
    if c.returncode == 0:
        compilation_status = "pass"
        pipeline_status = "compile_pass"

        # Stage 3: Consistency
        b1 = test_code._run_bench("conc", timeout_seconds=15)
        out1 = (b1.stdout or "") + (b1.stderr or "")
        passed_sanity = (b1.returncode == 0) and ("Sanity Test Passed" in out1)

        if passed_sanity:
            consistency_status = "pass"
            pipeline_status = "consistency_pass"
            lf_syntax = test_code.classify_lock_syntax(java_code, log_file)

            # Stage 4: Inject Victim and Test Lock Freedom
            instrumented_code = test_code._inject_victim_sleep(java_code, ds_type=test_code_ds_type)
            test_code._write_code(instrumented_code, "conc")

            c2 = test_code._compile(timeout_seconds=120)
            if c2.returncode != 0:
                # Log the instrumented-compile error so it's visible in the per-DS log
                with open(log_file, "a", encoding="utf-8") as _lf:
                    _lf.write(
                        f"[STAGE4 COMPILE ERROR] Instrumented compile failed for {sample_id}:\n"
                        f"{c2.stdout or '<no output>'}\n\n"
                    )
                lf_semantic = "error"
            else:
                b2 = test_code._run_bench("conc_victim", timeout_seconds=30)
                out2 = (b2.stdout or "") + (b2.stderr or "")
                passed2 = "Sanity Test Passed" in out2

                # Check LockFreedomTest as fallback
                b3 = test_code._run_lock_freedom_test()
                out3 = (b3.stdout or "") + (b3.stderr or "")
                passed3 = "RESULT: true" in out3 or "SUCCESS" in out3 or "Lock-freedom test passed" in out3

                if passed2 or passed3:
                    lf_semantic = "lock-free"
                    pipeline_status = "fully_pass"
                else:
                    lf_semantic = "blocking"

    # Restore the original (non-instrumented) code and recompile so that
    # compiled .class files match the source before CodeBLEU evaluation.
    test_code._write_code(java_code, "conc")
    test_code._compile(timeout_seconds=120)

    cb_result = evaluate_file(
        java_file=test_code.CONCURRENT_DS_PATH,
        ds_name=ds_name,
        use_llm_judge=True,
        approach="zero_shot",
        test_results={
            "sanity_status": consistency_status,
            "lock_freedom_status": lf_semantic,
            "lock_syntax_status": lf_syntax
        }
    )

    return {
        "SampleID": sample_id,
        "DataStructure": ds_folder,
        "SampleIdx": sample_name.replace("sample", ""),
        "Stage2_Compilation": compilation_status,
        "Stage3_Consistency": consistency_status,
        "Stage4_LockFreedom_Semantic": lf_semantic,
        "Stage4_LockFreedom_Syntax": lf_syntax,
        "Pipeline_Status": pipeline_status,
        "CB_Layer1_CodeBLEU": cb_result.get("multi_ref_cb_score", 0.0),
        "CB_Layer2_Structural": cb_result.get("structural_patterns_score", 0.0),
        "CB_Layer3_API": cb_result.get("annotation_score", 0.0),
        "CB_Layer4_Concurrency": cb_result.get("concurrency_score", 0.0),
        "CB_Layer5_LLMJudge": cb_result.get("llm_judge_score", 0.0),
        "CB_Combined": cb_result.get("combined_score", 0.0),
        "CB_IsCorrectDS": cb_result.get("is_correct_ds", False),
        "CB_LLMVerdict": cb_result.get("llm_judge_verdict", ""),
        "CB_LLMReason": cb_result.get("llm_judge_reason", "")
    }

def process_all_models():
    base_dir = Path("e:/LLM_chat_results/generated_codes")
    results_base = Path("e:/LLM_chat_results/results")

    headers = ["SampleID", "DataStructure", "SampleIdx", "Stage2_Compilation", 
               "Stage3_Consistency", "Stage4_LockFreedom_Semantic", "Stage4_LockFreedom_Syntax", 
               "Pipeline_Status", "CB_Layer1_CodeBLEU", "CB_Layer2_Structural", "CB_Layer3_API", 
               "CB_Layer4_Concurrency", "CB_Layer5_LLMJudge", "CB_Combined", "CB_IsCorrectDS", 
               "CB_LLMVerdict", "CB_LLMReason"]

    if not base_dir.exists():
        print(f"Directory {base_dir} does not exist.")
        return

    for model_path in base_dir.iterdir():
        if not model_path.is_dir() or model_path.name.startswith("__"):
            continue
            
        model_name = model_path.name
        model_results = []
        print(f"Processing Model: {model_name}")

        data_structures = DS_NAME_MAP.keys()
        
        for ds_folder in data_structures:
            ds_path = base_dir / model_name / ds_folder # Construct ds_path based on model_name and ds_folder
            if not ds_path.is_dir():
                continue
                
            out_dir = results_base / model_name / ds_folder
            out_dir.mkdir(parents=True, exist_ok=True)
            csv_path = out_dir / f"{ds_folder}_results.csv"

            with open(csv_path, "w", newline="", encoding="utf-8") as f:
                writer = csv.DictWriter(f, fieldnames=headers)
                writer.writeheader()

                # Process all sampleX.txt
                for sample_file in ds_path.glob("sample*.txt"):
                    print(f"  Testing {ds_folder} -> {sample_file.name}")
                    res = process_sample(model_name, ds_folder, sample_file, out_dir)
                    if res:
                        writer.writerow(res)
                        f.flush()
                        model_results.append(res)
                        
        # Save summary
        summary_path = results_base / model_name / "summary.md"
        with open(summary_path, "w", encoding="utf-8") as f:
            f.write(f"# Summary for {model_name}\n\n")
            f.write("| Data Structure | Total | Compiled | Consistent | Lock-Free Semantic | Lock-Free Syntax |\n")
            f.write("|---|---|---|---|---|---|\n")
            
            ds_grouped = {}
            for row in model_results:
                ds = row["DataStructure"]
                if ds not in ds_grouped:
                    ds_grouped[ds] = {"total":0, "comp":0, "cons":0, "lf_sem":0, "lf_syn":0}
                ds_grouped[ds]["total"] += 1
                if row["Stage2_Compilation"] == "pass": ds_grouped[ds]["comp"] += 1
                if row["Stage3_Consistency"] == "pass": ds_grouped[ds]["cons"] += 1
                if row["Stage4_LockFreedom_Semantic"] == "lock-free": ds_grouped[ds]["lf_sem"] += 1
                if row["Stage4_LockFreedom_Syntax"] == "lock-free": ds_grouped[ds]["lf_syn"] += 1
                
            for ds, counts in ds_grouped.items():
                f.write(f"| {ds} | {counts['total']} | {counts['comp']} | {counts['cons']} | {counts['lf_sem']} | {counts['lf_syn']} |\n")

if __name__ == "__main__":
    process_all_models()
