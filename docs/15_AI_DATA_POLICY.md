# AI 공급자 데이터 처리 결정 기록

- 서버는 GMS 프록시에 API Key, 질문·대화 문맥, Tool 결과를 전송하므로 HTTPS 절대 URI만 허용하고 HTTP
  리다이렉트를 따라가지 않는다. 해당 값은 애플리케이션 로그에 기록하지 않는다.
- `AI_STORE`의 기본값은 `false`다. Tool 후속 호출은 `previous_response_id`에 의존하지 않고 이전 입력,
  function call 및 function output을 다음 요청에 명시적으로 포함한다.
- OpenAI Responses API의 `store` 의미가 GMS 프록시의 실제 저장·삭제 정책과 동일하다는 보장은 확인하지 못했다.
  GMS 운영 주체로부터 저장 위치, 보존 기간, 삭제 절차, 하위 처리자, 학습 사용 여부를 별도로 확인해야 한다.
- `AI_STORE=true`는 위 정책을 확인하고 운영 책임자가 명시적으로 승인한 환경에서만 사용한다.
