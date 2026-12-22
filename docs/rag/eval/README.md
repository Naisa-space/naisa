# RAG 평가 방법 (Langfuse + RAGAS)

## 질문 세트

`questions.jsonl`의 질문 32개를 쓴다. 한 줄에 질문 하나다.

| 필드 | 뜻 |
| --- | --- |
| `id` | 질문 ID(q01~) |
| `type` | `fact`(지식 확인) · `apply`(우리 집 배치에 적용) · `policy`(답변 원칙 지키기) · `negative`(문서에 근거가 없음) |
| `question` | 사용자 질문 |
| `ground_truth` | 기대 답의 핵심 |
| `sources` | 정답 근거가 있는 문서 `id` |

유형별 개수: fact 15 · apply 12 · policy 3 · negative 2.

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

## 지금까지 결과(검색, #150)

생성(RAGAS)은 아직이고, 검색 지표만 쟀다. `backend`의 `KnowledgeRetrievalEvalTest`가 이 질문 세트를 그대로 읽는다.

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
```
