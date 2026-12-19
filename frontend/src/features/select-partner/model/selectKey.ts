/**
 * 업체 선택 키. 같은 내용을 다시 보내면 같은 키를 써서 응답을 못 받았어도 매칭이 하나만 생긴다.
 * 내용에 연락처가 있어 브라우저 저장소에 남기지 않는다. 새로고침한 뒤에는 서버가 이미 선택했다고 알려 준다.
 */
export function createSelectKey(): (content: string) => string {
  let last = { content: '', key: '' }
  return (content) => {
    if (!last.key || last.content !== content) last = { content, key: crypto.randomUUID() }
    return last.key
  }
}

/** 서버와 같은 기준: 0으로 시작하는 숫자 9~11자리. 하이픈과 빈칸은 없어도 된다. */
export const isPhone = (value: string): boolean => /^0\d{8,10}$/.test(value.replace(/[\s-]/g, ''))
