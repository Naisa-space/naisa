/**
 * 우편번호 검색 결과의 시·도 이름을 13단계 서비스 지역 코드로 바꾼다.
 * 특별자치도 등 이름이 바뀌어도 앞 두 글자로 맞춘다. 모르면 null(직접 고르게 한다).
 */
const BY_PREFIX: Record<string, string> = {
  서울: 'SEOUL',
  부산: 'BUSAN',
  대구: 'DAEGU',
  인천: 'INCHEON',
  광주: 'GWANGJU',
  대전: 'DAEJEON',
  울산: 'ULSAN',
  세종: 'SEJONG',
  경기: 'GYEONGGI',
  강원: 'GANGWON',
  충북: 'CHUNGBUK',
  충청북: 'CHUNGBUK',
  충남: 'CHUNGNAM',
  충청남: 'CHUNGNAM',
  전북: 'JEONBUK',
  전라북: 'JEONBUK',
  전남: 'JEONNAM',
  전라남: 'JEONNAM',
  경북: 'GYEONGBUK',
  경상북: 'GYEONGBUK',
  경남: 'GYEONGNAM',
  경상남: 'GYEONGNAM',
  제주: 'JEJU',
}

export function regionCodeOf(sido: string | null | undefined): string | null {
  const name = (sido ?? '').trim()
  if (!name) return null
  const key = Object.keys(BY_PREFIX)
    .sort((a, b) => b.length - a.length)
    .find((prefix) => name.startsWith(prefix))
  return key ? BY_PREFIX[key]! : null
}
