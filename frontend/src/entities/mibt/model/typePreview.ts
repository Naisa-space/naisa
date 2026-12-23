/**
 * 온보딩 소개에 미리 보여 주는 12가지 유형. 서버 types-v1.json의 이름·대표 스타일·이미지와 같다.
 * 결과 계산에는 쓰지 않고 화면 장식으로만 쓴다.
 */
export interface MibtTypePreview {
  id: string
  name: string
  style: string
  imageUrl: string
}

const TYPES: [id: string, name: string, style: string][] = [
  ['M01', '여백 수집가', '미니멀'],
  ['M02', '햇살에 눕는 집순이·집돌이', '북유럽·휘게'],
  ['M03', '고요한 사색가', '재팬디·와비사비'],
  ['M04', '집 안에 숲을 만드는 사람', '오가닉·바이오필릭'],
  ['M05', '매일이 휴가인 여행자', '코스탈·지중해'],
  ['M06', '오래된 시골집의 낭만가', '팜하우스·프렌치 컨트리'],
  ['M07', '도시의 감각 디렉터', '모던·컨템포러리'],
  ['M08', '나만의 아지트 설계자', '인더스트리얼'],
  ['M09', '체크아웃 없는 호텔 투숙객', '글램·아르데코'],
  ['M10', '시간을 거꾸로 걷는 수집가', '미드센추리·레트로'],
  ['M11', '취향을 쌓아가는 자유인', '보헤미안'],
  ['M12', '집이라는 캔버스의 예술가', '이클렉틱·도파민 데코'],
]

export const MIBT_TYPE_PREVIEWS: readonly MibtTypePreview[] = TYPES.map(([id, name, style]) => ({
  id,
  name,
  style,
  imageUrl: `/mibt/images/v2/${id}.webp`,
}))
