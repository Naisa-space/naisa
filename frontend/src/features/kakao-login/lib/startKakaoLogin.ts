import { env } from '@/shared/config'

const RETURN_PATH_KEY = 'naisa.postLoginPath'

export function startKakaoLogin(returnPath?: string): void {
  if (returnPath?.startsWith('/') && !returnPath.startsWith('//')) {
    sessionStorage.setItem(RETURN_PATH_KEY, returnPath)
  }
  window.location.assign(new URL('/oauth2/authorization/kakao', env.backendBaseUrl).toString())
}

export function consumeLoginReturnPath(): string {
  const path = sessionStorage.getItem(RETURN_PATH_KEY)
  sessionStorage.removeItem(RETURN_PATH_KEY)
  return path?.startsWith('/') && !path.startsWith('//') ? path : '/work-spaces'
}
