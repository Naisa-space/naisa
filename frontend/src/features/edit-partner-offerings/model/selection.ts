/** 체크 상태를 바꾼 새 목록. 서버 목록 순서를 따른다. */
export function toggleCode(selected: readonly string[], code: string, order: readonly string[]): string[] {
  const next = selected.includes(code) ? selected.filter((item) => item !== code) : [...selected, code]
  return order.filter((item) => next.includes(item))
}

/** 저장된 값과 다른지. 순서는 보지 않는다. */
export function isDirty(selected: readonly string[], saved: readonly string[]): boolean {
  return selected.length !== saved.length || selected.some((code) => !saved.includes(code))
}
