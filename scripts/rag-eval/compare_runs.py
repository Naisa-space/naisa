"""기존 검색(baseline)과 개선 검색(improved)을 모델 호출 없이 비교하고 그래프를 만든다(#193).

읽는 것(backend/build/rag-eval/):
- retrieval-report.md: KnowledgeRetrievalExperimentTest의 검색 지표 표
- answers-<run>.json: ragas_eval.py가 만든 답(검색 조각·찾은 문서·답)
- ragas-<run>.json: 있으면 RAGAS 점수도 함께 그린다

쓰는 것:
- build/rag-eval/compare.json: 수치
- docs/rag/eval/img/*.png: 발표·문서용 그래프

지표(모두 API 없이 계산):
- RAGAS IDBasedContextPrecision / IDBasedContextRecall: 찾은 조각의 문서 ID를 정답 문서(sources)와 비교
- 답-기대 답 겹침: 두 글자 묶음 F1. 한국어는 띄어쓰기가 흔들려 낱말 대신 글자 묶음을 쓴다.

실행:
    .venv/Scripts/pip install -r scripts/rag-eval/requirements.txt
    .venv/Scripts/python scripts/rag-eval/compare_runs.py
"""

import asyncio
import json
import re
import statistics
import warnings
from collections import Counter
from pathlib import Path

warnings.filterwarnings("ignore")

import matplotlib  # noqa: E402

matplotlib.use("Agg")
import matplotlib.pyplot as plt  # noqa: E402
from matplotlib import font_manager  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "backend" / "build" / "rag-eval"
IMG = ROOT / "docs" / "rag" / "eval" / "img"
RUNS = ("baseline", "improved")
LABEL = {"baseline": "기존(재정렬 없음)", "improved": "개선(키워드 혼합 0.3)"}
COLOR = {"baseline": "#9aa5a0", "improved": "#1f6f50"}


def use_korean_font() -> None:
    for name in ("Malgun Gothic", "AppleGothic", "NanumGothic", "Noto Sans CJK KR"):
        if any(font.name == name for font in font_manager.fontManager.ttflist):
            plt.rcParams["font.family"] = name
            break
    plt.rcParams["axes.unicode_minus"] = False


def report_tables() -> dict[str, dict[str, list[str]]]:
    """retrieval-report.md의 표를 {구역: {실행 이름: 칸}}으로 읽는다."""
    tables: dict[str, dict[str, list[str]]] = {}
    section = ""
    for line in (OUT / "retrieval-report.md").read_text(encoding="utf-8").splitlines():
        if line.startswith("## "):
            section = line[3:].strip()
            tables[section] = {}
        elif line.startswith("| ") and not line.startswith("| run") and not line.startswith("| ---"):
            cells = [cell.strip() for cell in line.strip("|").split("|")]
            tables[section][cells[0]] = cells[1:]
    return tables


def bigrams(text: str) -> Counter:
    compact = re.sub(r"[\s*#>\-·,.!?()\[\]\"'“”‘’:;]", "", text)
    return Counter(compact[i : i + 2] for i in range(len(compact) - 1))


def overlap_f1(answer: str, reference: str) -> float:
    a, r = bigrams(answer), bigrams(reference)
    common = sum((a & r).values())
    if not common:
        return 0.0
    precision, recall = common / sum(a.values()), common / sum(r.values())
    return 2 * precision * recall / (precision + recall)


async def id_scores(rows: list[dict]) -> list[tuple[float, float]]:
    from ragas.dataset_schema import SingleTurnSample
    from ragas.metrics import IDBasedContextPrecision, IDBasedContextRecall

    precision, recall = IDBasedContextPrecision(), IDBasedContextRecall()
    scores = []
    for row in rows:
        sample = SingleTurnSample(
            retrieved_context_ids=row["retrieved_docs"] or ["(없음)"],
            reference_context_ids=row["sources"],
        )
        scores.append((await precision.single_turn_ascore(sample), await recall.single_turn_ascore(sample)))
    return scores


def mean(values) -> float:
    values = list(values)
    return round(statistics.mean(values), 3) if values else float("nan")


def bar_pairs(ax, labels: list[str], before: list[float], after: list[float], fmt="{:.3f}") -> None:
    width = 0.38
    xs = range(len(labels))
    for offset, run, values in ((-width / 2, "baseline", before), (width / 2, "improved", after)):
        bars = ax.bar([x + offset for x in xs], values, width, label=LABEL[run], color=COLOR[run])
        for bar, value in zip(bars, values):
            ax.text(bar.get_x() + bar.get_width() / 2, bar.get_height() + 0.01, fmt.format(value),
                    ha="center", va="bottom", fontsize=10, fontweight="bold" if run == "improved" else None)
    ax.set_xticks(list(xs), labels)
    ax.spines[["top", "right"]].set_visible(False)


def main() -> None:
    use_korean_font()
    IMG.mkdir(parents=True, exist_ok=True)
    tables = report_tables()
    rerank = tables["rerank (section+path, min-score 0.2)"]
    base, best = rerank["none"], rerank["hybrid cos+0.3·kw"]
    result: dict = {"retrieval": {
        "baseline": {"hit@1": float(base[0]), "hit@4": float(base[1]), "MRR": float(base[2]), "doc_recall@4": float(base[3])},
        "improved": {"hit@1": float(best[0]), "hit@4": float(best[1]), "MRR": float(best[2]), "doc_recall@4": float(best[3])},
    }}

    # 1. 검색 전후
    fig, ax = plt.subplots(figsize=(8, 4.5))
    keys = ["hit@1", "hit@4", "MRR", "doc_recall@4"]
    bar_pairs(ax, ["1순위 정답률\n(hit@1)", "상위 4개 정답률\n(hit@4)", "MRR", "정답 문서 재현율\n(doc recall@4)"],
              [result["retrieval"]["baseline"][k] for k in keys], [result["retrieval"]["improved"][k] for k in keys])
    ax.set_ylim(0.6, 1.08)
    ax.set_title("검색 정확도: 기존 vs 개선 (질문 80개 중 정답 근거가 있는 70개)", fontsize=12)
    ax.legend(loc="upper left", frameon=False, ncols=2)
    fig.tight_layout()
    fig.savefig(IMG / "01-retrieval-before-after.png", dpi=200)
    plt.close(fig)

    # 2. 재정렬 방식 비교
    names = [("none", "없음(기존)"), ("hybrid cos+0.1·kw", "혼합 0.1"), ("hybrid cos+0.2·kw", "혼합 0.2"),
             ("hybrid cos+0.3·kw", "혼합 0.3\n(채택)"), ("hybrid cos+0.5·kw", "혼합 0.5"),
             ("rrf(emb,kw) k=60", "RRF"), ("max 2 per doc", "문서당 2개")]
    fig, ax = plt.subplots(figsize=(9, 4.5))
    xs = range(len(names))
    hit1 = [float(rerank[k][0]) for k, _ in names]
    mrr = [float(rerank[k][2]) for k, _ in names]
    colors = [COLOR["improved"] if k == "hybrid cos+0.3·kw" else COLOR["baseline"] for k, _ in names]
    bars = ax.bar(xs, hit1, color=colors, width=0.6)
    for bar, value in zip(bars, hit1):
        ax.text(bar.get_x() + bar.get_width() / 2, value - 0.012, f"{value:.3f}", ha="center", va="top",
                fontsize=9, color="white", fontweight="bold")
    ax.plot(xs, mrr, color="#e0a800", marker="o")
    from matplotlib.lines import Line2D
    from matplotlib.patches import Patch
    handles = [Patch(color=COLOR["baseline"], label="1순위 정답률(hit@1)"),
               Line2D([], [], color="#e0a800", marker="o", label="MRR")]
    ax.set_xticks(list(xs), [label for _, label in names])
    ax.set_ylim(0.75, 1.0)
    ax.set_title("재정렬 방식별 검색 정확도 (같은 임베딩 모델·분할)", fontsize=12)
    ax.legend(handles=handles, frameon=False, loc="upper right")
    ax.spines[["top", "right"]].set_visible(False)
    fig.tight_layout()
    fig.savefig(IMG / "02-rerank-comparison.png", dpi=200)
    plt.close(fig)

    # 3. 점수 하한의 득실
    filt = tables["filter (section+path, no rerank)"]
    thresholds = ["min-score 0.2", "min-score 0.25", "min-score 0.3", "min-score 0.35", "min-score 0.4"]
    fig, ax = plt.subplots(figsize=(8, 4.5))
    hit4 = [float(filt[t][1]) for t in thresholds]
    filtered = [int(filt[t][4].split("/")[0]) / 10 for t in thresholds]
    labels = [t.split()[-1] for t in thresholds]
    ax.plot(labels, hit4, marker="o", color=COLOR["improved"], label="정답 질문 hit@4")
    ax.plot(labels, filtered, marker="s", color="#c0392b", label="문서에 없는 질문 거른 비율")
    for x, (h, f) in enumerate(zip(hit4, filtered)):
        ax.text(x, h + 0.02, f"{h:.2f}", ha="center", fontsize=9)
        ax.text(x, f - 0.06, f"{f:.0%}", ha="center", fontsize=9, color="#c0392b")
    ax.set_xlabel("코사인 점수 하한")
    ax.set_ylim(-0.1, 1.1)
    ax.set_title("점수 하한을 올리면 정답도 함께 놓친다 → 하한 0.2 유지", fontsize=12)
    ax.legend(frameon=False, loc="center left")
    ax.spines[["top", "right"]].set_visible(False)
    fig.tight_layout()
    fig.savefig(IMG / "03-threshold-tradeoff.png", dpi=200)
    plt.close(fig)

    # 4. 질문 묶음별
    sub = tables["subsets (section+path, min-score 0.2)"]
    fig, ax = plt.subplots(figsize=(7, 4.5))
    bar_pairs(ax, ["기존 질문 32개\n(q01~q32)", "새로 더한 48개\n(q33~q80)"],
              [float(sub["q01-q32 none"][1]), float(sub["q33-q80 none"][1])],
              [float(sub["q01-q32 hybrid-0.3"][1]), float(sub["q33-q80 hybrid-0.3"][1])])
    ax.set_ylim(0.7, 1.1)
    ax.set_title("어려운 질문에서 개선 폭이 더 크다 (hit@4)", fontsize=12)
    ax.legend(frameon=False, loc="upper right", ncols=2)
    fig.tight_layout()
    fig.savefig(IMG / "04-subsets.png", dpi=200)
    plt.close(fig)

    # 5. 답변 단계(모델 호출 없이)
    answers = {run: json.loads((OUT / f"answers-{run}.json").read_text(encoding="utf-8")) for run in RUNS}
    answerable = {run: [row for row in rows if row["type"] != "negative"] for run, rows in answers.items()}
    ids = {run: asyncio.run(id_scores(rows)) for run, rows in answerable.items()}
    overlap = {run: [overlap_f1(row["answer"], row["ground_truth"]) for row in rows] for run, rows in answerable.items()}
    changed = [i for i, (b, a) in enumerate(zip(answerable["baseline"], answerable["improved"]))
               if b["retrieved_docs"] != a["retrieved_docs"]]
    fixed = [i for i in changed
             if not set(answerable["baseline"][i]["retrieved_docs"]) & set(answerable["baseline"][i]["sources"])
             and set(answerable["improved"][i]["retrieved_docs"]) & set(answerable["improved"][i]["sources"])]
    result["answer"] = {run: {
        "id_context_precision": mean(p for p, _ in ids[run]),
        "id_context_recall": mean(r for _, r in ids[run]),
        "answer_overlap_f1": mean(overlap[run]),
        "answer_overlap_f1_changed": mean(overlap[run][i] for i in changed),
        "answer_overlap_f1_fixed": mean(overlap[run][i] for i in fixed),
    } for run in RUNS}
    result["changed_questions"] = [answerable["baseline"][i]["id"] for i in changed]
    result["fixed_questions"] = [answerable["baseline"][i]["id"] for i in fixed]
    result["examples"] = [{
        "id": answerable["baseline"][i]["id"],
        "question": answerable["baseline"][i]["question"],
        "sources": answerable["baseline"][i]["sources"],
        **{f"{run}_docs": answerable[run][i]["retrieved_docs"] for run in RUNS},
        **{f"{run}_answer": answerable[run][i]["answer"] for run in RUNS},
        **{f"{run}_overlap": round(overlap[run][i], 3) for run in RUNS},
    } for i in fixed]

    fig, ax = plt.subplots(figsize=(9, 4.5))
    keys = ["id_context_precision", "id_context_recall", "answer_overlap_f1", "answer_overlap_f1_fixed"]
    bar_pairs(ax, ["검색 정밀도\n(RAGAS ID 기반)", "검색 재현율\n(RAGAS ID 기반)", "답-기대 답 겹침\n(전체 70개)",
                   f"답-기대 답 겹침\n(검색이 고쳐진 {len(fixed)}개)"],
              [result["answer"]["baseline"][k] for k in keys], [result["answer"]["improved"][k] for k in keys])
    ax.set_ylim(0, 1.05)
    ax.set_title("검색이 좋아지자 답도 기대 답에 가까워졌다 (모델 채점 없이 계산)", fontsize=12)
    ax.legend(frameon=False, loc="upper right")
    fig.tight_layout()
    fig.savefig(IMG / "05-answer-before-after.png", dpi=200)
    plt.close(fig)

    # 6. RAGAS(LLM 채점)가 두 실행 모두 있으면 함께 그린다.
    ragas = {}
    for run in RUNS:
        path = OUT / f"ragas-{run}.json"
        if path.exists():
            rows = [row for row in json.loads(path.read_text(encoding="utf-8")) if "ragas" in row]
            ragas[run] = {name: mean(row["ragas"][name] for row in rows if row["ragas"].get(name) == row["ragas"].get(name))
                          for name in ("faithfulness", "answer_relevancy", "context_precision", "context_recall", "answer_correctness")}
    result["ragas_llm"] = ragas
    if len(ragas) == 2:
        fig, ax = plt.subplots(figsize=(9, 4.5))
        names = list(ragas["baseline"])
        bar_pairs(ax, names, [ragas["baseline"][n] for n in names], [ragas["improved"][n] for n in names])
        ax.set_ylim(0, 1.05)
        ax.set_title("RAGAS(LLM 채점): 기존 vs 개선", fontsize=12)
        ax.legend(frameon=False)
        fig.tight_layout()
        fig.savefig(IMG / "06-ragas-before-after.png", dpi=200)
        plt.close(fig)

    (OUT / "compare.json").write_text(json.dumps(result, ensure_ascii=False, indent=1), encoding="utf-8")
    print(json.dumps({k: v for k, v in result.items() if k != "examples"}, ensure_ascii=False, indent=1))


if __name__ == "__main__":
    main()
