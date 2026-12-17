/**
 * 카카오(다음) 우편번호 서비스. 키 없이 쓰는 공개 스크립트를 처음 쓸 때 한 번만 불러온다.
 * 불러오지 못하면(오프라인·차단) 거부하므로 화면은 직접 입력으로 대신한다.
 * https://postcode.map.kakao.com/guide
 */
export interface PostcodeResult {
  /** 국가기초구역번호(우편번호 5자리) */
  zonecode: string
  roadAddress: string
  jibunAddress: string
  /** 시·도 이름. 예: 서울, 경기, 강원특별자치도 */
  sido: string
  buildingName: string
}

interface PostcodeConstructor {
  new (options: { oncomplete: (data: PostcodeResult) => void; onclose?: (state: string) => void }): {
    open: () => void
  }
}

declare global {
  interface Window {
    daum?: { Postcode?: PostcodeConstructor }
  }
}

export const POSTCODE_SCRIPT = 'https://t1.kakaocdn.net/mapjsapi/bundle/postcode/prod/postcode.v2.js'
let loading: Promise<PostcodeConstructor> | null = null

export function loadPostcode(): Promise<PostcodeConstructor> {
  if (window.daum?.Postcode) return Promise.resolve(window.daum.Postcode)
  if (loading) return loading
  loading = new Promise<PostcodeConstructor>((resolve, reject) => {
    const script = document.createElement('script')
    script.src = POSTCODE_SCRIPT
    script.async = true
    script.onload = () => (window.daum?.Postcode ? resolve(window.daum.Postcode) : reject(new Error('postcode')))
    script.onerror = () => reject(new Error('postcode'))
    document.head.append(script)
  }).catch((error: unknown) => {
    loading = null
    throw error
  })
  return loading
}

/** 검색 창을 열고 고른 주소를 돌려준다. 닫으면 null */
export async function searchAddress(): Promise<PostcodeResult | null> {
  const Postcode = await loadPostcode()
  return new Promise((resolve) => {
    let done = false
    new Postcode({
      oncomplete: (data) => {
        done = true
        resolve(data)
      },
      onclose: () => {
        if (!done) resolve(null)
      },
    }).open()
  })
}
