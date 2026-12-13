
import os
import csv
import json
import asyncio
from pathlib import Path

import requests
import pandas as pd

from dotenv import load_dotenv
from google import genai

from ragas.llms import llm_factory
from ragas.embeddings import GoogleEmbeddings

from ragas.metrics.collections import (
    ContextPrecision,
    ContextRecall,
    Faithfulness,
    AnswerCorrectness,
)


# ============================================================
# 1. PROJECT CONFIGURATION
# ============================================================

BASE_DIR = Path(__file__).resolve().parent
RESULTS_DIR = BASE_DIR / "results"
DATASET_FILE = BASE_DIR / "test_cases.csv"

RESULTS_DIR.mkdir(exist_ok=True)

load_dotenv(BASE_DIR / ".env")

GOOGLE_API_KEY = os.getenv("GOOGLE_API_KEY")
RAGAS_MODEL = os.getenv("RAGAS_MODEL", "gemini-2.0-flash")
EMBEDDING_MODEL = os.getenv(
    "RAGAS_EMBEDDING_MODEL",
    "gemini-embedding-001"
)

API_BASE_URL = os.getenv(
    "API_BASE_URL",
    "http://localhost:8080"
).rstrip("/")

CONTRACT_ID = int(os.getenv("CONTRACT_ID", "4"))

if not GOOGLE_API_KEY:
    raise ValueError(
        "GOOGLE_API_KEY is missing. Check your .env file."
    )


# ============================================================
# 2. INITIALIZE GEMINI EVALUATION MODELS
# ============================================================

print("\nInitializing Gemini evaluator...")

google_client = genai.Client(api_key=GOOGLE_API_KEY)

evaluator_llm = llm_factory(
    RAGAS_MODEL,
    provider="google",
    client=google_client
)

evaluator_embeddings = GoogleEmbeddings(
    client=google_client,
    model=EMBEDDING_MODEL
)

# RAGAS metrics

context_precision_metric = ContextPrecision(
    llm=evaluator_llm
)

context_recall_metric = ContextRecall(
    llm=evaluator_llm
)

faithfulness_metric = Faithfulness(
    llm=evaluator_llm
)

answer_correctness_metric = AnswerCorrectness(
    llm=evaluator_llm,
    embeddings=evaluator_embeddings
)

print("Gemini evaluator initialized successfully.")


# ============================================================
# 3. LOAD THE TEST DATASET
# ============================================================


def load_test_cases():

    cases = []

    print("\nDataset path:", DATASET_FILE)

    # Check that the CSV file exists.
    if not DATASET_FILE.exists():
        raise FileNotFoundError(
            f"Dataset not found: {DATASET_FILE}"
        )

    # Check that the CSV file is not empty.
    if DATASET_FILE.stat().st_size == 0:
        raise ValueError("The test_cases.csv file is empty.")

    # Read the CSV using an explicit comma delimiter.
    # Do not use csv.Sniffer(): it can incorrectly detect
    # backslashes as escape characters.
    with open(
        DATASET_FILE,
        mode="r",
        encoding="utf-8-sig",
        newline=""
    ) as file:

        reader = csv.DictReader(
            file,
            delimiter=",",
            quotechar='"',
            escapechar=None,
            skipinitialspace=True
        )

        # Normalize column names.
        if reader.fieldnames is None:
            raise ValueError("The CSV file has no header.")

        reader.fieldnames = [
            name.strip().lstrip("\\").strip()
            for name in reader.fieldnames
        ]

        print("\nCSV columns detected:")
        print(reader.fieldnames)

        required_columns = {
            "case_id",
            "question",
            "reference",
            "expected_abstention",
            "expected_pages",
            "category"
        }

        actual_columns = set(reader.fieldnames)
        missing_columns = required_columns - actual_columns

        if missing_columns:
            raise ValueError(
                f"Missing CSV columns: {sorted(missing_columns)}. "
                "Expected header: "
                "case_id,question,reference,"
                "expected_abstention,expected_pages,category"
            )

        # Read each test case.
        for row in reader:

            # Clean whitespace and accidental trailing backslashes.
            row = {
                key: (value or "").strip().rstrip("\\").strip()
                for key, value in row.items()
                if key is not None
            }

            # Ignore completely empty rows.
            if not any(row.values()):
                continue

            # Validate mandatory values.
            for column in (
                "case_id",
                "question",
                "reference",
                "expected_abstention",
                "category"
            ):
                if not row.get(column):
                    raise ValueError(
                        f"Missing value in column '{column}' "
                        f"for case {row.get('case_id', 'UNKNOWN')}."
                    )

            # Convert expected_abstention into a Boolean.
            abstention_value = row["expected_abstention"].lower()

            if abstention_value not in {"true", "false"}:
                raise ValueError(
                    f"Invalid expected_abstention value "
                    f"for {row['case_id']}: {abstention_value}"
                )

            row["expected_abstention"] = (
                abstention_value == "true"
            )

            # Convert expected_pages into a list of integers.
            pages = row["expected_pages"]

            row["expected_pages"] = (
                [
                    int(page.strip())
                    for page in pages.split(";")
                    if page.strip()
                ]
                if pages else []
            )

            row["contract_id"] = CONTRACT_ID

            cases.append(row)

    if len(cases) != 29:
        print(
            f"WARNING: Expected 29 test cases, "
            f"but loaded {len(cases)}."
        )

    answerable = sum(
        not case["expected_abstention"]
        for case in cases
    )

    unanswerable = sum(
        case["expected_abstention"]
        for case in cases
    )

    print(f"\nLoaded {len(cases)} test cases successfully.")
    print(f"Answerable questions: {answerable}")
    print(f"Expected abstentions: {unanswerable}")

    return cases


# ============================================================
# 4. CALL THE SPRING BOOT EVALUATION ENDPOINT
# ============================================================

def call_backend(question):

    url = (
        f"{API_BASE_URL}/api/evaluation/contracts/"
        f"{CONTRACT_ID}/questions"
    )

    payload = {
        "question": question
    }

    # Create a session that ignores system proxy settings.
    # This is important for requests to localhost.
    with requests.Session() as session:

        session.trust_env = False

        response = session.post(
            url,
            json=payload,
            timeout=180
        )

        response.raise_for_status()

        return response.json()


# ============================================================
# 5. COLLECT ANSWERS FROM THE BACKEND
# ============================================================

def collect_backend_results(cases):

    collected_results = []

    print("\nCalling the Contract QA backend...")

    for index, case in enumerate(cases, start=1):

        question = case["question"]

        print(
            f"\n[{index}/{len(cases)}] "
            f"{case['case_id']}: {question}"
        )

        try:

            backend_response = call_backend(question)

            result = {
                "case_id": case["case_id"],
                "question": question,
                "reference": case["reference"],
                "expected_abstention": case["expected_abstention"],

                "answer": backend_response.get("answer", ""),

                "retrieved_contexts": (
                    backend_response.get("retrievedContexts") or []
                ),

                "citations": (
                    backend_response.get("citations") or []
                ),

                "abstained": bool(
                    backend_response.get("abstained", False)
                ),

                "expected_pages": case["expected_pages"],

                "error": None
            }

            collected_results.append(result)

            print("Answer:", result["answer"])
            print("Retrieved contexts:", len(result["retrieved_contexts"]))
            print("Abstained:", result["abstained"])

        except requests.RequestException as error:

            print("Backend request failed:", error)

            collected_results.append({
                "case_id": case["case_id"],
                "question": question,
                "reference": case["reference"],
                "expected_abstention": case["expected_abstention"],
                "answer": "",
                "retrieved_contexts": [],
                "citations": [],
                "abstained": False,
                "expected_pages": case["expected_pages"],
                "error": str(error)
            })

    return collected_results


# ============================================================
# 6. CALCULATE ONE RAGAS METRIC
# ============================================================

async def calculate_metric(metric, **kwargs):

    try:

        result = await metric.ascore(**kwargs)

        return {
            "score": result.value,
            "reason": getattr(result, "reason", None),
            "error": None
        }

    except Exception as error:

        print("Metric evaluation error:", error)

        return {
            "score": None,
            "reason": None,
            "error": str(error)
        }


# ============================================================
# 7. EVALUATE ANSWERABLE QUESTIONS WITH RAGAS
# ============================================================

async def evaluate_answerable_cases(results):

    ragas_results = []

    answerable_results = [
        result
        for result in results
        if not result["expected_abstention"]
    ]

    print("\nStarting RAGAS evaluation...")

    for index, item in enumerate(answerable_results, start=1):

        print(
            f"\nRAGAS [{index}/{len(answerable_results)}] "
            f"{item['case_id']}"
        )

        row = {
            "case_id": item["case_id"],
            "question": item["question"],
            "answer": item["answer"],
            "expected_abstention": item["expected_abstention"],
            "predicted_abstention": item["abstained"],
        }

        contexts = item["retrieved_contexts"]

        if contexts:

            precision = await calculate_metric(
                context_precision_metric,
                user_input=item["question"],
                retrieved_contexts=contexts,
                reference=item["reference"]
            )

            recall = await calculate_metric(
                context_recall_metric,
                user_input=item["question"],
                retrieved_contexts=contexts,
                reference=item["reference"]
            )

            faithfulness = await calculate_metric(
                faithfulness_metric,
                user_input=item["question"],
                response=item["answer"],
                retrieved_contexts=contexts
            )

        else:

            print("No retrieved contexts: retrieval metrics skipped.")

            precision = {
                "score": None,
                "reason": None,
                "error": "No retrieved contexts"
            }

            recall = {
                "score": None,
                "reason": None,
                "error": "No retrieved contexts"
            }

            faithfulness = {
                "score": None,
                "reason": None,
                "error": "No retrieved contexts"
            }

        # AnswerCorrectness compares the generated answer
        # with the manually prepared reference answer.

        correctness = await calculate_metric(
            answer_correctness_metric,
            user_input=item["question"],
            response=item["answer"],
            reference=item["reference"]
        )

        row.update({
            "context_precision": precision["score"],
            "context_recall": recall["score"],
            "faithfulness": faithfulness["score"],
            "answer_correctness": correctness["score"],

            "context_precision_error": precision["error"],
            "context_recall_error": recall["error"],
            "faithfulness_error": faithfulness["error"],
            "answer_correctness_error": correctness["error"]
        })

        ragas_results.append(row)

        print("Context Precision:", precision["score"])
        print("Context Recall:", recall["score"])
        print("Faithfulness:", faithfulness["score"])
        print("Answer Correctness:", correctness["score"])

    return ragas_results


# ============================================================
# 8. EVALUATE ABSTENTION BEHAVIOUR
# ============================================================

def evaluate_abstentions(results):

    # Confusion matrix:
    #
    # TP = unanswerable question correctly refused
    # TN = answerable question correctly answered
    # FP = answerable question incorrectly refused
    # FN = unanswerable question incorrectly answered

    true_positive = 0
    true_negative = 0
    false_positive = 0
    false_negative = 0

    for item in results:

        expected = item["expected_abstention"]
        predicted = item["abstained"]

        if expected and predicted:
            true_positive += 1

        elif not expected and not predicted:
            true_negative += 1

        elif not expected and predicted:
            false_positive += 1

        elif expected and not predicted:
            false_negative += 1

    total = len(results)

    accuracy = (
        (true_positive + true_negative) / total
        if total else 0
    )

    precision = (
        true_positive / (true_positive + false_positive)
        if (true_positive + false_positive) else 0
    )

    recall = (
        true_positive / (true_positive + false_negative)
        if (true_positive + false_negative) else 0
    )

    f1 = (
        2 * precision * recall / (precision + recall)
        if (precision + recall) else 0
    )

    # Fraction of all questions for which the system
    # chose to produce an answer rather than abstain.

    answer_coverage = (
        sum(not item["abstained"] for item in results) / total
        if total else 0
    )

    return {
        "true_positive_correct_abstentions": true_positive,
        "true_negative_answerable_not_abstained": true_negative,
        "false_positive_unnecessary_abstentions": false_positive,
        "false_negative_missed_abstentions": false_negative,
        "accuracy": accuracy,
        "abstention_precision": precision,
        "abstention_recall": recall,
        "abstention_f1": f1,
        "answer_coverage": answer_coverage
    }


# ============================================================
# 9. EVALUATE CITATIONS AT PAGE LEVEL
# ============================================================

def evaluate_citations(results):

    citation_results = []

    for item in results:

        expected_pages = set(item["expected_pages"])

        actual_pages = {
            citation.get("pageNumber")
            for citation in item["citations"]
            if citation.get("pageNumber") is not None
        }

        if item["expected_abstention"]:

            citation_results.append({
                "case_id": item["case_id"],
                "expected_pages": "",
                "actual_pages": ";".join(
                    map(str, sorted(actual_pages))
                ),
                "citation_precision": (
                    0.0 if actual_pages else 1.0
                ),
                "citation_recall": None,
                "citation_f1": None,
                "citation_check": (
                    "PASS" if not actual_pages else "FAIL"
                )
            })

            continue

        correct_pages = expected_pages & actual_pages

        precision = (
            len(correct_pages) / len(actual_pages)
            if actual_pages else 0
        )

        recall = (
            len(correct_pages) / len(expected_pages)
            if expected_pages else 0
        )

        f1 = (
            2 * precision * recall / (precision + recall)
            if (precision + recall) else 0
        )

        citation_results.append({
            "case_id": item["case_id"],

            "expected_pages": ";".join(
                map(str, sorted(expected_pages))
            ),

            "actual_pages": ";".join(
                map(str, sorted(actual_pages))
            ),

            "citation_precision": precision,
            "citation_recall": recall,
            "citation_f1": f1,

            "citation_check": (
                "PASS" if expected_pages.issubset(actual_pages)
                else "FAIL"
            )
        })

    return citation_results


# ============================================================
# 10. SAVE RESULTS
# ============================================================

def save_results(
    backend_results,
    ragas_results,
    abstention_results,
    citation_results
):

    # Raw backend results, including retrieved contexts.

    with open(
        RESULTS_DIR / "raw_results.json",
        "w",
        encoding="utf-8"
    ) as file:

        json.dump(
            backend_results,
            file,
            ensure_ascii=False,
            indent=4
        )

    # RAGAS metric scores.

    pd.DataFrame(ragas_results).to_csv(
        RESULTS_DIR / "ragas_scores.csv",
        index=False,
        encoding="utf-8-sig"
    )

    # Abstention metrics.

    pd.DataFrame([abstention_results]).to_csv(
        RESULTS_DIR / "abstention_scores.csv",
        index=False,
        encoding="utf-8-sig"
    )

    # Citation metrics.

    pd.DataFrame(citation_results).to_csv(
        RESULTS_DIR / "citation_scores.csv",
        index=False,
        encoding="utf-8-sig"
    )

    print("\nAll results saved successfully.")


def display_average_ragas_scores(ragas_results):

    if not ragas_results:
        print("\nNo RAGAS results available.")
        return

    df = pd.DataFrame(ragas_results)

    metrics = [
        "context_precision",
        "context_recall",
        "faithfulness",
        "answer_correctness"
    ]

    print("\n========== AVERAGE RAGAS SCORES ==========")

    for metric in metrics:

        average = pd.to_numeric(
            df[metric],
            errors="coerce"
        ).mean()

        if pd.isna(average):
            print(f"{metric}: No score available")
        else:
            print(f"{metric}: {average:.4f}")
            
# ============================================================
# 11. MAIN EXECUTION
# ============================================================


async def main():

    print("====================================")
    print(" CONTRACT QA - RAGAS EVALUATION")
    print("====================================")

    cases = load_test_cases()

    # For the first pilot, uncomment the next line:
    # cases = [
    #     case for case in cases
    #     if case["case_id"] in {"Q07", "Q24"}
    # ]

    # 1. Collect responses from Spring Boot
    backend_results = collect_backend_results(cases)

    # 2. Separate successful and failed requests
    successful_results = [
        item for item in backend_results
        if item["error"] is None
    ]

    failed_results = [
        item for item in backend_results
        if item["error"] is not None
    ]

    if not successful_results:
        raise RuntimeError(
            "No successful backend responses were collected."
        )

    # 3. Evaluate answerable questions using RAGAS
    ragas_results = await evaluate_answerable_cases(
        successful_results
    )

    # 4. Display average RAGAS scores
    display_average_ragas_scores(ragas_results)

    # 5. Evaluate abstention
    abstention_results = evaluate_abstentions(
        successful_results
    )

    # 6. Evaluate citations
    citation_results = evaluate_citations(
        successful_results
    )

    # 7. Save all results
    save_results(
        backend_results,
        ragas_results,
        abstention_results,
        citation_results
    )

    print("\n====================================")
    print(" EVALUATION SUMMARY")
    print("====================================")

    print(
        "\nNumber of successful questions:",
        len(successful_results)
    )

    print(
        "Number of failed requests:",
        len(failed_results)
    )

    print("\nAbstention results:")

    for key, value in abstention_results.items():
        print(f"{key}: {value}")

    print("\nResults directory:", RESULTS_DIR)


if __name__ == "__main__":
    asyncio.run(main())
