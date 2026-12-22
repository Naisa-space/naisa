# 서버 해설: 풍수 지식 검색(RAG)을 챗봇에 붙이기 (#150)

이 문서는 #150에서 만든 서버 코드를 **왜 이렇게 짰는지** 중심으로 설명한다. 코드를 읽기 전에 흐름을 잡고, 면접이나 발표에서 설명할 수 있게 하는 것이 목적이다. 수치는 [측정 기록](../measurements/150-fengshui-rag.md), 부딪힌 문제는 [트러블슈팅](../troubleshooting/150-fengshui-rag.md)에 있다.

## 1. 한 번의 질문이 지나가는 길

```text
POST /api/v1/projects/{id}/ai/conversations/{cid}/messages/stream   (SSE)
  ChatStreamController
  → ChatStreamService         질문 저장(PROCESSING), 요청 한도, 같은 requestId 중복 방지
  → GmsResponsesClient        모델 호출 반복(Agent loop)
      ① 모델에 질문 + Tool 목록 보냄
      ② 모델이 "search_knowledge(query=…)"를 부르겠다고 답함
      ③ ChatToolRegistry가 이름으로 Tool을 찾아 실행
           SearchKnowledgeTool → KnowledgeSearchService.search(query)
      ④ Tool 결과를 다시 모델에 넣고 ①로. 결과의 clientEvent는 떼어 SSE(sources)로 화면에 보냄
      ⑤ 모델이 Tool 없이 글로 답하면 끝. 글 조각은 SSE(message)로 흘려보냄
  → 답변 저장(COMPLETED) 뒤 SSE(done)
```

핵심은 **모델이 직접 DB를 읽지 않는다**는 점이다. 모델은 "이 Tool을 이 인자로 불러 달라"고 요청만 하고, 실행은 서버가 한다. 그래서 서버가 권한(프로젝트 접근)을 확인하고, 인자를 검사하고, 결과 크기를 조절할 수 있다.

## 2. 만든 클래스와 역할

패키지는 도메인 우선 계층 구조(`domain/knowledge/...`)를 따른다.

| 클래스 | 계층 | 하는 일 |
| --- | --- | --- |
| `KnowledgeChunk` | domain | 조각 하나(문서 id·제목·섹션·본문). `contentHash()`로 SHA-256을 만든다 |
| `KnowledgeChunker` | service | Markdown front matter를 읽고 `## `마다 자른다 |
| `EmbeddingClient` / `GmsEmbeddingClient` | integration | 글 → 벡터. 외부 API 의존을 인터페이스 뒤에 숨긴다 |
| `KnowledgeProperties` | integration | `naisa.knowledge.*` 설정(모델, top-k, 하한, 재시도 간격) |
| `KnowledgeEmbeddingRepository` | repository | MyBatis 매퍼. 임베딩 캐시 읽기·쓰기 |
| `KnowledgeSearchService` | service | 색인 만들기, 임베딩 검색, 키워드 대체, 장애 시 쉬기 |
| `KeywordScorer`, `KnowledgeVectors` | service | 두 글자 묶음 IDF 점수, 벡터 직렬화·코사인 |
| `KnowledgeWarmUp` | service | 서버가 뜨면 색인을 미리 만든다 |
| `SearchKnowledgeTool` | chat/service | 챗봇 Tool. 검색 결과를 모델용·화면용으로 나눈다 |

`chat` 도메인은 `knowledge` 서비스를 **호출만** 한다. 반대 방향 의존은 없다. 나중에 검색을 다른 곳(예: 추천 화면)에서 써도 `knowledge`는 바뀌지 않는다.

## 3. 설계 결정과 이유

### 3.1 왜 벡터 DB가 아니라 메모리 + MySQL 캐시인가

- 조각이 86개뿐이다. 86 × 1536 float = 약 0.5MB라서 메모리에 다 올리고 전부 비교(brute force)해도 1ms가 안 걸린다.
- 벡터 DB(pgvector, Elasticsearch 등)는 수십만 건부터 이득이다. 지금은 운영할 서버만 하나 늘어난다.
- 그래도 **임베딩 결과는 DB에 저장**한다. 임베딩 API는 돈과 시간이 든다(86개에 약 1초). 서버를 다시 켤 때마다 부르지 않으려는 것이다.
- 문서가 수천 개로 늘면: MySQL 9의 VECTOR 타입이나 pgvector로 옮기고 근사 최근접 탐색(HNSW)을 쓴다. 이때도 `EmbeddingClient`·`KnowledgeSearchService`의 바깥 모양은 그대로 둘 수 있다.

### 3.2 캐시 키를 "글의 해시 + 모델"로 잡은 이유

- 문서 한 글자를 고치면 해시가 바뀌어 그 조각만 다시 임베딩한다. 나머지 85개는 재사용한다.
- 모델을 바꾸면(예: small → large) 벡터 공간이 달라 섞으면 안 된다. 그래서 기본 키에 모델을 넣었다.
- "문서 id + 섹션 이름"을 키로 쓰면 내용이 바뀌어도 옛 벡터를 쓰는 버그가 생긴다. **내용 기반 주소(content addressing)**가 캐시 무효화를 없애 준다.

### 3.3 동시성: `INSERT IGNORE`

서버 두 대가 동시에 처음 뜨면 둘 다 "DB에 없음"을 보고 같은 조각을 넣으려 한다.

- `SELECT` 후 `INSERT`나 `INSERT ... WHERE NOT EXISTS`는 MySQL REPEATABLE READ에서 둘 다 통과할 수 있다. 그 뒤 기본 키에서 한쪽이 `DuplicateKeyException`으로 실패한다.
- `INSERT IGNORE`는 기본 키 충돌을 "0행 넣음"으로 바꾼다. 같은 글의 임베딩은 같은 값이라 누가 이겨도 상관없다. 이런 성질을 **멱등성(idempotency)**이라 한다. 같은 요청을 여러 번 해도 결과가 같다.
- 테스트(`concurrentInsertsOfTheSameChunkLeaveOneRow`)는 `CountDownLatch`로 8개 스레드를 동시에 출발시켜 실제 경쟁을 만든다. 동시성 버그는 "가끔" 나므로 반복 실행한다.

### 3.4 장애가 나도 답한다(graceful degradation)

외부 API는 언젠가 실패한다. 실패를 세 단계로 다룬다.

1. **검색 대체**: 임베딩이 실패하면 키워드 검색으로 답한다(hit@4 93.3%, 1ms 미만).
2. **잠시 쉬기**: 실패한 뒤 5분(`retry-after`)은 임베딩을 부르지 않는다. 장애 중에 매 질문이 10초 시간 초과를 기다리면 챗봇 전체가 느려진다. 서킷 브레이커의 "열림" 상태를 아주 단순하게 만든 것이다. 5분 뒤 첫 요청이 다시 시도한다(반열림).
3. **Tool은 예외를 던지지 않음**: 검색이 통째로 실패해도 `SearchKnowledgeTool`은 `found:false`와 "일반적인 내용이라고 밝히고 답하라"를 돌려준다. Tool에서 예외가 나면 Agent 루프가 멈춰 답변 전체가 실패하기 때문이다.

`Clock`을 생성자로 받는 것도 이 때문이다. 테스트가 시간을 5분 앞으로 돌려 "다시 시도하는지"를 기다리지 않고 확인한다(`fallsBackToKeywordSearchAndRetriesEmbeddingLater`).

### 3.5 첫 요청을 느리게 하지 않기(warm-up)

- 색인을 첫 검색 때 만들면, 그 질문을 한 사용자가 1초 넘게 기다린다.
- `ApplicationReadyEvent`(서버가 요청을 받을 준비가 된 직후)에 **가상 스레드**에서 색인을 만든다. 서버 기동 시간은 늘지 않는다.
- 색인 만들기는 `synchronized` 이중 확인으로 한 번만 한다. warm-up과 첫 사용자 요청이 겹쳐도 임베딩을 두 번 부르지 않는다. `index` 필드는 `volatile`이라 다른 스레드가 만든 색인을 바로 본다.
- 테스트 설정에서는 끈다. 통합 테스트마다 외부 API를 부르면 느리고 비용이 들고 결과가 흔들린다.

### 3.6 모델에 줄 것과 화면에 줄 것을 나누기

- 모델에는 본문(`text`)이 필요하다. 근거를 읽고 답해야 하니까.
- 화면에는 제목·섹션·출처 URL만 필요하다. 본문까지 보내면 SSE가 커진다.
- 기존 규칙(`ChatTool.CLIENT_EVENT`)을 그대로 썼다. Tool 결과에 `clientEvent`를 넣으면 `GmsResponsesClient`가 떼어 SSE로 보내고, 모델에는 나머지만 준다. 새 이벤트(`sources`)를 더하면서 루프 코드는 한 줄도 바꾸지 않았다. **확장에는 열려 있고 수정에는 닫혀 있는**(OCP) 구조가 이미 있었던 덕이다.

### 3.7 토큰 예산

- 모델 입력 = 시스템 프롬프트 + Tool 정의 + 대화 기록 + 지금까지의 Tool 결과. Tool을 부를 때마다 앞의 결과가 쌓여 다시 간다.
- 그래서 검색 결과를 4개로 제한하고(섹션당 최대 약 400자), Tool 결과마다 크기를 본다.
- `Answer.roundInputTokens`로 요청마다 입력 토큰을 남기고, 한도(8,000)를 넘으면 경고 로그를 남긴다. 실제 측정 최대는 2,521이었다.
- Tool 호출 한도를 4 → 6으로 올렸다. 한도는 무한 루프와 비용 폭주를 막는 안전장치라, 없애지 않고 실제 흐름(4회)보다 조금 넉넉하게 잡았다.

### 3.8 설정은 코드 밖에

`application.yml`의 `naisa.knowledge.*`는 모두 환경 변수로 바꿀 수 있다(`KNOWLEDGE_TOP_K` 등). 실험할 때 다시 빌드하지 않고 값을 바꾼다. `@ConfigurationProperties` 세터에서 범위를 검사해(`topK` 1~10) 잘못된 설정이면 서버가 뜨지 않게 했다. 잘못된 값으로 조용히 도는 것보다 시작할 때 실패하는 편이 찾기 쉽다.

### 3.9 워크스페이스 쪽 변경(A 파트)

- `WorkspaceAiQueryService.findSpaces`가 페이지의 실제 북쪽(`north`)을 넘기고, 정하지 않았으면 `northUnknown: true`를 넘긴다. 모델이 방향을 추측하지 않고 사용자에게 묻게 하려는 것이다(실제 대화에서 확인).
- 페이지 형식 `PageContent`에 `note`(1,500자)를 더했다. 서버는 모르는 필드를 거절해(`FAIL_ON_UNKNOWN_PROPERTIES`) 한 사람이 보낸 이상한 값이 다른 사람 화면까지 가지 않게 한다. 새 필드를 쓰려면 **서버 계약을 먼저 넓혀야** 한다.
- 공개 공유·업체 견적 배치도는 필드를 골라 담는 방식(allow-list)이라 메모가 밖으로 새지 않는다. 반대로 "빼야 할 필드를 고르는"(deny-list) 방식이었다면 새 필드가 생길 때마다 새는 위험이 있다.

## 4. 테스트 전략

| 층 | 테스트 | 외부 의존 | 무엇을 보장 |
| --- | --- | --- | --- |
| 단위 | `KnowledgeChunkerTest` | 없음 | 문서 11개가 규칙대로 잘리고 섹션 키가 겹치지 않음 |
| 단위(가짜 객체) | `KnowledgeSearchServiceTest` | `FakeEmbeddingClient`, 메모리 저장소 | 재사용, 장애 대체, 5분 뒤 재시도 |
| 단위(Mockito) | `SearchKnowledgeToolTest` | 검색 서비스 mock | 모델용·화면용 분리, 실패 시 답 유지 |
| 통합(H2) | `KnowledgeEmbeddingRepositoryIntegrationTest` | Spring + H2 | 실제 SQL, 동시 삽입 |
| 통합(H2) | `WorkspaceAiQueryIntegrationTest` | Spring + H2 | `north` / `northUnknown` |
| 평가 | `KnowledgeRetrievalEvalTest` | 키워드는 항상, 임베딩은 환경 변수 | hit@4·MRR, 문서 복사본 동기화 |
| 실제 호출 | `RagChatEvalTest`, `KnowledgeLatencyMeasureTest` | GMS(비용) | 대화 흐름, 토큰, 지연 |

- **가짜 임베딩**(`FakeEmbeddingClient`)은 두 글자 묶음을 해시해 세는 결정적 벡터다. 진짜처럼 "비슷한 글은 가깝게" 나오면서 항상 같은 값이라 테스트가 흔들리지 않는다.
- 실제 호출 테스트는 `@EnabledIfEnvironmentVariable`로 평소에는 꺼 둔다. CI가 돈을 쓰거나 GMS 장애로 실패하지 않게 하려는 것이다.
- 모델 답은 매번 달라 문장을 `equals`로 검사하지 않는다. 부른 Tool, 화면 이벤트, 토큰처럼 **구조**를 검사하고 문장은 사람이 읽는다.

## 4.5 MIBT 취향 반영: 모델 말을 그대로 믿지 않기

배치 추천에 "내 취향(MIBT)을 반영했다"를 붙일 때, 취향 이름을 모델이 직접 쓰게 하지 않았다.

- 모델은 `propose_layout`의 `mibtApplied`(boolean)만 보낸다. 이름을 쓰게 하면 없는 유형을 지어낼 수 있다.
- 서버(`ProposeLayoutTool`)가 `mibtApplied: true`일 때 `MibtTasteLookup`으로 실제 결과를 찾아 `mibt: {name, source}`를 붙인다. 결과가 없으면 붙이지 않고, 모델에게 "취향을 반영했다고 말하지 마세요"를 돌려준다.
- `MibtTasteLookup`은 함수형 인터페이스로 뺐다. 실제 구현(`DefaultMibtTasteLookup`)은 `get_my_mibt`와 같은 순서(프로젝트 적용 결과 → 본인 최신 결과)를 따르고, 테스트에서는 람다 한 줄로 바꿔 끼운다. 의존성을 인터페이스로 받으면 DB 없이 단위 테스트할 수 있다는 예다.
- strict 스키마는 모든 속성이 required라 `mibtApplied`도 필수로 넣었다. 화면은 `mibt`를 덤으로 보고, 형식이 틀려도 추천 자체는 버리지 않는다.

## 4.6 "남이사 대신 도와주기": 새 가구를 넣는 Tool 설계

- `propose_layout`에 `adds`(새 가구) 배열을 더했다. strict 스키마라 기존 가구만 옮길 때도 빈 배열을 보낸다.
- 가구 종류는 저장 형식이 받아 주는 목록(`FurnitureKinds.ALL`)을 enum으로 그대로 내보낸다. 원래 `PageContent` 안에 숨어 있던 목록을 공개 클래스로 빼서 저장 검증과 AI Tool이 **같은 한 곳**을 보게 했다. 두 곳에 따로 적으면 언젠가 어긋나고, 그러면 AI가 만든 가구를 저장할 때 400이 난다.
- 서버는 모델 인자를 그대로 믿지 않는다. 종류·이름 길이·크기(1~10,000mm)·좌표·회전을 다시 검사하고, 틀리면 `accepted:false`와 고칠 이유를 돌려줘 모델이 스스로 다시 부르게 한다.
- 실제 모델로 돌려 보니 문 경첩·여는 방향이 비어 있으면 모델이 배치하지 않고 되물었다. 화면은 값이 없으면 `start`·`in`으로 그리므로 공간 조회 결과에도 같은 기본값을 채웠다. "AI가 보는 데이터"와 "사용자가 보는 화면"을 맞추는 것이 프롬프트를 고치는 것보다 확실하다.
- Tool 인자도 출력 토큰이다. 새 가구 8개와 이유를 쓰려면 1,200 토큰이 모자라 기본값을 2,000으로 올렸다(실측 출력 1,407).

## 5. 설명할 때 자주 받을 질문

- **RAG가 뭔가요?** 모델이 답하기 전에 관련 문서를 찾아 같이 넣어 주는 방식이다. 모델이 모르는 내용이나 틀리기 쉬운 내용을 문서 근거로 답하게 한다.
- **왜 `##` 단위로 잘랐나요?** 문서를 처음부터 "섹션 하나가 혼자 읽혀도 뜻이 통하게"(150~600자) 썼다. 고정 길이로 자르면 문장 중간이 끊긴다. 섹션 이름을 앞에 붙여 짧은 조각도 주제를 잃지 않게 했다.
- **코사인 유사도는?** 두 벡터 사이 각도의 코사인. 길이와 상관없이 방향이 같을수록 1에 가깝다. 임베딩은 뜻이 비슷한 글을 비슷한 방향으로 보낸다.
- **문서에 없는 질문은 어떻게 막나요?** 점수만으로는 못 막는다는 것을 측정으로 확인했다(없는 질문이 0.39). 그래서 Tool 안내 + 프롬프트 원칙 + 실제 대화 확인의 세 겹으로 막고, 다음 단계로 RAGAS Faithfulness를 잰다.
- **서버를 여러 대로 늘리면?** 임베딩 캐시는 DB에 있고 `INSERT IGNORE`라 문제없다. 색인은 서버마다 메모리에 따로 만든다(0.5MB). 단, 이 프로젝트는 실시간 협업 때문에 backend를 한 대로 돌린다([아키텍처](../05_ARCHITECTURE.md)).

## 6. 다음에 해 볼 것

- Langfuse로 요청마다 검색 결과·토큰·지연을 남기고, RAGAS로 생성 품질을 잰다([평가 방법](../rag/eval/README.md)).
- 리랭커로 상위 10개를 다시 정렬해 q26 같은 실패를 줄인다.
- Micrometer 지표(`knowledge.search.mode`, 지연 시간)로 키워드 대체가 얼마나 자주 일어나는지 본다.
- 대화 기록에 근거 문서를 저장해 새로고침 뒤에도 보이게 한다(지금은 실시간으로만 보임).
