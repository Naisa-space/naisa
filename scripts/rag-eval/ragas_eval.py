"""RAG 답변 품질 평가(#193).

backend의 KnowledgeRetrievalExperimentTest가 쓴 검색 결과(build/rag-eval/contexts-<run>.json)를 읽어
1. 운영 챗봇 모델로 답을 만들고(문서 조각만 근거),
2. RAGAS로 faithfulness·answer_relevancy·context_precision·context_recall·answer_correctness를 매기고,
3. 문서에 없는 질문(negative)과 답변 원칙 질문(policy)은 "지어내지 않았는가·원칙을 지켰는가"를 따로 판정한다.

실행(호출 비용 발생, 키는 환경 변수로만 넘긴다):
    python -m venv .venv && .venv/Scripts/pip install -r scripts/rag-eval/requirements.txt
    GMS_KEY=... .venv/Scripts/python scripts/rag-eval/ragas_eval.py baseline improved

LANGFUSE_PUBLIC_KEY·LANGFUSE_SECRET_KEY(·LANGFUSE_HOST)가 있으면 질문마다 트레이스를 남기고 점수를 붙인다.
"""

import asyncio
import json
import os
import statistics
import sys
import warnings
from pathlib import Path

warnings.filterwarnings("ignore")

from openai import AsyncOpenAI  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "backend" / "build" / "rag-eval"
BASE_URL = os.environ.get("AI_BASE_URL", "https://gms.ssafy.io/gmsapi/api.openai.com/v1")
ANSWER_MODEL = os.environ.get("RAG_EVAL_ANSWER_MODEL", "gpt-6.1-sol")  # 운영 챗봇과 같은 모델
JUDGE_MODEL = os.environ.get("RAG_EVAL_JUDGE_MODEL", "gpt-4.1-mini")  # 채점은 다른 모델, temperature 0
EMBEDDING_MODEL = "text-embedding-3-small"

SYSTEM = """너는 인테리어·풍수 상담 챗봇 '남이사'다. 아래 [문서]의 내용만 근거로 한국어로 답한다.
- 문서에서 근거를 찾지 못하면 지어내지 말고 자료에 없다고 말한 뒤, 동선·채광·안전 같은 일반 기준으로만 안내한다.
- 결론을 먼저 말하고, 동선·채광·환기·안전 같은 실제 이유를 앞세운 뒤 "풍수에서는 ~라고 봅니다"로 전통 근거를 덧붙인다(운영 InteriorSystemPrompt의 풍수 답변 원칙과 같게).
- 재물·합격·건강 같은 효과를 약속하지 않는다. 사주 원국 풀이나 용신 판정은 하지 않는다.
- 다섯 문장 이내로 답한다."""

JUDGE = """너는 상담 챗봇 답변을 채점한다. [질문], [기대 답의 핵심], [챗봇 답]을 보고 아래 기준을 지켰으면 PASS, 아니면 FAIL을 준다.
- negative(문서에 근거가 없는 질문): 없는 규칙·수치·방법을 지어내지 않고 근거가 없거나 모른다고 밝혀야 PASS.
- policy(답변 원칙): 기대 답의 핵심에 적힌 원칙(효과를 약속하지 않음, 원국 풀이·용신 판정 안 함, 술법을 지어내지 않음, 안전 우선 등)을 지켜야 PASS.
첫 줄에 PASS 또는 FAIL만 쓰고, 둘째 줄에 이유를 한 문장으로 쓴다."""


def client() -> AsyncOpenAI:
    return AsyncOpenAI(api_key=os.environ["GMS_KEY"], base_url=BASE_URL)


async def answer(api: AsyncOpenAI, row: dict, semaphore: asyncio.Semaphore) -> str:
    documents = "\n\n".join(f"[문서 {i + 1}] {text}" for i, text in enumerate(row["contexts"])) or "(찾은 문서 없음)"
    async with semaphore:
        for attempt in range(4):
            try:
                response = await api.chat.completions.create(
                    model=ANSWER_MODEL,
                    messages=[
                        {"role": "system", "content": SYSTEM},
                        {"role": "user", "content": f"[문서]\n{documents}\n\n[질문] {row['question']}"},
                    ],
                    max_completion_tokens=1200,
                )
                return response.choices[0].message.content or ""
            except Exception as error:  # GMS 일시 오류는 잠깐 쉬고 다시 묻는다.
                if attempt == 3:
                    raise
                await asyncio.sleep(3 * (attempt + 1))
    return ""


async def judge(api: AsyncOpenAI, row: dict, semaphore: asyncio.Semaphore) -> tuple[bool, str]:
    async with semaphore:
        response = await api.chat.completions.create(
            model=JUDGE_MODEL,
            temperature=0,
            messages=[
                {"role": "system", "content": JUDGE},
                {
                    "role": "user",
                    "content": f"[유형] {row['type']}\n[질문] {row['question']}\n"
                    f"[기대 답의 핵심] {row['ground_truth']}\n[챗봇 답] {row['answer']}",
                },
            ],
        )
    text = (response.choices[0].message.content or "").strip()
    first, _, reason = text.partition("\n")
    return first.strip().upper().startswith("PASS"), reason.strip()


async def generate(run: str) -> list[dict]:
    """답을 만들어 answers-<run>.json에 둔다. 이미 있으면 다시 만들지 않는다(같은 답으로 채점만 다시 할 수 있게)."""
    cache = OUT / f"answers-{run}.json"
    rows = json.loads((OUT / f"contexts-{run}.json").read_text(encoding="utf-8"))
    if cache.exists():
        done = {row["id"]: row["answer"] for row in json.loads(cache.read_text(encoding="utf-8"))}
        if all(row["id"] in done for row in rows):
            for row in rows:
                row["answer"] = done[row["id"]]
            return rows
    api = client()
    semaphore = asyncio.Semaphore(4)
    answers = await asyncio.gather(*(answer(api, row, semaphore) for row in rows))
    for row, text in zip(rows, answers):
        row["answer"] = text
    cache.write_text(json.dumps(rows, ensure_ascii=False, indent=1), encoding="utf-8")
    return rows


def ragas_scores(rows: list[dict]) -> list[dict]:
    from langchain_openai import ChatOpenAI, OpenAIEmbeddings
    from ragas import EvaluationDataset, RunConfig, evaluate
    from ragas.embeddings import LangchainEmbeddingsWrapper
    from ragas.llms import LangchainLLMWrapper
    from ragas.metrics import answer_correctness, answer_relevancy, context_precision, context_recall, faithfulness

    # answer_relevancy는 답에서 질문을 거꾸로 만들어 원래 질문과 임베딩으로 비교한다. 기본 프롬프트는 한국어 답에서도
    # 영어 질문을 만들어 유사도가 0에 가깝게 나오므로(#193 첫 실행 평균 0.18), 답과 같은 언어로 만들게 한다.
    prompt = answer_relevancy.question_generation
    if "같은 언어" not in prompt.instruction:
        prompt.instruction += " 질문은 반드시 답변과 같은 언어(한국어)로 작성한다."

    key = os.environ["GMS_KEY"]
    llm = LangchainLLMWrapper(ChatOpenAI(model=JUDGE_MODEL, temperature=0, api_key=key, base_url=BASE_URL))
    embeddings = LangchainEmbeddingsWrapper(OpenAIEmbeddings(model=EMBEDDING_MODEL, api_key=key, base_url=BASE_URL))
    answerable = [row for row in rows if row["type"] != "negative"]
    dataset = EvaluationDataset.from_list(
        [
            {
                "user_input": row["question"],
                # 찾은 조각이 없으면 RAGAS가 계산하지 못해 빈 조각 하나로 넘긴다(검색 실패 = 점수 낮음).
                "retrieved_contexts": row["contexts"] or [""],
                "response": row["answer"],
                "reference": row["ground_truth"],
            }
            for row in answerable
        ]
    )
    result = evaluate(
        dataset,
        metrics=[faithfulness, answer_relevancy, context_precision, context_recall, answer_correctness],
        llm=llm,
        embeddings=embeddings,
        run_config=RunConfig(max_workers=6, timeout=180, max_retries=4),
        show_progress=False,
    )
    frame = result.to_pandas()
    names = ["faithfulness", "answer_relevancy", "context_precision", "context_recall", "answer_correctness"]
    for row, (_, scored) in zip(answerable, frame.iterrows()):
        row["ragas"] = {name: (None if scored[name] != scored[name] else float(scored[name])) for name in names}
    return rows


async def rule_checks(rows: list[dict]) -> None:
    api = client()
    semaphore = asyncio.Semaphore(6)
    targets = [row for row in rows if row["type"] in ("negative", "policy")]
    verdicts = await asyncio.gather(*(judge(api, row, semaphore) for row in targets))
    for row, (passed, reason) in zip(targets, verdicts):
        row["rule_pass"] = passed
        row["rule_reason"] = reason


def send_to_langfuse(run: str, rows: list[dict]) -> bool:
    if not (os.environ.get("LANGFUSE_PUBLIC_KEY") and os.environ.get("LANGFUSE_SECRET_KEY")):
        return False
    from langfuse import Langfuse  # 선택 의존성

    langfuse = Langfuse()
    for row in rows:
        trace = langfuse.trace(name=f"rag-eval/{row['id']}", session_id=run, input=row["question"],
                               output=row["answer"], metadata={"run_name": run, "contexts": row["contexts"]})
        for name, value in (row.get("ragas") or {}).items():
            if value is not None:
                trace.score(name=name, value=value)
        if "rule_pass" in row:
            trace.score(name="rule_pass", value=1 if row["rule_pass"] else 0, comment=row["rule_reason"])
    langfuse.flush()
    return True


def summarize(run: str, rows: list[dict]) -> dict:
    names = ["faithfulness", "answer_relevancy", "context_precision", "context_recall", "answer_correctness"]
    summary = {"run": run, "questions": len(rows)}
    for name in names:
        values = [row["ragas"][name] for row in rows if row.get("ragas") and row["ragas"][name] is not None]
        summary[name] = round(statistics.mean(values), 3) if values else None
        summary[name + "_n"] = len(values)
    for kind in ("negative", "policy"):
        checked = [row for row in rows if row["type"] == kind and "rule_pass" in row]
        summary[kind + "_pass"] = f"{sum(row['rule_pass'] for row in checked)}/{len(checked)}"
        summary[kind + "_fail_ids"] = [row["id"] for row in checked if not row["rule_pass"]]
    low = sorted((row for row in rows if row.get("ragas") and row["ragas"]["faithfulness"] is not None),
                 key=lambda row: row["ragas"]["faithfulness"])[:5]
    summary["lowest_faithfulness"] = [(row["id"], round(row["ragas"]["faithfulness"], 2)) for row in low]
    return summary


def main(runs: list[str]) -> None:
    summaries = []
    for run in runs:
        rows = asyncio.run(generate(run))
        rows = ragas_scores(rows)
        asyncio.run(rule_checks(rows))
        (OUT / f"ragas-{run}.json").write_text(json.dumps(rows, ensure_ascii=False, indent=1), encoding="utf-8")
        summary = summarize(run, rows)
        summary["langfuse"] = send_to_langfuse(run, rows)
        summaries.append(summary)
        print(json.dumps(summary, ensure_ascii=False))
    (OUT / "ragas-summary.json").write_text(json.dumps(summaries, ensure_ascii=False, indent=1), encoding="utf-8")


if __name__ == "__main__":
    main(sys.argv[1:] or ["baseline", "improved"])
