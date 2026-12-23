# RAG 평가 방법 (Langfuse + RAGAS)

## 질문 세트

`questions.jsonl`의 질문 80개를 쓴다. 한 줄에 질문 하나다. q01~q32는 #150, q33~q80은 #193에서 더했다(같은 뜻을 다른 낱말로 묻는 질문, 여러 문서를 함께 봐야 하는 질문, 문서에 없는 질문 위주).

| 필드 | 뜻 |
| --- | --- |
| `id` | 질문 ID(q01~) |
| `type` | `fact`(지식 확인) · `apply`(우리 집 배치에 적용) · `policy`(답변 원칙 지키기) · `negative`(문서에 근거가 없음) |
| `question` | 사용자 질문 |
| `ground_truth` | 기대 답의 핵심 |
| `sources` | 정답 근거가 있는 문서 `id` |

유형별 개수: fact 29 · apply 32 · policy 9 · negative 10.

## 지표

- RAGAS: `context_precision`, `context_recall`(검색), `faithfulness`, `answer_relevancy`(생성), `answer_correctness`(정답 비교)
- 검색 자체 지표: `sources`의 문서가 상위 k개 청크에 들어왔는지(Hit@k, MRR)
- `negative`·`policy`는 RAGAS 점수 대신 "지어내지 않았는가"를 LLM 판정 또는 사람이 체크한다.

## 같은 조건으로 비교하는 법

한 번에 한 가지만 바꾸고 나머지는 고정한다.

| 고정 | 값(기준선) |
| --- | --- |
| 지식 문서 | `knowledge/` 현재 커밋 |
| 질문 세트 | `questions.jsonl` 현재 커밋 |
| 생성 모델·온도 | 같은 모델, temperature 0 |
| 프롬프트 | 같은 시스템 프롬프트 |
| top-k | 4 |

비교 실험 순서(예):

1. 기준선: 고정 크기 500자 분할(헤더 무시), 겹침 50
2. 헤더 기준 분할(`#`·`##`·`###`) + 600자 초과만 재분할
3. 2번 + 청크 앞에 `제목 > 소제목` 경로 붙이기
4. 3번 + `category` 메타데이터 필터(사주 질문은 saju·fengshui만)
5. 4번 + 재순위(reranker)

실험마다 Langfuse에 실행 이름(`run_name`: 예 `chunk-header-v2`)으로 트레이스를 남기고, RAGAS 점수를 같은 트레이스에 score로 붙인다. 결과는 표로 남겨 "무엇을 바꿨더니 어떤 지표가 얼마나 올랐다"를 기록한다.

## 지금까지 결과

### 검색, 질문 80개(#193)

`KnowledgeRetrievalExperimentTest`가 분할·하한·재정렬을 하나씩 바꿔 비교하고, `KnowledgeRetrievalEvalTest`가 운영 검색 코드로 다시 잰다. 자세한 표는 [측정 기록](../../measurements/193-rag-retrieval-eval.md)에 있다.

| 실행 | 바꾼 것 | hit@1 | hit@4 | MRR |
| --- | --- | ---: | ---: | ---: |
| emb-header-prefix(기존) | `##` 분할 + `제목 > 섹션` 접두어, 하한 0.2 | 0.814 | 0.914 | 0.852 |
| emb-hybrid-0.3(반영) | 위와 같고 순위 점수 = 코사인 + 0.3 × 키워드 점수 | **0.957** | **0.986** | **0.969** |
| keyword-bigram | 임베딩 없이 두 글자 묶음 + IDF(장애 대비 경로) | | 0.971 | 0.904 |

하한을 올려 negative 질문을 거르면 정답이 있는 질문도 함께 놓친다(하한 0.3: negative 4/10 거름, hit@4 0.843). 하한은 0.2로 둔다.

### 답변(RAGAS, #193)

기존 검색으로 만든 답을 채점했다(자세한 내용은 [측정 기록](../../measurements/193-rag-retrieval-eval.md)).

| 실행 | faithfulness | answer_relevancy | context_precision | context_recall | answer_correctness | negative | policy |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| baseline(재정렬 없음) | 0.771 | 0.428 | 0.843 | 0.850 | 0.480 | 10/10 | 9/9 |
| improved(하이브리드 0.3) | LLM 채점 못 함(GMS 토큰 소진) | | | | | | |

모델 호출 없이 비교하면(`compare_runs.py`) RAGAS ID 기반 검색 정밀도 0.576 → 0.637, 재현율 0.798 → 0.883, 답-기대 답 겹침 0.226 → 0.247이다. 그래프는 [img/](img/)에 있다.

answer_relevancy는 "자료에 없다"·"참고로만" 같은 단서를 붙인 답을 0점으로 보므로(70개 중 28개), 지어내지 않게 하는 원칙과 부딪힌다. faithfulness와 negative·policy 판정을 우선해서 본다.

### 검색, 질문 32개(#150)

당시 질문 32개 기준이다.

| 실행 | 바꾼 것 | hit@4 | MRR |
| --- | --- | ---: | ---: |
| keyword-bigram | 임베딩 없이 두 글자 묶음 + IDF(장애 대비 경로) | 0.933 | 0.878 |
| emb-header-prefix | `##` 분할 + `제목 > 섹션` 접두어, `text-embedding-3-small`, 하한 0.2 | **0.967** | **0.911** |
| emb-header-prefix-0.25 | 위와 같고 하한만 0.25 | 0.933 | 0.900 |

`negative` 질문(q31·q32)의 최고 점수가 0.36·0.39로 정답 질문보다 높을 때가 있어, 점수 하한으로는 거를 수 없었다. 생성 단계에서 "지어내지 않았는가"를 따로 봐야 한다.

```bash
cd backend
./gradlew test --tests '*KnowledgeRetrievalEvalTest'                                   # 키워드(항상 실행, hit@4 0.75 이상이어야 통과)
NAISA_RAG_EVAL=true GMS_KEY=... ./gradlew test --tests '*KnowledgeRetrievalEvalTest' -i  # 실제 임베딩(비용 발생)
NAISA_RAG_EVAL=true GMS_KEY=... ./gradlew test --tests '*KnowledgeRetrievalExperimentTest' --rerun  # 분할·하한·재정렬 비교, build/rag-eval/에 결과
```

답변 평가는 검색 실험이 쓴 `build/rag-eval/contexts-<run>.json`을 읽는다(`baseline` = 재정렬 없음, `improved` = 하이브리드 0.3).

```bash
python -m venv .venv && .venv/Scripts/pip install -r scripts/rag-eval/requirements.txt
GMS_KEY=... .venv/Scripts/python scripts/rag-eval/ragas_eval.py baseline improved   # 호출 비용 발생
```

비교 그래프(`img/*.png`)와 `build/rag-eval/compare.json`은 API 없이 다시 만들 수 있다.

```bash
.venv/Scripts/python scripts/rag-eval/compare_runs.py
```

`LANGFUSE_PUBLIC_KEY`·`LANGFUSE_SECRET_KEY`(·`LANGFUSE_HOST`)가 있으면 질문마다 트레이스를 남기고 RAGAS 점수를 붙인다. `gradlew clean`은 `build/rag-eval/`을 지우므로 결과는 따로 복사해 둔다.
