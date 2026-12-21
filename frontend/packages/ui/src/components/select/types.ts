export interface SelectOption<T extends string | number = string> {
  value: T
  label: string
  /** 오른쪽에 흐리게 붙이는 보조 글자. 예: 이름을 바꾼 방의 원래 종류 */
  hint?: string
  disabled?: boolean
}
