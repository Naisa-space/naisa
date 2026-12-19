/**
 * 견적 제출 키. 같은 내용을 다시 보내면 같은 키를 써서 응답을 못 받았어도 견적이 하나만 생긴다.
 * 내용을 고쳤으면 새 키를 쓴다. 앞선 제출이 이미 저장됐다면 서버가 중복으로 알려 준다.
 */
const nameOf = (requestId: number) => `naisa.offer-submit-key.${requestId}`
const memory = new Map<string, string>()

export function submitKeyFor(requestId: number, content: string): string {
  const name = nameOf(requestId)
  let saved: string | null = null
  try { saved = sessionStorage.getItem(name) } catch { saved = memory.get(name) ?? null }
  if (saved) {
    const [key, savedContent] = JSON.parse(saved) as [string, string]
    if (savedContent === content) return key
  }
  const key = crypto.randomUUID()
  const value = JSON.stringify([key, content])
  try { sessionStorage.setItem(name, value) } catch { memory.set(name, value) }
  return key
}

export function clearSubmitKey(requestId: number): void {
  memory.delete(nameOf(requestId))
  try { sessionStorage.removeItem(nameOf(requestId)) } catch { /* 저장소를 못 쓰면 지울 것도 없다 */ }
}
