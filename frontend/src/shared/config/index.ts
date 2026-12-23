export const env = {
  // 빈 값도 기본값으로 본다(Docker 빌드는 VITE_BACKEND_BASE_URL을 비워 같은 출처를 쓴다).
  apiBaseUrl: import.meta.env.VITE_API_BASE_URL || '/api',
  backendBaseUrl: import.meta.env.VITE_BACKEND_BASE_URL || window.location.origin,
} as const

/**
 * 백엔드가 내려준 상대 경로(예: /mibt/images/...)를 백엔드 주소 기준으로 바꾼다.
 * 화면(Vercel)과 API(EC2)가 다른 도메인이면 상대 경로가 화면 쪽으로 가서 깨진다.
 * 같은 출처(로컬·Docker)면 결과 주소도 같은 출처다.
 */
export function backendUrl(path: string): string {
  if (/^[a-z][a-z\d+.-]*:/i.test(path) || path.startsWith('//')) return path
  return new URL(path, env.backendBaseUrl).toString()
}
